package com.example.voiceassistant

import android.Manifest
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

/**
 * Floating assistant window.
 * Shows a compact circular orb over other apps. Drag it anywhere. Tap it to open the
 * conversation panel and start listening. The panel minimizes by itself after a command.
 * All logic lives in [AssistantEngine], so this service only draws the views.
 */
class FloatingAssistantService : Service() {

    private val notificationId = 1002
    private val channelId = "floating_assistant_channel"

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var engine: AssistantEngine
    private lateinit var repository: AssistantRepository
    private lateinit var windowManager: WindowManager

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var pulseAnimator: ValueAnimator? = null
    private var minimizeJob: Job? = null

    private var blockedStart = false
    private var statusView: TextView? = null
    private var partialView: TextView? = null
    private var messageView: TextView? = null
    private var quickRow: LinearLayout? = null
    private var inputField: EditText? = null
    private var micButton: TextView? = null

    private var lastUiState: AssistantEngine.UiState = AssistantEngine.UiState.IDLE
    private var lastAssistantState: AssistantState = AssistantState.IDLE

    private val density: Float by lazy { resources.displayMetrics.density }

    override fun onCreate() {
        super.onCreate()
        engine = AssistantEngine.getInstance(this)
        repository = AssistantRepository.getInstance(this)
        windowManager = getSystemService(WindowManager::class.java)
        isRunning = true
        createNotificationChannel()
        showBubble()
        observeEngine()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            repository.setFloatingEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForegroundCompat(createNotification())
        } catch (e: Exception) {
            // Android 14 and newer can block a background service start.
            blockedStart = true
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_OPEN_PANEL) {
            showPanel()
        }
        // Keep wake-word listening alive while the floating window runs in the background.
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (repository.handsFreeEnabled.value && !engine.handsFreeActive.value && micGranted) {
            upgradeToMicrophoneService()
            engine.startHandsFree()
        }
        if (!repository.handsFreeEnabled.value || AssistantService.isRunning) {
            repository.setServiceIssue(ServiceIssue.NONE)
        }
        return START_STICKY
    }

    private fun observeEngine() {
        serviceScope.launch {
            engine.statusText.collect { updateViews() }
        }
        serviceScope.launch {
            engine.messages.collect { updateViews() }
        }
        serviceScope.launch {
            engine.partialAnswer.collect { updateViews() }
        }
        serviceScope.launch {
            engine.prompt.collect { updateViews() }
        }
        serviceScope.launch {
            engine.uiState.collect { state ->
                val previous = lastUiState
                lastUiState = state
                updateViews()
                updatePulse()
                if (state is AssistantEngine.UiState.IDLE &&
                    previous !is AssistantEngine.UiState.IDLE &&
                    engine.prompt.value == AssistantEngine.Prompt.None
                ) {
                    scheduleMinimize()
                }
            }
        }
        serviceScope.launch {
            repository.assistantState.collect { state ->
                val previous = lastAssistantState
                lastAssistantState = state
                updatePulse()
                if (state == AssistantState.WAKE_LISTENING &&
                    previous != AssistantState.WAKE_LISTENING &&
                    engine.prompt.value == AssistantEngine.Prompt.None
                ) {
                    scheduleMinimize()
                }
            }
        }
        serviceScope.launch {
            engine.wakeEvents.collect {
                // Wake word matched: open the panel. The engine starts listening next.
                showPanel()
            }
        }
    }

    /** Minimizes the panel after a finished command, unless the user is typing or a question waits. */
    private fun scheduleMinimize() {
        if (panelView?.isAttachedToWindow != true) return
        if (inputField?.hasFocus() == true) return
        minimizeJob?.cancel()
        minimizeJob = serviceScope.launch {
            delay(900)
            if (panelView?.isAttachedToWindow == true &&
                inputField?.hasFocus() != true &&
                engine.prompt.value == AssistantEngine.Prompt.None &&
                (engine.uiState.value is AssistantEngine.UiState.IDLE ||
                    repository.assistantState.value == AssistantState.WAKE_LISTENING)
            ) {
                showBubble()
            }
        }
    }

    // ---------- Views ----------

    private fun screenSize(): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private fun roundedBackground(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    private fun panelBackground(color: Int, radius: Int): GradientDrawable {
        return roundedBackground(color, radius).apply {
            setStroke(dp(1), Color.parseColor("#3B3558"))
        }
    }

    private fun circularBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun orbBackground(): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            colors = intArrayOf(
                Color.parseColor("#C4B5FD"),
                Color.parseColor("#7C3AED"),
                Color.parseColor("#1E1B4B")
            )
            gradientRadius = dp(34).toFloat()
            setStroke(dp(2), Color.parseColor("#A78BFA"))
        }
    }

    private fun windowParams(width: Int, height: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun showBubble() {
        minimizeJob?.cancel()
        removePanel()
        val bubble = bubbleView ?: buildBubble().also { bubbleView = it }
        val params = bubbleParams ?: run {
            val (screenW, screenH) = screenSize()
            val size = dp(60)
            windowParams(size, size).apply {
                x = screenW - size - dp(8)
                y = screenH / 3
            }.also { bubbleParams = it }
        }
        if (!bubble.isAttachedToWindow) {
            windowManager.addView(bubble, params)
            bubble.alpha = 0f
            bubble.scaleX = 0.8f
            bubble.scaleY = 0.8f
            bubble.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
        }
        updatePulse()
    }

    private fun showPanel() {
        minimizeJob?.cancel()
        removeBubble()
        val panel = panelView ?: buildPanel().also { panelView = it }
        val (screenW, screenH) = screenSize()
        val panelWidth = min(dp(320), screenW - dp(20))
        val params = panelParams ?: run {
            windowParams(panelWidth, WindowManager.LayoutParams.WRAP_CONTENT).apply {
                x = (bubbleParams?.x ?: dp(8)).coerceIn(0, maxOf(0, screenW - panelWidth))
                y = ((bubbleParams?.y ?: dp(96)) - dp(140)).coerceIn(dp(24), screenH / 2)
            }.also { panelParams = it }
        }
        params.width = panelWidth
        if (!panel.isAttachedToWindow) {
            windowManager.addView(panel, params)
            panel.alpha = 0f
            panel.scaleX = 0.92f
            panel.scaleY = 0.92f
            panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        }
        updateViews()
    }

    private fun removeBubble() {
        stopPulse()
        val view = bubbleView ?: return
        if (view.isAttachedToWindow) {
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                // Already removed.
            }
        }
    }

    private fun removePanel() {
        val view = panelView ?: return
        resetKeyboardState()
        if (view.isAttachedToWindow) {
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                // Already removed.
            }
        }
    }

    private fun buildBubble(): View {
        val orb = TextView(this).apply {
            text = "🎙"
            textSize = 21f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = orbBackground()
            elevation = dp(12).toFloat()
            contentDescription = getString(R.string.app_name)
        }
        val params = bubbleParams ?: run {
            val (screenW, screenH) = screenSize()
            val size = dp(60)
            windowParams(size, size).apply {
                x = screenW - size - dp(8)
                y = screenH / 3
            }.also { bubbleParams = it }
        }
        makeDraggable(orb, params) {
            showPanel()
            startListeningFromOrb()
        }
        return orb
    }

    private fun startListeningFromOrb() {
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            statusView?.text = getString(R.string.mic_permission_required)
            return
        }
        if (!engine.handsFreeActive.value &&
            engine.uiState.value is AssistantEngine.UiState.IDLE
        ) {
            upgradeToMicrophoneService()
            engine.onMicPressed()
        }
    }

    private fun startPulse(durationMs: Long) {
        stopPulse()
        val view = bubbleView ?: return
        if (!view.isAttachedToWindow) return
        pulseAnimator = ValueAnimator.ofFloat(1f, 1.08f).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animator ->
                val value = animator.animatedValue as Float
                view.scaleX = value
                view.scaleY = value
            }
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        bubbleView?.scaleX = 1f
        bubbleView?.scaleY = 1f
    }

    private fun updatePulse() {
        val view = bubbleView ?: return
        if (!view.isAttachedToWindow) return
        val duration = when {
            engine.uiState.value is AssistantEngine.UiState.LISTENING -> 500L
            engine.uiState.value is AssistantEngine.UiState.THINKING -> 700L
            engine.uiState.value is AssistantEngine.UiState.SPEAKING -> 450L
            else -> 1600L
        }
        if (pulseAnimator?.duration != duration) {
            startPulse(duration)
        }
    }

    private fun buildPanel(): View {
        val primary = ContextCompat.getColor(this, R.color.floating_primary)
        val surface = ContextCompat.getColor(this, R.color.floating_surface)
        val textColor = ContextCompat.getColor(this, R.color.floating_text)
        val mutedColor = ContextCompat.getColor(this, R.color.floating_text_muted)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBackground(surface, dp(24))
            elevation = dp(12).toFloat()
            setPadding(dp(16), dp(12), dp(16), dp(16))
        }

        // Header: brand dot, title, minimize, close.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dot = View(this).apply {
            background = circularBackground(primary)
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(8)
            }
        }
        val title = TextView(this).apply {
            text = getString(R.string.app_name).uppercase()
            textSize = 14f
            letterSpacing = 0.18f
            setTextColor(textColor)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minimize = TextView(this).apply {
            text = "–"
            textSize = 22f
            setTextColor(mutedColor)
            setPadding(dp(12), 0, dp(12), 0)
            contentDescription = getString(R.string.floating_minimize)
            setOnClickListener { showBubble() }
        }
        val close = TextView(this).apply {
            text = "✕"
            textSize = 15f
            setTextColor(mutedColor)
            setPadding(dp(6), dp(2), dp(2), dp(2))
            contentDescription = getString(R.string.floating_close)
            setOnClickListener {
                repository.setFloatingEnabled(false)
                stopSelf()
            }
        }
        header.addView(dot)
        header.addView(title)
        header.addView(minimize)
        header.addView(close)
        root.addView(header)

        // Status line.
        val status = TextView(this).apply {
            textSize = 12f
            setTextColor(mutedColor)
            setPadding(0, dp(4), 0, dp(4))
        }
        statusView = status
        root.addView(status)

        // Streaming answer while the AI thinks.
        val partial = TextView(this).apply {
            textSize = 12f
            setTextColor(mutedColor)
            visibility = View.GONE
            setPadding(0, 0, 0, dp(4))
        }
        partialView = partial
        root.addView(partial)

        // Last message.
        val message = TextView(this).apply {
            textSize = 15f
            setTextColor(textColor)
            maxLines = 4
            setPadding(0, dp(4), 0, dp(12))
        }
        messageView = message
        root.addView(message)

        // Quick replies for yes/no questions.
        val quick = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, 0, 0, dp(10))
        }
        val yes = quickButton(getString(R.string.floating_yes), primary, Color.WHITE) {
            engine.submitText("yes")
        }
        val no = quickButton(
            getString(R.string.floating_no),
            Color.parseColor("#1F1835"),
            textColor
        ) {
            engine.submitText("no")
        }
        quick.addView(yes)
        quick.addView(no)
        quickRow = quick
        root.addView(quick)

        // Typed input row.
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }
        val field = EditText(this).apply {
            hint = getString(R.string.floating_input_hint)
            setHintTextColor(mutedColor)
            setTextColor(textColor)
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEND
            isSingleLine = true
            background = roundedBackground(Color.parseColor("#1A1830"), dp(18))
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showKeyboard(this) }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendTypedInput()
                    true
                } else {
                    false
                }
            }
        }
        inputField = field
        inputRow.addView(field)
        val send = TextView(this).apply {
            text = getString(R.string.floating_send)
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundedBackground(primary, dp(18))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
            contentDescription = getString(R.string.floating_send)
            setOnClickListener { sendTypedInput() }
        }
        inputRow.addView(send)
        root.addView(inputRow)

        // Mic orb button.
        val mic = TextView(this).apply {
            text = "🎙"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = orbBackground()
            layoutParams = LinearLayout.LayoutParams(dp(58), dp(58)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            contentDescription = getString(R.string.mic_button)
            setOnClickListener { onMicTapped() }
        }
        micButton = mic
        root.addView(mic)

        val params = panelParams ?: run {
            val (screenW, screenH) = screenSize()
            val panelWidth = min(dp(320), screenW - dp(20))
            windowParams(panelWidth, WindowManager.LayoutParams.WRAP_CONTENT).apply {
                x = (bubbleParams?.x ?: dp(8)).coerceIn(0, maxOf(0, screenW - panelWidth))
                y = ((bubbleParams?.y ?: dp(96)) - dp(140)).coerceIn(dp(24), screenH / 2)
            }.also { panelParams = it }
        }
        makeDraggable(header, params, onTap = null)
        return root
    }

    private fun quickButton(
        label: String,
        background: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(textColor)
            gravity = Gravity.CENTER
            this.background = roundedBackground(background, dp(18))
            setPadding(dp(18), dp(8), dp(18), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                resetKeyboardState()
                onClick()
            }
        }
    }

    private fun sendTypedInput() {
        val field = inputField ?: return
        val text = field.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        field.setText("")
        resetKeyboardState()
        engine.submitText(text)
    }

    /** Makes the panel focusable so the keyboard can open for the text field. */
    private fun showKeyboard(field: EditText) {
        setPanelFocusable(true)
        field.requestFocus()
        field.post {
            val imm = getSystemService(InputMethodManager::class.java)
            imm?.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun setPanelFocusable(focused: Boolean) {
        val panel = panelView ?: return
        val params = panelParams ?: return
        if (focused) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        } else {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL.inv()
            params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        }
        if (panel.isAttachedToWindow) {
            try {
                windowManager.updateViewLayout(panel, params)
            } catch (e: Exception) {
                // Ignore layout races.
            }
        }
    }

    /** Closes the keyboard and makes the panel non-focusable again. */
    private fun resetKeyboardState() {
        val field = inputField
        if (field != null && field.isAttachedToWindow) {
            val imm = getSystemService(InputMethodManager::class.java)
            imm?.hideSoftInputFromWindow(field.windowToken, 0)
            field.clearFocus()
        }
        val params = panelParams ?: return
        val wasFocusable = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE == 0
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL.inv()
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        val panel = panelView
        if (wasFocusable && panel != null && panel.isAttachedToWindow) {
            try {
                windowManager.updateViewLayout(panel, params)
            } catch (e: Exception) {
                // Ignore layout races.
            }
        }
    }

    private fun onMicTapped() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            statusView?.text = getString(R.string.mic_permission_required)
            return
        }
        upgradeToMicrophoneService()
        engine.onMicPressed()
    }

    private fun updateViews() {
        val status = statusView ?: return
        val state = engine.uiState.value
        val prompt = engine.prompt.value

        status.text = PanelUi.statusText(
            handsFreeActive = engine.handsFreeActive.value,
            handsFreeStatus = engine.statusText.value,
            prompt = prompt,
            state = state
        )

        val partial = engine.partialAnswer.value
        partialView?.apply {
            if (state is AssistantEngine.UiState.THINKING && partial.isNotBlank()) {
                text = partial
                visibility = View.VISIBLE
            } else {
                visibility = View.GONE
            }
        }

        val last = engine.messages.value.lastOrNull()
        messageView?.text = if (last != null) {
            PanelUi.messageText(last.isUser, last.text)
        } else {
            getString(R.string.floating_hint)
        }

        // Yes/No quick replies show only when Arc asks for confirmation.
        quickRow?.visibility = if (PanelUi.showQuickReplies(prompt)) View.VISIBLE else View.GONE
        val hint = when (PanelUi.hintFor(prompt)) {
            PanelUi.Hint.CONFIRM -> getString(R.string.floating_input_confirm_hint)
            PanelUi.Hint.ANSWER -> getString(R.string.floating_input_answer_hint)
            PanelUi.Hint.MESSAGE -> getString(R.string.floating_input_hint)
        }
        inputField?.takeIf { it.hint?.toString() != hint }?.hint = hint

        micButton?.text = PanelUi.micLabel(
            listening = state is AssistantEngine.UiState.LISTENING,
            speaking = state is AssistantEngine.UiState.SPEAKING
        )
    }

    private fun makeDraggable(
        view: View,
        params: WindowManager.LayoutParams,
        onTap: (() -> Unit)?
    ) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                    if (moved) {
                        val (screenW, screenH) = screenSize()
                        val viewW = if (v.width > 0) v.width else params.width.coerceAtLeast(0)
                        val viewH = if (v.height > 0) v.height else params.height.coerceAtLeast(0)
                        val maxX = maxOf(0, screenW - viewW)
                        val maxY = maxOf(0, screenH - viewH)
                        params.x = (startX + dx.toInt()).coerceIn(0, maxX)
                        params.y = (startY + dy.toInt()).coerceIn(0, maxY)
                        if (v.isAttachedToWindow) {
                            try {
                                windowManager.updateViewLayout(v, params)
                            } catch (e: Exception) {
                                // Ignore layout races.
                            }
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onTap?.invoke()
                    true
                }
                else -> false
            }
        }
    }

    // ---------- Notification ----------

    private fun startForegroundCompat(notification: Notification) {
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val wantsMic = repository.handsFreeEnabled.value && micGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (wantsMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(notificationId, notification, type)
        } else {
            // Android 10 to 13 use the manifest types. Sound access is checked when the mic is used.
            startForeground(notificationId, notification)
        }
    }

    /** Adds the microphone service type on Android 14+ before Arc listens from the overlay. */
    private fun upgradeToMicrophoneService() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        try {
            startForeground(
                notificationId,
                createNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } catch (e: Exception) {
            // Keep the overlay alive even if the type upgrade is blocked.
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            channelId,
            "Floating Assistant",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val stopIntent = Intent(this, FloatingAssistantService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.floating_notification_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openPendingIntent)
            .addAction(android.R.drawable.ic_delete, getString(R.string.floating_close), stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        minimizeJob?.cancel()
        if (engine.uiState.value is AssistantEngine.UiState.LISTENING && !engine.handsFreeActive.value) {
            engine.onMicPressed()
        }
        removeBubble()
        removePanel()
        serviceScope.cancel()
        // If the floating window is still wanted, the system stopped this service.
        if (blockedStart) {
            repository.setServiceIssue(ServiceIssue.REBOOT_FAILED)
        } else if (repository.floatingEnabled.value) {
            repository.setServiceIssue(ServiceIssue.STOPPED)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "STOP_FLOATING_SERVICE"
        const val ACTION_OPEN_PANEL = "OPEN_FLOATING_PANEL"

        @Volatile
        var isRunning: Boolean = false
            private set
    }
}
