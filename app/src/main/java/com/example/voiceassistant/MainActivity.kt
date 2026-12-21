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
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.voiceassistant.ui.ArcHomeScreen
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

@Composable
fun ArchTheme(content: @Composable () -> Unit) {
    // Futuristic dark identity: deep black, charcoal surfaces, violet accents.
    val colorScheme = darkColorScheme(
        primary = Color(0xFF8B5CF6),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF2E1A5E),
        onPrimaryContainer = Color(0xFFEDE9FE),
        secondary = Color(0xFFA78BFA),
        onSecondary = Color(0xFF160B2E),
        secondaryContainer = Color(0xFF1F1835),
        onSecondaryContainer = Color(0xFFE9E3FF),
        tertiary = Color(0xFFC4B5FD),
        onTertiary = Color(0xFF120726),
        tertiaryContainer = Color(0xFF241A3D),
        onTertiaryContainer = Color(0xFFEDE9FE),
        background = Color(0xFF07070C),
        onBackground = Color(0xFFEDE9FE),
        surface = Color(0xFF101018),
        onSurface = Color(0xFFEDE9FE),
        surfaceVariant = Color(0xFF191927),
        onSurfaceVariant = Color(0xFFB9B4D0),
        outline = Color(0xFF3B3558),
        error = Color(0xFFF87171)
    )
    MaterialTheme(colorScheme = colorScheme, content = content)
}

class MainActivity : ComponentActivity() {

    private val viewModel: VoiceViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        viewModel.checkServiceHealth(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ArchTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF0B0814),
                                    Color(0xFF07070C),
                                    Color(0xFF05050A)
                                )
                            )
                        )
                ) {
                    VoiceAssistantApp(viewModel)
                }
            }
        }
        handleAssistIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAssistIntent(intent)
    }

    /** Long press on Home or the power button starts Arc with ACTION_ASSIST. */
    private fun handleAssistIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_ASSIST) return
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (micGranted && !viewModel.handsFreeEnabled.value) {
            viewModel.onMicPressed()
        }
        intent.action = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantApp(viewModel: VoiceViewModel) {
    var showSettings by remember { mutableStateOf(false) }
    var showSetup by remember { mutableStateOf(false) }
    val lockEnabled by viewModel.settingsLockEnabled.collectAsState()
    // True after the correct PIN is entered. Going back to Chat locks Settings again.
    var settingsUnlocked by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 6.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = Color(0xFFC4B5FD)
                ),
                actions = {
                    if (showSettings) {
                        Button(onClick = {
                            showSettings = false
                            showSetup = false
                            settingsUnlocked = false
                        }) {
                            Text(stringResource(R.string.title_chat))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (!showSettings) {
            ArcHomeScreen(
                viewModel = viewModel,
                modifier = Modifier.padding(paddingValues),
                onOpenSettings = {
                    showSettings = true
                    showSetup = false
                    settingsUnlocked = false
                }
            )
        } else if (lockEnabled && !settingsUnlocked) {
            SettingsLockScreen(
                viewModel = viewModel,
                onUnlocked = { settingsUnlocked = true },
                modifier = Modifier.padding(paddingValues)
            )
        } else if (showSetup) {
            SetupCheckScreen(
                viewModel = viewModel,
                onBack = { showSetup = false },
                modifier = Modifier.padding(paddingValues)
            )
        } else {
            SettingsScreen(
                viewModel = viewModel,
                onOpenSetup = { showSetup = true },
                modifier = Modifier.padding(paddingValues)
            )
        }
    }
}

/** Asks for the Settings PIN before Settings opens. */
@Composable
fun SettingsLockScreen(
    viewModel: VoiceViewModel,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "🔒",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Text(
            text = stringResource(R.string.settings_locked_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = stringResource(R.string.settings_locked_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(8) },
            label = { Text(stringResource(R.string.pin_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth()
        )
        if (error.isNotBlank()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = {
                if (viewModel.verifySettingsPin(pin)) {
                    pin = ""
                    error = ""
                    onUnlocked()
                } else {
                    error = "Wrong PIN. Try again."
                    pin = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.unlock))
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
fun SettingsScreen(
    viewModel: VoiceViewModel,
    onOpenSetup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val followUpEnabled by viewModel.followUpEnabled.collectAsState()
    val earconEnabled by viewModel.earconEnabled.collectAsState()
    val sensitivity by viewModel.sensitivity.collectAsState()
    val historyEnabled by viewModel.historyEnabled.collectAsState()
    val pauseWakeOnScreenOff by viewModel.pauseWakeWhenScreenOff.collectAsState()
    var sensitivityValue by remember(sensitivity) { mutableStateOf(sensitivity) }
    val preferredName by viewModel.preferredName.collectAsState()
    val language by viewModel.recognizerLanguage.collectAsState()
    val personality by viewModel.personality.collectAsState()
    val speechRate by viewModel.speechRate.collectAsState()
    val voiceVolume by viewModel.voiceVolume.collectAsState()
    val musicApp by viewModel.musicApp.collectAsState()
    val favouriteMusic by viewModel.favouriteMusic.collectAsState()
    var preferredNameInput by remember(preferredName) { mutableStateOf(preferredName) }
    var nameStatus by remember { mutableStateOf("") }
    var speechRateValue by remember(speechRate) { mutableStateOf(speechRate) }
    var voiceVolumeValue by remember(voiceVolume) { mutableStateOf(voiceVolume) }
    var favouriteMusicInput by remember(favouriteMusic) { mutableStateOf(favouriteMusic) }
    var musicStatus by remember { mutableStateOf("") }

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

        ServiceIssueBanner(viewModel)

        Button(
            onClick = onOpenSetup,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.setup_open))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.setup_check_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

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
            text = stringResource(R.string.hands_free_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.pause_wake_screen_off))
                Text(
                    text = stringResource(R.string.pause_wake_screen_off_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = pauseWakeOnScreenOff,
                onCheckedChange = { viewModel.setPauseWakeOnScreenOff(it) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.section_personalization),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = preferredNameInput,
            onValueChange = { preferredNameInput = it },
            label = { Text(stringResource(R.string.preferred_name_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.preferred_name_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                viewModel.setPreferredName(preferredNameInput)
                nameStatus = context.getString(R.string.name_saved)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.save_name))
        }
        if (nameStatus.isNotBlank()) {
            Text(
                text = nameStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.language_label),
            style = MaterialTheme.typography.titleSmall
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArcChoice(
                label = stringResource(R.string.language_auto),
                selected = language == SpeechLanguage.AUTO,
                onClick = { viewModel.setRecognizerLanguage(SpeechLanguage.AUTO) }
            )
            ArcChoice(
                label = stringResource(R.string.language_english),
                selected = language == SpeechLanguage.ENGLISH,
                onClick = { viewModel.setRecognizerLanguage(SpeechLanguage.ENGLISH) }
            )
            ArcChoice(
                label = stringResource(R.string.language_hindi),
                selected = language == SpeechLanguage.HINDI,
                onClick = { viewModel.setRecognizerLanguage(SpeechLanguage.HINDI) }
            )
            ArcChoice(
                label = stringResource(R.string.language_hinglish),
                selected = language == SpeechLanguage.HINGLISH,
                onClick = { viewModel.setRecognizerLanguage(SpeechLanguage.HINGLISH) }
            )
        }
        Text(
            text = stringResource(R.string.language_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.personality_label),
            style = MaterialTheme.typography.titleSmall
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArcChoice(
                label = stringResource(R.string.personality_friendly),
                selected = personality == AssistantRepository.PERSONALITY_FRIENDLY,
                onClick = { viewModel.setPersonality(AssistantRepository.PERSONALITY_FRIENDLY) },
                modifier = Modifier.weight(1f)
            )
            ArcChoice(
                label = stringResource(R.string.personality_brief),
                selected = personality == AssistantRepository.PERSONALITY_BRIEF,
                onClick = { viewModel.setPersonality(AssistantRepository.PERSONALITY_BRIEF) },
                modifier = Modifier.weight(1f)
            )
            ArcChoice(
                label = stringResource(R.string.personality_playful),
                selected = personality == AssistantRepository.PERSONALITY_PLAYFUL,
                onClick = { viewModel.setPersonality(AssistantRepository.PERSONALITY_PLAYFUL) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.section_voice),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(stringResource(R.string.speech_rate_label, "%.2f".format(speechRateValue)))
        Slider(
            value = speechRateValue,
            onValueChange = { speechRateValue = it },
            onValueChangeFinished = { viewModel.setSpeechRate(speechRateValue) },
            valueRange = 0.7f..1.4f,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(R.string.voice_volume_label, "%d%%".format((voiceVolumeValue * 100).toInt())))
        Slider(
            value = voiceVolumeValue,
            onValueChange = { voiceVolumeValue = it },
            onValueChangeFinished = { viewModel.setVoiceVolume(voiceVolumeValue) },
            valueRange = 0.2f..1.0f,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.section_music),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.music_app_label),
            style = MaterialTheme.typography.titleSmall
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArcChoice(
                label = stringResource(R.string.music_youtube),
                selected = musicApp == MusicPlatform.YOUTUBE.key,
                onClick = { viewModel.setMusicApp(MusicPlatform.YOUTUBE.key) }
            )
            ArcChoice(
                label = stringResource(R.string.music_ytmusic),
                selected = musicApp == MusicPlatform.YOUTUBE_MUSIC.key,
                onClick = { viewModel.setMusicApp(MusicPlatform.YOUTUBE_MUSIC.key) }
            )
            ArcChoice(
                label = stringResource(R.string.music_spotify),
                selected = musicApp == MusicPlatform.SPOTIFY.key,
                onClick = { viewModel.setMusicApp(MusicPlatform.SPOTIFY.key) }
            )
        }
        OutlinedTextField(
            value = favouriteMusicInput,
            onValueChange = { favouriteMusicInput = it },
            label = { Text(stringResource(R.string.favourite_music_label)) },
            placeholder = { Text(stringResource(R.string.favourite_music_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                viewModel.setFavouriteMusic(favouriteMusicInput)
                musicStatus = context.getString(R.string.music_saved)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.save_music))
        }
        if (musicStatus.isNotBlank()) {
            Text(
                text = musicStatus,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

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

        Spacer(modifier = Modifier.height(16.dp))

        SettingsLockSection(viewModel)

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

        FloatingWindowSection(context)

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.section_permissions),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        PermissionRow(stringResource(R.string.perm_microphone), Manifest.permission.RECORD_AUDIO)
        PermissionRow(stringResource(R.string.perm_contacts), Manifest.permission.READ_CONTACTS)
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
fun SettingsLockSection(viewModel: VoiceViewModel) {
    val context = LocalContext.current
    val lockEnabled by viewModel.settingsLockEnabled.collectAsState()
    var pinInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Text(
        text = stringResource(R.string.settings_lock_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(bottom = 4.dp)
    )
    Text(
        text = stringResource(R.string.settings_lock_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (lockEnabled) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.settings_lock_on),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF2E7D32)
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = pinInput,
        onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(8) },
        label = {
            Text(stringResource(if (lockEnabled) R.string.pin_new_label else R.string.pin_label))
        },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    Button(
        onClick = {
            message = if (viewModel.setSettingsPin(pinInput)) {
                pinInput = ""
                context.getString(R.string.pin_saved)
            } else {
                context.getString(R.string.pin_invalid)
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(if (lockEnabled) R.string.save_pin else R.string.set_pin))
    }
    if (lockEnabled) {
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                viewModel.clearSettingsPin()
                pinInput = ""
                message = context.getString(R.string.pin_removed)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.remove_pin))
        }
    }
    if (message.isNotBlank()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
                AssistantRepository.getInstance(context).setFloatingEnabled(false)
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

fun startFloating(context: android.content.Context) {
    AssistantRepository.getInstance(context).setFloatingEnabled(true)
    val intent = Intent(context, FloatingAssistantService::class.java)
    ContextCompat.startForegroundService(context, intent)
}

/** Shows a clear message and a restart button when the phone stopped a service. */
@Composable
fun ServiceIssueBanner(viewModel: VoiceViewModel) {
    val issue by viewModel.serviceIssue.collectAsState()
    if (issue == ServiceIssue.NONE) return
    val context = LocalContext.current
    val message = when (issue) {
        ServiceIssue.REBOOT_FAILED -> stringResource(R.string.service_issue_reboot)
        else -> stringResource(R.string.service_issue_stopped)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = { viewModel.restartServices(context) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.restart_arc))
        }
    }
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
    var typedInput by remember { mutableStateOf("") }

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
        ServiceIssueBanner(viewModel)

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

        if (messages.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Welcome to Arc",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Tap the mic and speak, or type a message. Say \"Hey Arc\" to start hands-free mode. Open Settings to add your Gemini API key.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (messages.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = { viewModel.clearConversation() }) {
                    Text(stringResource(R.string.clear_chat))
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { message ->
                ChatMessageItem(message = message)
            }
        }

        // Typed input works for all modes, including hands-free.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = typedInput,
                onValueChange = { typedInput = it },
                placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val text = typedInput.trim()
                    if (text.isNotEmpty()) {
                        typedInput = ""
                        viewModel.submitText(text)
                    }
                }
            ) {
                Text(stringResource(R.string.send))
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
private fun ArcChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) {
            Text(label, maxLines = 1)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Text(label, maxLines = 1)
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
