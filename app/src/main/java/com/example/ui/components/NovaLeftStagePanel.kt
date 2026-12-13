package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AiUiState
import com.example.data.AvatarMotionMode
import com.example.data.ChatMessage
import com.example.data.MessageSender
import com.example.data.NovaMood
import com.example.data.NovaSettings
import com.example.data.VoiceProfile
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCrimson
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaNavySurface
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright
import com.example.ui.theme.NovaVioletContainer

@Composable
fun NovaLeftStagePanel(
    mood: NovaMood,
    motionMode: AvatarMotionMode,
    isSpeaking: Boolean,
    isListening: Boolean,
    audioAmplitude: Float,
    settings: NovaSettings,
    voiceProfile: VoiceProfile,
    voiceLockStatus: String?,
    chatMessages: List<ChatMessage>,
    aiUiState: AiUiState,
    onSendPrompt: (String) -> Unit,
    onMicClick: () -> Unit,
    onStopSpeak: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenLiveStage: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleMood: () -> Unit,
    onMotionModeChanged: (AvatarMotionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(chatMessages.size, aiUiState) {
        if (chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatMessages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaNavySurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Command Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (aiUiState is AiUiState.Loading || aiUiState is AiUiState.Streaming) NovaVioletBright else NovaEmerald)
                )
                Spacer(Modifier.width(7.dp))
                Column {
                    Text(
                        text = "NOVA",
                        style = MaterialTheme.typography.titleLarge,
                        color = NovaTextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "${mood.label} • ${if (settings.workerEndpointUrl.isNotBlank()) "Worker" else "Gemini"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Bilingual switch chip
                Surface(
                    color = NovaCardElevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(999.dp))
                        .clickable(onClick = onToggleLanguage)
                        .testTag("language_toggle_chip")
                ) {
                    Text(
                        text = settings.language.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                    )
                }

                // Voice lock badge
                Surface(
                    color = if (settings.voiceLockEnabled) NovaEmerald.copy(alpha = 0.14f) else NovaCardElevated,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(
                            1.dp,
                            if (settings.voiceLockEnabled) NovaEmerald.copy(alpha = 0.5f) else NovaBorderGlow,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable(onClick = onOpenSettings)
                        .testTag("voice_lock_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (settings.voiceLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Voice Lock Status",
                            tint = if (settings.voiceLockEnabled) NovaEmerald else NovaTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        if (voiceProfile.isCalibrated) {
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${voiceProfile.medianPitchHz.toInt()}Hz",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.voiceLockEnabled) NovaEmerald else NovaTextSecondary
                            )
                        }
                    }
                }

                FilledTonalIconButton(
                    onClick = onOpenLiveStage,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_live_stage_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NovaVioletContainer,
                        contentColor = NovaVioletBright
                    )
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Live Video/Voice Mode", modifier = Modifier.size(19.dp))
                }

                FilledTonalIconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("open_settings_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NovaCardElevated,
                        contentColor = NovaTextPrimary
                    )
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Full-Body Animated Avatar Stage Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.52f)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(22.dp))
        ) {
            NovaAvatarStage(
                mood = if (isSpeaking) NovaMood.SPEAKING else mood,
                motionMode = motionMode,
                isSpeaking = isSpeaking,
                isListening = isListening,
                audioAmplitude = audioAmplitude,
                onMotionModeChanged = onMotionModeChanged,
                onAvatarTap = onCycleMood,
                modifier = Modifier.fillMaxSize()
            )

            // Live status pill above motion bar at bottom-left of stage
            voiceLockStatus?.let { status ->
                Surface(
                    color = NovaObsidian.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, end = 10.dp, bottom = 68.dp)
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (isSpeaking) {
                Surface(
                    color = NovaCrimson.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = 10.dp, end = 10.dp, bottom = 68.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onStopSpeak)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop Voice", tint = NovaTextPrimary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mute", style = MaterialTheme.typography.labelSmall, color = NovaTextPrimary)
                    }
                }
            }
        }

        // Conversation Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.48f)
                .clip(RoundedCornerShape(18.dp))
                .background(NovaObsidian.copy(alpha = 0.65f))
                .border(1.dp, NovaBorderGlow.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chatMessages, key = { it.id }) { msg ->
                ChatBubble(msg)
            }
            if (aiUiState is AiUiState.Loading) {
                item {
                    Surface(
                        color = NovaCardSurface,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("NOVA is orchestrating...", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                        }
                    }
                }
            } else if (aiUiState is AiUiState.Streaming) {
                item {
                    ChatBubble(
                        ChatMessage(
                            sender = MessageSender.NOVA,
                            text = aiUiState.text,
                            agentTag = "Streaming"
                        )
                    )
                }
            }
        }

        // Input & Voice Command Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledIconButton(
                onClick = onMicClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isListening) NovaCrimson else NovaCyanContainer,
                    contentColor = if (isListening) NovaTextPrimary else NovaCyan
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("stage_mic_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                    contentDescription = "Voice Command"
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (settings.language.bcp47 == "bn-BD") "নোভাক নির্দেশ দিন..." else "Command NOVA or an agent...",
                        color = NovaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NovaCyan,
                    unfocusedBorderColor = NovaBorderGlow,
                    focusedContainerColor = NovaCardSurface,
                    unfocusedContainerColor = NovaCardSurface,
                    focusedTextColor = NovaTextPrimary,
                    unfocusedTextColor = NovaTextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_prompt_input")
            )

            FilledIconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        onSendPrompt(inputText)
                        inputText = ""
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = NovaCyan,
                    contentColor = NovaObsidian
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command")
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.sender == MessageSender.USER
    val bg = when {
        message.isError -> NovaCrimson.copy(alpha = 0.2f)
        isUser -> NovaCyanContainer
        else -> NovaCardSurface
    }
    val align = if (isUser) Alignment.CenterEnd else Alignment.CenterStart

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = align) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(
                    1.dp,
                    if (message.isError) NovaCrimson.copy(alpha = 0.6f) else NovaBorderGlow.copy(alpha = 0.5f),
                    RoundedCornerShape(16.dp)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                message.agentTag?.let { tag ->
                    Text(
                        text = tag.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isError) NovaCrimson else NovaCyan
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NovaTextPrimary
                )
            }
        }
    }
}
