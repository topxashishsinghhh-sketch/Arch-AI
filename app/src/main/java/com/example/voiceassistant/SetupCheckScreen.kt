package com.example.voiceassistant

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private data class SetupStatus(
    val mic: Boolean,
    val notifications: Boolean,
    val overlay: Boolean,
    val contacts: Boolean,
    val phone: Boolean,
    val batteryOff: Boolean,
    val assistant: Boolean,
    val writeSettings: Boolean,
    val dndAccess: Boolean,
    val notificationAccess: Boolean
)

private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun readStatus(context: Context): SetupStatus {
    val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        true
    }
    val powerManager = context.getSystemService(PowerManager::class.java)
    val batteryOff = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    return SetupStatus(
        mic = hasPermission(context, Manifest.permission.RECORD_AUDIO),
        notifications = notifications,
        overlay = Settings.canDrawOverlays(context),
        contacts = hasPermission(context, Manifest.permission.READ_CONTACTS),
        phone = hasPermission(context, Manifest.permission.CALL_PHONE),
        batteryOff = batteryOff,
        assistant = isDefaultAssistant(context),
        writeSettings = Settings.System.canWrite(context),
        dndAccess = dndAccessGranted(context),
        notificationAccess = notificationAccessGranted(context)
    )
}

private fun dndAccessGranted(context: Context): Boolean {
    val manager = context.getSystemService(NotificationManager::class.java)
    return manager?.isNotificationPolicyAccessGranted == true
}

private fun notificationAccessGranted(context: Context): Boolean =
    androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)

private fun openWriteSettingsScreen(context: Context) {
    try {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        // Device has no write settings screen.
    }
}

private fun openDndAccessScreen(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        // Device has no Do Not Disturb access screen.
    }
}

private fun openNotificationAccessScreen(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        // Device has no notification access screen.
    }
}

private fun isDefaultAssistant(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        return roleManager?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
    }
    val current = Settings.Secure.getString(context.contentResolver, "voice_interaction_service")
    return current?.contains(context.packageName) == true
}

private fun requestDefaultAssistant(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true) {
                context.startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
                return
            }
        }
        context.startActivity(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        // Device has no assistant settings screen.
    }
}

private fun sendTestNotification(context: Context) {
    try {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channelId = "setup_test_channel"
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Setup test", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.setup_notification_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setAutoCancel(true)
            .build()
        manager.notify(1003, notification)
    } catch (e: Exception) {
        // Ignore notification errors.
    }
}

private fun countContacts(context: Context): Int {
    return try {
        context.contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(ContactsContract.Contacts._ID),
            null,
            null,
            null
        )?.use { it.count } ?: -1
    } catch (e: Exception) {
        -1
    }
}

private fun openOverlaySettings(context: Context) {
    try {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (e: Exception) {
        // Device has no overlay settings screen.
    }
}

fun openBatterySettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    } catch (e: Exception) {
        // Ignore if the device does not support this screen.
    }
}

@Composable
fun SetupCheckScreen(
    viewModel: VoiceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var micMessage by remember { mutableStateOf("") }
    var notificationMessage by remember { mutableStateOf("") }
    var floatingMessage by remember { mutableStateOf("") }
    var contactsMessage by remember { mutableStateOf("") }
    var wakeMessage by remember { mutableStateOf("") }
    var assistantMessage by remember { mutableStateOf("") }

    // Refresh the status while the screen is open, so changes from system screens show up.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }

    val status = remember(tick) { readStatus(context) }
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val wakeWord = viewModel.wakeWordLabel()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        tick++
    }

    val okColor = Color(0xFF2E7D32)
    val fixColor = MaterialTheme.colorScheme.error

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.setup_check),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = stringResource(R.string.setup_check_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        ServiceIssueBanner(viewModel)
        Spacer(modifier = Modifier.height(8.dp))

        SetupRow(
            title = stringResource(R.string.setup_mic_title),
            note = stringResource(R.string.setup_mic_note),
            ok = status.mic,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                Button(onClick = {
                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                }) {
                    Text(stringResource(R.string.setup_grant))
                }
                Button(onClick = {
                    if (!status.mic) {
                        micMessage = context.getString(R.string.setup_mic_needed)
                    } else if (handsFreeEnabled) {
                        micMessage = context.getString(R.string.setup_mic_turn_off_hands_free)
                    } else {
                        micMessage = context.getString(R.string.setup_mic_test_hint)
                        viewModel.onMicPressed()
                    }
                }) {
                    Text(stringResource(R.string.setup_test_mic))
                }
            }
        )
        if (micMessage.isNotBlank() || statusText != "Idle") {
            Text(
                text = if (handsFreeEnabled) micMessage else listOf(micMessage, statusText)
                    .filter { it.isNotBlank() }
                    .joinToString("\n"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        SetupRow(
            title = stringResource(R.string.setup_notif_title),
            note = stringResource(R.string.setup_notif_note),
            ok = status.notifications,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(onClick = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }) {
                        Text(stringResource(R.string.setup_grant))
                    }
                }
                Button(onClick = {
                    if (!status.notifications) {
                        notificationMessage = context.getString(R.string.setup_notification_needs_permission)
                    } else {
                        sendTestNotification(context)
                        notificationMessage = context.getString(R.string.setup_notification_sent)
                    }
                }) {
                    Text(stringResource(R.string.setup_test_notification))
                }
            }
        )
        if (notificationMessage.isNotBlank()) {
            Text(
                text = notificationMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        SetupRow(
            title = stringResource(R.string.setup_overlay_title),
            note = stringResource(R.string.setup_overlay_note),
            ok = status.overlay,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.overlay) {
                    Button(onClick = { openOverlaySettings(context) }) {
                        Text(stringResource(R.string.setup_allow))
                    }
                }
                Button(onClick = {
                    if (!status.overlay) {
                        floatingMessage = context.getString(R.string.setup_overlay_needed)
                        openOverlaySettings(context)
                    } else {
                        startFloating(context)
                        floatingMessage = context.getString(R.string.setup_floating_started)
                    }
                }) {
                    Text(stringResource(R.string.setup_test_floating))
                }
            }
        )
        if (floatingMessage.isNotBlank()) {
            Text(
                text = floatingMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        SetupRow(
            title = stringResource(R.string.setup_contacts_title),
            note = stringResource(R.string.setup_contacts_note),
            ok = status.contacts,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.contacts) {
                    Button(onClick = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                    }) {
                        Text(stringResource(R.string.setup_grant))
                    }
                }
                Button(onClick = {
                    if (!status.contacts) {
                        contactsMessage = context.getString(R.string.setup_permission_needed)
                    } else {
                        val count = countContacts(context)
                        contactsMessage = if (count >= 0) {
                            context.getString(R.string.setup_contacts_found, count)
                        } else {
                            context.getString(R.string.setup_contacts_failed)
                        }
                    }
                }) {
                    Text(stringResource(R.string.setup_test_contacts))
                }
            }
        )
        if (contactsMessage.isNotBlank()) {
            Text(
                text = contactsMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        SetupRow(
            title = stringResource(R.string.setup_phone_title),
            note = stringResource(R.string.setup_phone_note),
            ok = status.phone,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.phone) {
                    Button(onClick = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE))
                    }) {
                        Text(stringResource(R.string.setup_grant))
                    }
                }
            }
        )

        SetupRow(
            title = stringResource(R.string.setup_battery_title),
            note = stringResource(R.string.setup_battery_note),
            ok = status.batteryOff,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.batteryOff) {
                    Button(onClick = { openBatterySettings(context) }) {
                        Text(stringResource(R.string.setup_disable_battery))
                    }
                }
            }
        )

        SetupRow(
            title = stringResource(R.string.setup_wake_title),
            note = stringResource(R.string.setup_wake_note),
            ok = handsFreeEnabled,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                Button(onClick = {
                    if (!handsFreeEnabled) {
                        if (!status.mic) {
                            wakeMessage = context.getString(R.string.setup_mic_needed)
                        } else {
                            viewModel.setHandsFreeEnabled(true, context)
                            wakeMessage = context.getString(R.string.setup_wake_on, wakeWord)
                        }
                    } else {
                        viewModel.setHandsFreeEnabled(false, context)
                        wakeMessage = context.getString(R.string.setup_wake_off)
                    }
                }) {
                    Text(
                        stringResource(
                            if (handsFreeEnabled) R.string.setup_turn_off else R.string.setup_turn_on
                        )
                    )
                }
            }
        )
        val wakeInfo = when {
            wakeMessage.isNotBlank() -> wakeMessage
            handsFreeEnabled -> {
                val wakeStatus = if (statusText.startsWith("Wake word") || statusText.startsWith("Listening for wake word")) {
                    statusText
                } else {
                    stringResource(R.string.setup_wake_on, wakeWord)
                }
                wakeStatus
            }
            else -> stringResource(R.string.setup_wake_off)
        }
        Text(
            text = wakeInfo,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        SetupRow(
            title = stringResource(R.string.setup_assistant_title),
            note = stringResource(R.string.setup_assistant_note),
            ok = status.assistant,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                Button(onClick = {
                    if (!status.assistant) {
                        requestDefaultAssistant(context)
                        assistantMessage = context.getString(R.string.setup_assistant_opened)
                    }
                }) {
                    Text(stringResource(R.string.setup_set_assistant))
                }
            }
        )
        if (assistantMessage.isNotBlank()) {
            Text(
                text = assistantMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        SetupRow(
            title = stringResource(R.string.setup_write_title),
            note = stringResource(R.string.setup_write_note),
            ok = status.writeSettings,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.writeSettings) {
                    Button(onClick = { openWriteSettingsScreen(context) }) {
                        Text(stringResource(R.string.setup_open_settings))
                    }
                }
            }
        )

        SetupRow(
            title = stringResource(R.string.setup_dnd_title),
            note = stringResource(R.string.setup_dnd_note),
            ok = status.dndAccess,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.dndAccess) {
                    Button(onClick = { openDndAccessScreen(context) }) {
                        Text(stringResource(R.string.setup_open_settings))
                    }
                }
            }
        )

        SetupRow(
            title = stringResource(R.string.setup_listener_title),
            note = stringResource(R.string.setup_listener_note),
            ok = status.notificationAccess,
            okColor = okColor,
            fixColor = fixColor,
            actions = {
                if (!status.notificationAccess) {
                    Button(onClick = { openNotificationAccessScreen(context) }) {
                        Text(stringResource(R.string.setup_open_settings))
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.setup_done))
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SetupRow(
    title: String,
    note: String,
    ok: Boolean,
    okColor: Color,
    fixColor: Color,
    actions: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(if (ok) R.string.setup_ok else R.string.setup_needs_fix),
                color = if (ok) okColor else fixColor,
                style = MaterialTheme.typography.labelMedium
            )
        }
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            actions()
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
