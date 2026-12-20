package com.example.voiceassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

@Composable
fun ArchTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colorScheme, content = content)
}

class MainActivity : ComponentActivity() {

    private val viewModel: VoiceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ArchTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    VoiceAssistantApp(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantApp(viewModel: VoiceViewModel) {
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    Button(onClick = { showSettings = !showSettings }) {
                        Text(
                            stringResource(
                                if (showSettings) R.string.title_chat else R.string.title_settings
                            )
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        if (showSettings) {
            SettingsScreen(viewModel, Modifier.padding(paddingValues))
        } else {
            VoiceAssistantScreen(viewModel, Modifier.padding(paddingValues))
        }
    }
}

@Composable
fun HandsFreeSwitch(viewModel: VoiceViewModel) {
    val context = LocalContext.current
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) {
            viewModel.setHandsFreeEnabled(true, context)
        }
    }

    Switch(
        checked = handsFreeEnabled,
        onCheckedChange = { checked ->
            if (!checked) {
                viewModel.setHandsFreeEnabled(false, context)
            } else {
                val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    needed.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                val missing = needed.filter {
                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                }
                if (missing.isEmpty()) {
                    viewModel.setHandsFreeEnabled(true, context)
                } else {
                    launcher.launch(missing.toTypedArray())
                }
            }
        },
        modifier = Modifier.semantics {
            contentDescription = "Hands-free mode"
        }
    )
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionRow(label: String, permission: String) {
    val permissionState = rememberPermissionState(permission)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label)
        if (permissionState.status.isGranted) {
            Text(stringResource(R.string.granted), color = Color(0xFF2E7D32))
        } else {
            Button(onClick = { permissionState.launchPermissionRequest() }) {
                Text(stringResource(R.string.grant))
            }
        }
    }
}

@Composable
fun SettingsScreen(viewModel: VoiceViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val directCallingEnabled by viewModel.directCallingEnabled.collectAsState()
    val followUpEnabled by viewModel.followUpEnabled.collectAsState()
    val earconEnabled by viewModel.earconEnabled.collectAsState()
    val sensitivity by viewModel.sensitivity.collectAsState()
    val historyEnabled by viewModel.historyEnabled.collectAsState()
    var sensitivityValue by remember(sensitivity) { mutableStateOf(sensitivity) }

    var apiKeyInput by remember { mutableStateOf("") }
    var keyStatus by remember {
        mutableStateOf(
            if (viewModel.hasApiKey()) {
                context.getString(R.string.key_saved)
            } else {
                context.getString(R.string.no_key)
            }
        )
    }
    val wakeName by viewModel.wakeWordName.collectAsState()
    var wakeWordInput by remember(wakeName) { mutableStateOf(wakeName) }
    var wakeWordStatus by remember { mutableStateOf("") }
    val wakeWord = viewModel.wakeWordLabel()
    val wakeLabel = stringResource(R.string.wake_word_label, wakeWord)
    val sensitivityLabel = stringResource(
        R.string.sensitivity_label,
        "%.2f".format(sensitivityValue)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.title_settings),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
            text = stringResource(R.string.section_ai),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = { Text(stringResource(R.string.gemini_key_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val key = apiKeyInput.trim()
                if (key.isNotEmpty()) {
                    val saved = viewModel.setApiKey(key)
                    apiKeyInput = ""
                    keyStatus = if (saved && viewModel.hasApiKey()) {
                        context.getString(R.string.key_saved)
                    } else {
                        context.getString(R.string.key_save_failed)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.save_key))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = keyStatus,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                viewModel.clearApiKey()
                apiKeyInput = ""
                keyStatus = context.getString(R.string.key_removed)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.remove_key))
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.section_hands_free),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.hands_free_mode_wake))
            HandsFreeSwitch(viewModel)
        }
        Text(
            text = wakeLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.wake_word_custom_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = wakeWordInput,
            onValueChange = { wakeWordInput = it },
            label = { Text(stringResource(R.string.wake_word_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.wake_word_name_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                viewModel.setWakeWordName(wakeWordInput)
                wakeWordStatus = context.getString(R.string.wake_word_saved, viewModel.wakeWordLabel())
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.save_wake_word))
        }
        if (wakeWordStatus.isNotBlank()) {
            Text(
                text = wakeWordStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.follow_up_window))
            Switch(
                checked = followUpEnabled,
                onCheckedChange = { viewModel.setFollowUpEnabled(it) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.earcon_wake))
            Switch(
                checked = earconEnabled,
                onCheckedChange = { viewModel.setEarconEnabled(it) }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(sensitivityLabel)
        Slider(
            value = sensitivityValue,
            onValueChange = { sensitivityValue = it },
            onValueChangeFinished = { viewModel.setSensitivity(sensitivityValue) },
            valueRange = 0.1f..0.9f,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = sensitivityLabel }
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.section_privacy),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.save_history))
            Switch(
                checked = historyEnabled,
                onCheckedChange = { viewModel.setHistoryEnabled(it) }
            )
        }
        Text(
            text = stringResource(R.string.history_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.security_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.security_key_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.security_data_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                viewModel.deleteAllData(context)
                apiKeyInput = ""
                keyStatus = context.getString(R.string.no_key)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.delete_all))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.delete_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.direct_calling))
            Switch(
                checked = directCallingEnabled,
                onCheckedChange = { viewModel.setDirectCalling(it) }
            )
        }
        Text(
            text = stringResource(R.string.direct_calling_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        FloatingWindowSection(context)

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.section_permissions),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        PermissionRow(stringResource(R.string.perm_microphone), Manifest.permission.RECORD_AUDIO)
        PermissionRow(stringResource(R.string.perm_contacts), Manifest.permission.READ_CONTACTS)
        PermissionRow(stringResource(R.string.perm_phone), Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionRow(stringResource(R.string.perm_notifications), Manifest.permission.POST_NOTIFICATIONS)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.section_battery),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Button(
            onClick = {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    // Ignore if the device does not support this screen.
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.disable_battery))
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.battery_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun FloatingWindowSection(context: android.content.Context) {
    var running by remember { mutableStateOf(FloatingAssistantService.isRunning) }
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(context)) {
            startFloating(context)
            running = true
        }
    }

    Text(
        text = stringResource(R.string.section_floating),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    Text(
        text = stringResource(R.string.floating_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
    Button(
        onClick = {
            if (running) {
                context.stopService(Intent(context, FloatingAssistantService::class.java))
                running = false
            } else if (Settings.canDrawOverlays(context)) {
                startFloating(context)
                running = true
            } else {
                try {
                    overlayLauncher.launch(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                } catch (e: Exception) {
                    // Device has no overlay settings screen.
                }
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            stringResource(
                if (running) R.string.floating_stop else R.string.floating_start
            )
        )
    }
}

private fun startFloating(context: android.content.Context) {
    val intent = Intent(context, FloatingAssistantService::class.java)
    ContextCompat.startForegroundService(context, intent)
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VoiceAssistantScreen(viewModel: VoiceViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val prompt by viewModel.prompt.collectAsState()
    val partialAnswer by viewModel.partialAnswer.collectAsState()
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val assistantState by viewModel.assistantState.collectAsState()
    val listState = rememberLazyListState()

    val audioPermissionState = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    val wakeWord = viewModel.wakeWordLabel()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.hands_free_mode))
            HandsFreeSwitch(viewModel)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (handsFreeEnabled) {
                stringResource(R.string.service_state, assistantState.name)
            } else {
                statusText
            },
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                handsFreeEnabled && assistantState == AssistantState.LISTENING -> Color.Red
                handsFreeEnabled && assistantState == AssistantState.THINKING -> Color.Blue
                handsFreeEnabled && assistantState == AssistantState.SPEAKING -> Color(0xFF2E7D32)
                handsFreeEnabled && assistantState == AssistantState.WAKE_LISTENING -> Color(0xFFEF6C00)
                uiState is AssistantEngine.UiState.LISTENING -> Color.Red
                uiState is AssistantEngine.UiState.THINKING -> Color.Blue
                uiState is AssistantEngine.UiState.SPEAKING -> Color(0xFF2E7D32)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier
                .padding(bottom = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center
        )

        if (handsFreeEnabled && statusText.startsWith("Wake word")) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        when (val currentPrompt = prompt) {
            is AssistantEngine.Prompt.Confirm -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Text(
                        text = stringResource(R.string.confirmation_required),
                        modifier = Modifier.padding(8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            is AssistantEngine.Prompt.Input -> {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Text(
                        text = stringResource(R.string.answer_question, currentPrompt.question),
                        modifier = Modifier.padding(8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            AssistantEngine.Prompt.None -> Unit
        }

        if (uiState is AssistantEngine.UiState.THINKING && partialAnswer.isNotBlank()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = partialAnswer,
                    modifier = Modifier
                        .padding(12.dp)
                        .semantics {
                            contentDescription = "Answer so far"
                            liveRegion = LiveRegionMode.Polite
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { message ->
                ChatMessageItem(message = message)
            }
        }

        if (!audioPermissionState.status.isGranted) {
            Text(
                text = stringResource(R.string.mic_permission_required),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Button(
                onClick = { audioPermissionState.launchPermissionRequest() }
            ) {
                Text(stringResource(R.string.grant_permission))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (!handsFreeEnabled) {
            val micDescription = when (uiState) {
                is AssistantEngine.UiState.LISTENING, is AssistantEngine.UiState.SPEAKING ->
                    stringResource(R.string.stop_button)
                else -> stringResource(R.string.mic_button)
            }
            Button(
                onClick = {
                    if (audioPermissionState.status.isGranted) {
                        viewModel.onMicPressed()
                    } else {
                        audioPermissionState.launchPermissionRequest()
                    }
                },
                modifier = Modifier
                    .size(80.dp)
                    .semantics { contentDescription = micDescription },
                shape = CircleShape,
                enabled = audioPermissionState.status.isGranted &&
                    uiState !is AssistantEngine.UiState.THINKING
            ) {
                Text(
                    text = when (uiState) {
                        is AssistantEngine.UiState.LISTENING -> "⏹"
                        is AssistantEngine.UiState.SPEAKING -> "⏹"
                        else -> "🎤"
                    },
                    style = MaterialTheme.typography.headlineLarge
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = when (uiState) {
                    is AssistantEngine.UiState.IDLE ->
                        if (prompt != AssistantEngine.Prompt.None) {
                            stringResource(R.string.tap_mic_and_answer)
                        } else {
                            stringResource(R.string.tap_to_speak)
                        }
                    is AssistantEngine.UiState.LISTENING -> stringResource(R.string.listening_tap_stop)
                    is AssistantEngine.UiState.THINKING -> stringResource(R.string.thinking)
                    is AssistantEngine.UiState.SPEAKING -> stringResource(R.string.speaking_tap_stop)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = stringResource(R.string.say_wake_word, wakeWord),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ChatMessageItem(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.8f),
            shape = if (message.isAction) RoundedCornerShape(16.dp) else RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    message.isUser -> MaterialTheme.colorScheme.primary
                    message.isAction -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
            )
        ) {
            Text(
                text = if (message.isAction) "⚡ ${message.text}" else message.text,
                modifier = Modifier.padding(12.dp),
                color = when {
                    message.isUser -> MaterialTheme.colorScheme.onPrimary
                    message.isAction -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
    }
}
