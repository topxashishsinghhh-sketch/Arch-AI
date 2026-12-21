package com.example.voiceassistant.ui

import android.Manifest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.voiceassistant.AssistantEngine
import com.example.voiceassistant.AssistantState
import com.example.voiceassistant.ChatMessage
import com.example.voiceassistant.HandsFreeSwitch
import com.example.voiceassistant.R
import com.example.voiceassistant.ServiceIssueBanner
import com.example.voiceassistant.VoiceViewModel
import com.example.voiceassistant.ui.OrbMode
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState

/**
 * Futuristic home screen: animated orb in the center, minimal controls, and a compact
 * conversation preview that can expand into a clean full conversation.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ArcHomeScreen(
    viewModel: VoiceViewModel,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val prompt by viewModel.prompt.collectAsState()
    val partialAnswer by viewModel.partialAnswer.collectAsState()
    val handsFreeEnabled by viewModel.handsFreeEnabled.collectAsState()
    val assistantState by viewModel.assistantState.collectAsState()

    val audioPermissionState = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    var typedInput by remember { mutableStateOf("") }
    var chatExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, chatExpanded) {
        if (chatExpanded && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val orbMode = when {
        handsFreeEnabled && assistantState == AssistantState.LISTENING -> OrbMode.LISTENING
        handsFreeEnabled && assistantState == AssistantState.THINKING -> OrbMode.THINKING
        handsFreeEnabled && assistantState == AssistantState.SPEAKING -> OrbMode.SPEAKING
        uiState is AssistantEngine.UiState.LISTENING -> OrbMode.LISTENING
        uiState is AssistantEngine.UiState.THINKING -> OrbMode.THINKING
        uiState is AssistantEngine.UiState.SPEAKING -> OrbMode.SPEAKING
        else -> OrbMode.IDLE
    }

    val micAction: () -> Unit = {
        when {
            !audioPermissionState.status.isGranted -> audioPermissionState.launchPermissionRequest()
            uiState is AssistantEngine.UiState.THINKING -> Unit
            else -> viewModel.onMicPressed()
        }
    }

    val headlineStatus = when {
        handsFreeEnabled && assistantState == AssistantState.WAKE_LISTENING -> "WAKE WORD READY"
        handsFreeEnabled && assistantState == AssistantState.LISTENING -> "LISTENING"
        handsFreeEnabled && assistantState == AssistantState.THINKING -> "THINKING"
        handsFreeEnabled && assistantState == AssistantState.SPEAKING -> "SPEAKING"
        uiState is AssistantEngine.UiState.LISTENING -> "LISTENING"
        uiState is AssistantEngine.UiState.THINKING -> "THINKING"
        uiState is AssistantEngine.UiState.SPEAKING -> "SPEAKING"
        else -> "IDLE"
    }

    val detailStatus = when {
        handsFreeEnabled -> stringResource(R.string.service_state, assistantState.name)
        else -> statusText
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ServiceIssueBanner(viewModel)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (handsFreeEnabled) Color(0xFFA78BFA) else Color(0xFF4B5563)
                        )
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (handsFreeEnabled) stringResource(R.string.hands_free_mode) else "Ready",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                HandsFreeSwitch(viewModel)
                TextButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.title_settings))
                }
            }
        }

        Text(
            text = headlineStatus,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFC4B5FD),
            letterSpacing = 3.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp)
        )

        ArcOrb(
            mode = orbMode,
            modifier = Modifier.padding(vertical = 2.dp),
            onClick = micAction
        )

        Text(
            text = detailStatus,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(bottom = 6.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                }
        )

        when (val currentPrompt = prompt) {
            is AssistantEngine.Prompt.Confirm -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1530),
                    border = BorderStroke(1.dp, Color(0xFF3B3558)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.confirmation_required),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFEDE9FE),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { viewModel.submitText("yes") }) {
                                Text(stringResource(R.string.floating_yes))
                            }
                            OutlinedButton(onClick = { viewModel.submitText("no") }) {
                                Text(stringResource(R.string.floating_no))
                            }
                        }
                    }
                }
            }
            is AssistantEngine.Prompt.Input -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1530),
                    border = BorderStroke(1.dp, Color(0xFF3B3558)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.answer_question, currentPrompt.question),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFEDE9FE),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
            AssistantEngine.Prompt.None -> Unit
        }

        if (uiState is AssistantEngine.UiState.THINKING && partialAnswer.isNotBlank()) {
            Text(
                text = partialAnswer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Minimal microphone control.
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFA78BFA), Color(0xFF6D28D9), Color(0xFF1E1B4B))
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = micAction
                )
                .semantics {
                    contentDescription = if (uiState is AssistantEngine.UiState.LISTENING ||
                        uiState is AssistantEngine.UiState.SPEAKING
                    ) {
                        "Stop"
                    } else {
                        "Microphone"
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (uiState) {
                    is AssistantEngine.UiState.LISTENING, is AssistantEngine.UiState.SPEAKING -> "■"
                    is AssistantEngine.UiState.THINKING -> "…"
                    else -> "🎙"
                },
                fontSize = 24.sp,
                color = Color.White
            )
        }

        Text(
            text = when (uiState) {
                is AssistantEngine.UiState.IDLE ->
                    if (prompt != AssistantEngine.Prompt.None) stringResource(R.string.tap_mic_and_answer)
                    else stringResource(R.string.tap_to_speak)
                is AssistantEngine.UiState.LISTENING -> stringResource(R.string.listening_tap_stop)
                is AssistantEngine.UiState.THINKING -> stringResource(R.string.thinking)
                is AssistantEngine.UiState.SPEAKING -> stringResource(R.string.speaking_tap_stop)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
        )

        if (!audioPermissionState.status.isGranted) {
            Text(
                text = stringResource(R.string.mic_permission_required),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Button(onClick = { audioPermissionState.launchPermissionRequest() }) {
                Text(stringResource(R.string.grant_permission))
            }
        }

        // Conversation preview / full conversation.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Conversation",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (messages.isNotEmpty()) {
                TextButton(onClick = { viewModel.clearConversation() }) {
                    Text(stringResource(R.string.clear_chat))
                }
            }
        }

        if (chatExpanded) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { message ->
                    ArcMessageBubble(message)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.Center
            ) {
                val preview = messages.takeLast(2)
                if (preview.isEmpty()) {
                    Text(
                        text = "Tap the orb and speak, or type a message. Say \"Hey Arc\" when hands-free mode is on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    preview.forEach { message ->
                        CompactPreviewRow(message)
                    }
                }
            }
        }

        if (messages.isNotEmpty()) {
            TextButton(onClick = { chatExpanded = !chatExpanded }) {
                Text(if (chatExpanded) "Show preview" else "Open conversation")
            }
        }

        // Typed input works in all modes.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = typedInput,
                onValueChange = { typedInput = it },
                placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val text = typedInput.trim()
                    if (text.isNotEmpty()) {
                        typedInput = ""
                        viewModel.submitText(text)
                    }
                },
                shape = RoundedCornerShape(22.dp)
            ) {
                Text(stringResource(R.string.send))
            }
        }
    }
}

@Composable
private fun CompactPreviewRow(message: ChatMessage) {
    val prefix = if (message.isUser) "You: " else "Arc: "
    Text(
        text = prefix + message.text,
        style = MaterialTheme.typography.bodySmall,
        color = if (message.isUser) Color(0xFFC4B5FD) else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    )
}

@Composable
fun ArcMessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isUser) 20.dp else 6.dp,
                bottomEnd = if (message.isUser) 6.dp else 20.dp
            ),
            color = when {
                message.isUser -> Color(0xFF6D28D9)
                message.isAction -> Color(0xFF1A1530)
                else -> Color(0xFF181826)
            },
            border = if (message.isAction) BorderStroke(1.dp, Color(0xFF3B3558)) else null,
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = message.text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isUser) Color.White else Color(0xFFEDE9FE)
            )
        }
    }
}
