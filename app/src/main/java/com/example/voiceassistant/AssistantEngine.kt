package com.example.voiceassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * One shared assistant for the whole app.
 * Both the chat screen (push-to-talk) and the hands-free service use this engine,
 * so they share one microphone flow, one AI history, one speech engine, and one chat list.
 */
class AssistantEngine private constructor(context: Context) {

    private val appContext = context.applicationContext
    val repository: AssistantRepository = AssistantRepository.getInstance(appContext)
    private val speechToText = SpeechToText(appContext) { repository.recognizerLanguage.value }
    private val tts = TextToSpeechManager(
        context = appContext,
        languageProvider = { repository.recognizerLanguage.value },
        rateProvider = { repository.speechRate.value },
        volumeProvider = { repository.voiceVolume.value }
    )
    private val router = CommandRouter(appContext)
    private val aiClient = AiClient(
        apiKeyProvider = { repository.getApiKey() },
        loadHistory = { repository.loadAiHistory() },
        saveHistory = { repository.saveAiHistory(it) },
        systemPromptProvider = { repository.buildSystemPrompt() }
    )
    private val connectivity = ConnectivityManager(appContext)
    private val historyStore = HistoryStore(appContext)
    // Use Porcupine only when a key and a custom keyword model are both present.
    // Otherwise use the on-device speech detector for the name set in Settings ("Hey Arc").
    private val usingPorcupine: Boolean =
        BuildConfig.PORCUPINE_ACCESS_KEY.isNotBlank() &&
            PorcupineWakeWordDetector.hasCustomKeyword(appContext)

    private val wakeWordDetector: WakeWordDetector =
        if (usingPorcupine) {
            PorcupineWakeWordDetector(appContext) { repository.sensitivity.value }
        } else {
            SpeechWakeWordDetector(
                context = appContext,
                wakeNameProvider = { repository.wakeWordName.value },
                languageTagProvider = { "en-IN" }
            )
        }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    sealed class UiState {
        object IDLE : UiState()
        object LISTENING : UiState()
        object THINKING : UiState()
        object SPEAKING : UiState()
    }

    sealed class Prompt {
        object None : Prompt()
        data class Confirm(val question: String, val onConfirm: suspend () -> CommandResult) : Prompt()
        data class Input(val question: String, val onAnswer: suspend (String) -> CommandResult) : Prompt()
    }

    private val _uiState = MutableStateFlow<UiState>(UiState.IDLE)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _statusText = MutableStateFlow("Idle")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _partialAnswer = MutableStateFlow("")
    val partialAnswer: StateFlow<String> = _partialAnswer.asStateFlow()

    private val _prompt = MutableStateFlow<Prompt>(Prompt.None)
    val prompt: StateFlow<Prompt> = _prompt.asStateFlow()

    private val _handsFreeActive = MutableStateFlow(false)
    val handsFreeActive: StateFlow<Boolean> = _handsFreeActive.asStateFlow()

    // Fires on every wake word match, so the floating window can open and show listening.
    private val _wakeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val wakeEvents: SharedFlow<Unit> = _wakeEvents.asSharedFlow()

    // True while the wake listener is paused because the screen is off.
    private val _screenPaused = MutableStateFlow(false)
    val screenPaused: StateFlow<Boolean> = _screenPaused.asStateFlow()

    private var handsFreeJob: Job? = null
    private var listenJob: Job? = null
    private var wakeSignal: CompletableDeferred<Unit>? = null
    private var pauseSignal: CompletableDeferred<Unit>? = null
    private var resumeSignal: CompletableDeferred<Unit>? = null
    @Volatile
    private var screenOn: Boolean = true
    private var typedSignal: CompletableDeferred<String>? = null
    private var speechTyped: CompletableDeferred<String>? = null
    private val typedInput = Channel<String>(Channel.BUFFERED)

    init {
        screenOn = isScreenInteractive()
        registerScreenReceiver()
        scope.launch {
            repository.pauseWakeWhenScreenOff.collect { applyScreenPause() }
        }
        wakeWordDetector.setOnWakeWordDetectedListener { wakeSignal?.complete(Unit) }
        scope.launch {
            for (raw in typedInput) {
                val text = raw.trim()
                if (text.isNotEmpty()) deliverTyped(text)
            }
        }
        scope.launch {
            if (repository.historyEnabled.value) {
                val saved = historyStore.loadMessages()
                if (saved.isNotEmpty() && _messages.value.isEmpty()) {
                    _messages.value = saved
                }
            }
        }
    }

    /** Phrase the user says to wake the assistant, for example "Hey Arc". */
    fun wakeWordLabel(): String = WakeWordMatcher.displayPhrase(repository.wakeWordName.value)

    // ---------- Push-to-talk (chat screen) ----------

    fun onMicPressed() {
        when (_uiState.value) {
            UiState.IDLE -> startPushToTalk()
            UiState.SPEAKING -> stopSpeaking()
            UiState.LISTENING -> stopListeningFromButton()
            UiState.THINKING -> Unit
        }
    }

    // ---------- Wake battery saving ----------

    private fun isScreenInteractive(): Boolean {
        val power = appContext.getSystemService(PowerManager::class.java)
        return power?.isInteractive ?: true
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_ON -> updateScreenOn(true)
                    Intent.ACTION_SCREEN_OFF -> updateScreenOn(false)
                }
            }
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    /** True when the wake listener should pause to save battery. */
    private fun isScreenPaused(): Boolean =
        !screenOn && repository.pauseWakeWhenScreenOff.value

    private fun updateScreenOn(on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        applyScreenPause()
    }

    private fun applyScreenPause() {
        if (isScreenPaused()) {
            pauseSignal?.complete(Unit)
        } else {
            resumeSignal?.complete(Unit)
        }
    }

    /** Stops wake listening while the screen is off, and waits for the screen to turn on. */
    private suspend fun awaitScreenOn() {
        _screenPaused.value = true
        _uiState.value = UiState.IDLE
        _statusText.value = WakeStatus.PAUSED_SCREEN_OFF
        repository.setState(AssistantState.IDLE)
        repository.setStatusText(WakeStatus.PAUSED_SCREEN_OFF)
        val resume = CompletableDeferred<Unit>()
        resumeSignal = resume
        try {
            resume.await()
        } finally {
            if (resumeSignal === resume) resumeSignal = null
            _screenPaused.value = false
        }
    }

    // ---------- Typed input (floating panel) ----------

    /**
     * Handles typed text and quick replies from the floating panel.
     * In hands-free mode the text answers the current question or replaces the next spoken turn.
     */
    fun submitText(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        typedInput.trySend(trimmed)
    }

    private suspend fun deliverTyped(text: String) {
        // Wait for the current request to finish thinking before a new input.
        withTimeoutOrNull(20_000) {
            while (_uiState.value == UiState.THINKING) delay(50)
        }

        // Hands-free mode is listening for speech: hand the text to the listening loop.
        if (_handsFreeActive.value && _uiState.value == UiState.LISTENING) {
            val signal = typedSignal ?: withTimeoutOrNull(1500) {
                while (typedSignal == null) delay(25)
                typedSignal
            }
            if (signal != null && !signal.isCompleted) {
                signal.complete(text)
                return
            }
        }

        // Arc is speaking: stop speech and use the typed text as the next reply.
        if (_uiState.value == UiState.SPEAKING) {
            val speaking = speechTyped ?: withTimeoutOrNull(500) {
                while (speechTyped == null || speechTyped?.isCompleted == true) delay(10)
                speechTyped
            }
            val current = speechTyped
            if (speaking != null && current != null && !current.isCompleted) {
                current.complete(text)
                return
            }
        }

        // Push-to-talk is listening: stop the mic and use the typed text instead.
        if (listenJob?.isActive == true) {
            stopListeningFromButton()
        }

        handleOne(text, handsFree = false)
    }

    private fun stopSpeaking() {
        tts.stop()
        _partialAnswer.value = ""
        setUiState(UiState.IDLE, "Idle")
    }

    private fun stopListeningFromButton() {
        listenJob?.cancel()
        listenJob = null
        speechToText.stopListening()
        setUiState(UiState.IDLE, "Idle")
    }

    private fun startPushToTalk() {
        if (listenJob?.isActive == true) return
        // Release the microphone if the hands-free loop is using it.
        // Do not stop the loop when hands-free is simply off.
        if (handsFreeJob?.isActive == true || _handsFreeActive.value) {
            stopHandsFreeInternal(updateStatus = false)
        }
        speechToText.stopListening()
        setUiState(UiState.LISTENING, "Listening")
        listenJob = scope.launch {
            try {
                var handled = false
                speechToText.startListening().collect { event ->
                    when (event) {
                        is SpeechToText.SpeechEvent.ListeningStarted -> {
                            if (_uiState.value == UiState.LISTENING) _statusText.value = "Listening"
                        }
                        is SpeechToText.SpeechEvent.PartialResult -> {
                            if (_uiState.value == UiState.LISTENING) {
                                _statusText.value = "Listening: ${event.text}"
                            }
                        }
                        is SpeechToText.SpeechEvent.FinalResult -> {
                            if (event.text.isNotBlank()) {
                                handled = true
                                handleOne(event.text, handsFree = false)
                            } else {
                                setUiState(UiState.IDLE, "Idle")
                            }
                        }
                        is SpeechToText.SpeechEvent.Error -> {
                            if (!handled) {
                                val message = errorMessage(event.errorCode)
                                setUiState(UiState.IDLE)
                                _statusText.value = message
                                repository.setStatusText(message)
                            }
                        }
                    }
                }
                if (!handled && _uiState.value == UiState.LISTENING) {
                    setUiState(UiState.IDLE, "Idle")
                }
            } finally {
                speechToText.stopListening()
                listenJob = null
            }
        }
    }

    // ---------- Hands-free (foreground service) ----------

    fun startHandsFree() {
        if (handsFreeJob?.isActive == true) return
        stopListeningFromButton()
        _handsFreeActive.value = true
        handsFreeJob = scope.launch { handsFreeLoop() }
    }

    fun stopHandsFree() {
        stopHandsFreeInternal(updateStatus = true)
    }

    private fun stopHandsFreeInternal(updateStatus: Boolean) {
        wakeSignal?.complete(Unit)
        wakeSignal = null
        try {
            wakeWordDetector.stop()
        } catch (e: Exception) {
            // Ignore.
        }
        pauseSignal?.complete(Unit)
        pauseSignal = null
        resumeSignal?.complete(Unit)
        resumeSignal = null
        _screenPaused.value = false
        handsFreeJob?.cancel()
        handsFreeJob = null
        _handsFreeActive.value = false
        typedSignal = null
        listenJob?.cancel()
        listenJob = null
        speechToText.stopListening()
        tts.stop()
        _prompt.value = Prompt.None
        _partialAnswer.value = ""
        if (updateStatus) setUiState(UiState.IDLE, "Idle")
    }

    private suspend fun handsFreeLoop() {
        try {
            while (repository.handsFreeEnabled.value) {
                if (isScreenPaused()) {
                    awaitScreenOn()
                    continue
                }
                if (!startWakeListening()) break

                val signal = CompletableDeferred<Unit>()
                val pause = CompletableDeferred<Unit>()
                wakeSignal = signal
                pauseSignal = pause
                val pausedNow = select<Boolean> {
                    signal.onAwait { false }
                    pause.onAwait { true }
                }
                wakeSignal = null
                pauseSignal = null
                if (pausedNow) {
                    // Screen turned off while waiting for the wake word. Pause at the loop top.
                    try {
                        wakeWordDetector.stop()
                    } catch (e: Exception) {
                        // Ignore.
                    }
                    continue
                }
                if (!repository.handsFreeEnabled.value) break

                _wakeEvents.tryEmit(Unit)
                wakeWordDetector.stop()
                repository.playEarcon()
                tts.stop()
                setUiState(UiState.LISTENING, "Active - Listening")
                repository.setState(AssistantState.LISTENING)

                var text: String? = listenOnce(8000)
                if (text == null) continue

                while (text != null && repository.handsFreeEnabled.value) {
                    val listenAgain = handleOne(text, handsFree = true)
                    if (!listenAgain || !repository.handsFreeEnabled.value) break
                    val waitingReply = _prompt.value != Prompt.None
                    setUiState(UiState.LISTENING, if (waitingReply) "Waiting for your reply" else "Follow-up - Listening")
                    repository.setState(AssistantState.LISTENING)
                    text = listenOnce(7000)
                    if (text == null) {
                        _prompt.value = Prompt.None
                        break
                    }
                }
            }
        } finally {
            wakeSignal = null
            pauseSignal = null
            resumeSignal = null
            _screenPaused.value = false
            try {
                wakeWordDetector.stop()
            } catch (e: Exception) {
                // Ignore.
            }
            speechToText.stopListening()
            tts.stop()
            _prompt.value = Prompt.None
            _partialAnswer.value = ""
            _handsFreeActive.value = false
            _uiState.value = UiState.IDLE
            val currentStatus = repository.statusText.value
            repository.setState(AssistantState.IDLE)
            if (!currentStatus.startsWith("Wake word")) {
                repository.setStatusText("Idle")
                _statusText.value = "Idle"
            } else {
                _statusText.value = currentStatus
            }
        }
    }

    private suspend fun startWakeListening(): Boolean {
        repository.setState(AssistantState.WAKE_LISTENING)
        repository.setStatusText("Listening for wake word")
        val started = withContext(Dispatchers.IO) {
            try {
                wakeWordDetector.start()
            } catch (e: Exception) {
                false
            }
        }
        if (started) {
            val label = wakeWordLabel()
            val message = "Listening for wake word \"$label\""
            repository.setStatusText(message)
            _statusText.value = message
            return true
        }
        val message = if (usingPorcupine) {
            "Wake word failed to start. Check the Porcupine key and model."
        } else {
            "Wake word failed to start. Check microphone permission."
        }
        repository.setState(AssistantState.IDLE)
        repository.setStatusText(message)
        _statusText.value = message
        return false
    }

    /** Listens for one spoken sentence. Returns the text, or null on silence, error, or timeout. */
    private suspend fun listenForSpeech(): String? {
        return try {
            var result: String? = null
            speechToText.startListening().collect { event ->
                when (event) {
                    is SpeechToText.SpeechEvent.FinalResult -> result = event.text
                    is SpeechToText.SpeechEvent.Error -> result = null
                    is SpeechToText.SpeechEvent.PartialResult -> {
                        if (event.text.isNotBlank()) _statusText.value = "Listening: ${event.text}"
                    }
                    else -> {}
                }
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Listens for one utterance in hands-free mode, or takes typed text.
     * Returns the text, or null on silence, error, or timeout.
     */
    private suspend fun listenOnce(timeoutMs: Long): String? {
        val typed = CompletableDeferred<String>()
        typedSignal = typed
        return try {
            withTimeoutOrNull(timeoutMs) {
                select<String?> {
                    async { listenForSpeech() }.onAwait { it }
                    typed.onAwait { it }
                }
            }?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } finally {
            if (typedSignal === typed) typedSignal = null
            speechToText.stopListening()
        }
    }

    // ---------- Shared conversation logic ----------

    /**
     * Handles one spoken or typed sentence.
     * Returns true when the engine should listen again right away (hands-free only).
     */
    private suspend fun handleOne(transcript: String, handsFree: Boolean): Boolean {
        addMessage(ChatMessage(transcript, isUser = true))
        _partialAnswer.value = ""

        val currentPrompt = _prompt.value
        if (currentPrompt is Prompt.Confirm) {
            return when (ConfirmationReply.parse(transcript)) {
                ConfirmationReply.YES -> {
                    _prompt.value = Prompt.None
                    setUiState(UiState.THINKING, "Thinking")
                    val result = runSafely { currentPrompt.onConfirm() }
                    if (result is CommandResult.NotACommand) {
                        respond("Done", handsFree, isAction = true)
                    } else {
                        finishResult(result, transcript, handsFree)
                    }
                }
                ConfirmationReply.NO -> {
                    _prompt.value = Prompt.None
                    respond("Cancelled", handsFree, isAction = true)
                }
                ConfirmationReply.UNKNOWN -> {
                    if (CommandRouter.isCancelPhrase(transcript)) {
                        _prompt.value = Prompt.None
                        respond("Cancelled", handsFree, isAction = true)
                    } else {
                        respond("Please say yes or no.", handsFree, keepPrompt = true)
                    }
                }
            }
        }

        if (currentPrompt is Prompt.Input) {
            if (CommandRouter.isCancelPhrase(transcript)) {
                _prompt.value = Prompt.None
                return respond("Cancelled", handsFree, isAction = true)
            }
            _prompt.value = Prompt.None
            setUiState(UiState.THINKING, "Thinking")
            val result = runSafely { currentPrompt.onAnswer(transcript) }
            return finishResult(result, transcript, handsFree)
        }

        if (CommandRouter.isCancelPhrase(transcript) && _uiState.value != UiState.SPEAKING) {
            return respond("Okay.", handsFree)
        }

        setUiState(UiState.THINKING, "Thinking")
        val result = runSafely { router.route(transcript) }
        return finishResult(result, transcript, handsFree)
    }

    private suspend fun runSafely(block: suspend () -> CommandResult): CommandResult {
        return try {
            block()
        } catch (e: Exception) {
            CommandResult.Handled("Sorry, something went wrong.")
        }
    }

    private suspend fun finishResult(result: CommandResult, transcript: String, handsFree: Boolean): Boolean {
        return when (result) {
            is CommandResult.Handled -> respond(result.spokenReply, handsFree, isAction = true)
            is CommandResult.NeedsConfirmation -> {
                _prompt.value = Prompt.Confirm(result.question, result.onConfirm)
                respond(result.question, handsFree, keepPrompt = true)
            }
            is CommandResult.NeedsInput -> {
                _prompt.value = Prompt.Input(result.question, result.onAnswer)
                respond(result.question, handsFree, keepPrompt = true)
            }
            CommandResult.NotACommand -> answerWithAi(transcript, handsFree)
        }
    }

    private suspend fun answerWithAi(transcript: String, handsFree: Boolean): Boolean {
        if (!connectivity.isOnline()) {
            return respond("You are offline. Please check your internet connection.", handsFree)
        }
        _partialAnswer.value = ""
        var reply: Result<String> = Result.failure(IOException("No answer"))
        for (attempt in 1..2) {
            reply = aiClient.getResponse(transcript) { partial ->
                _partialAnswer.value = partial
                _statusText.value = "Thinking..."
            }
            if (reply.isSuccess) break
            if (attempt < 2 && connectivity.isOnline()) delay(900)
        }
        _partialAnswer.value = ""
        return reply.fold(
            onSuccess = { respond(it, handsFree) },
            onFailure = { error ->
                val detail = error.message?.takeIf { it.isNotBlank() }
                val message = if (detail != null) {
                    "Sorry, I could not get an answer. $detail"
                } else {
                    "Sorry, I could not get an answer."
                }
                respond(message, handsFree)
            }
        )
    }

    private suspend fun respond(
        text: String,
        handsFree: Boolean,
        isAction: Boolean = false,
        keepPrompt: Boolean = false
    ): Boolean {
        addMessage(ChatMessage(text, isUser = false, isAction = isAction))
        setUiState(
            UiState.SPEAKING,
            if (keepPrompt) "Waiting for your reply" else "Speaking - say stop or repeat that"
        )

        // Barge-in: keep the mic open during speech for "stop", "quiet", or "repeat that".
        var stopped = false
        var repeats = 0
        var typedText: String? = null
        while (true) {
            val result = speakWithBargeIn(text)
            if (result.action == BargeInAction.REPEAT && repeats < MAX_REPEATS) {
                repeats++
                continue
            }
            if (result.typedText != null) {
                typedText = result.typedText
                break
            }
            if (result.action != BargeInAction.NONE) stopped = true
            break
        }
        _partialAnswer.value = ""

        // Typed text arrived while Arc was speaking. Treat it like a spoken reply.
        if (typedText != null) {
            return handleOne(typedText, handsFree)
        }

        if (stopped) {
            _prompt.value = Prompt.None
            addMessage(ChatMessage("Stopped", isUser = false, isAction = true))
            if (!handsFree || !repository.handsFreeEnabled.value) {
                setUiState(UiState.IDLE, "Idle")
            }
            return false
        }

        if (!handsFree) {
            val status = if (_prompt.value != Prompt.None) "Tap the mic to answer" else "Idle"
            setUiState(UiState.IDLE, status)
            return false
        }
        if (!repository.handsFreeEnabled.value) return false
        val pending = _prompt.value != Prompt.None
        if (pending || repository.followUpEnabled.value) {
            val status = if (pending) "Waiting for your reply" else "Follow-up - Listening"
            setUiState(UiState.LISTENING, status)
            repository.setState(AssistantState.LISTENING)
            return true
        }
        return false
    }

    /** True when Arc can listen for barge-in phrases during speech. */
    private fun canBargeIn(): Boolean =
        appContext.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED &&
            android.speech.SpeechRecognizer.isRecognitionAvailable(appContext)

    /** Result of one spoken reply: mic barge-in action or typed text from the panel. */
    private data class SpeechResult(
        val action: BargeInAction = BargeInAction.NONE,
        val typedText: String? = null
    )

    /**
     * Speaks [text] and listens at the same time.
     * Returns STOP or REPEAT when the user interrupts by voice, the typed text when the user
     * types a reply during speech, or NONE when speech ends normally.
     */
    private suspend fun speakWithBargeIn(text: String): SpeechResult {
        val typed = CompletableDeferred<String>()
        speechTyped = typed
        val triggered = CompletableDeferred<BargeInAction>()
        val speakJob = scope.async { tts.speakAndWait(text) }
        // Start the barge-in mic only when speech recognition is available.
        val listenJob: Job? = if (canBargeIn()) {
            scope.launch {
                // Restart the recognizer if it ends on silence while Arc is still speaking.
                while (isActive && speakJob.isActive && !triggered.isCompleted) {
                    try {
                        speechToText.startListening().collect { event ->
                            val heard = when (event) {
                                is SpeechToText.SpeechEvent.PartialResult -> event.text
                                is SpeechToText.SpeechEvent.FinalResult -> event.text
                                else -> ""
                            }
                            if (heard.isNotBlank() && !triggered.isCompleted) {
                                val action = BargeInParser.parse(heard)
                                if (action != BargeInAction.NONE) triggered.complete(action)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Try again while Arc is still speaking.
                    }
                    if (!triggered.isCompleted && speakJob.isActive) delay(250)
                }
            }
        } else {
            null
        }

        var result = SpeechResult()
        try {
            result = withTimeoutOrNull(90_000) {
                select<SpeechResult> {
                    typed.onAwait { SpeechResult(typedText = it) }
                    triggered.onAwait { SpeechResult(action = it) }
                    speakJob.onAwait { SpeechResult() }
                }
            } ?: SpeechResult()
        } finally {
            if (speechTyped === typed) speechTyped = null
            withContext(NonCancellable) {
                // Cancelling listenJob closes its flow, which stops the speech recognizer.
                listenJob?.cancelAndJoin()
                if (result.action != BargeInAction.NONE || result.typedText != null || !speakJob.isCompleted) {
                    tts.stop()
                    speakJob.cancel()
                }
            }
        }
        return result
    }

    private fun addMessage(message: ChatMessage) {
        _messages.value = _messages.value + message
        if (repository.historyEnabled.value) {
            scope.launch { historyStore.addMessage(message) }
        }
    }

    private fun setUiState(state: UiState, status: String? = null) {
        _uiState.value = state
        if (status != null) {
            _statusText.value = status
            repository.setStatusText(status)
        }
        when (state) {
            UiState.IDLE -> if (repository.assistantState.value != AssistantState.WAKE_LISTENING) {
                repository.setState(AssistantState.IDLE)
            }
            UiState.LISTENING -> repository.setState(AssistantState.LISTENING)
            UiState.THINKING -> repository.setState(AssistantState.THINKING)
            UiState.SPEAKING -> repository.setState(AssistantState.SPEAKING)
        }
    }

    private fun errorMessage(errorCode: Int): String = when (errorCode) {
        android.speech.SpeechRecognizer.ERROR_AUDIO -> "Audio error"
        android.speech.SpeechRecognizer.ERROR_CLIENT -> "Client error"
        android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is missing"
        android.speech.SpeechRecognizer.ERROR_NETWORK -> "Network error"
        android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
        android.speech.SpeechRecognizer.ERROR_NO_MATCH -> "I did not catch that. Please try again."
        android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please try again."
        android.speech.SpeechRecognizer.ERROR_SERVER -> "Speech server error"
        android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I did not hear anything."
        else -> "Speech error. Please try again."
    }

    // ---------- Data management ----------

    /** Clears the visible conversation and the saved history, but keeps settings and API key. */
    fun clearConversation() {
        scope.launch {
            historyStore.clear()
            aiClient.clearHistory()
            _messages.value = emptyList()
            _prompt.value = Prompt.None
            _partialAnswer.value = ""
        }
    }

    fun clearAllData(context: Context) {
        repository.setHandsFreeEnabled(false)
        repository.setFloatingEnabled(false)
        context.stopService(Intent(context, AssistantService::class.java))
        context.stopService(Intent(context, FloatingAssistantService::class.java))
        stopHandsFreeInternal(updateStatus = false)
        scope.launch {
            historyStore.clear()
            aiClient.clearHistory()
            _messages.value = emptyList()
            _prompt.value = Prompt.None
            _partialAnswer.value = ""
            repository.resetAllData()
            setUiState(UiState.IDLE, "Idle")
        }
    }

    companion object {
        /** Limits how many times "repeat that" can run for one reply. */
        private const val MAX_REPEATS = 3

        @Volatile
        private var INSTANCE: AssistantEngine? = null

        fun getInstance(context: Context): AssistantEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AssistantEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
