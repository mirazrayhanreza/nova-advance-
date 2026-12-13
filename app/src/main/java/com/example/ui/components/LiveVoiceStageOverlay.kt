package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvatarMotionMode
import com.example.data.NovaLanguage
import com.example.data.NovaMood
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCrimson
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun LiveVoiceStageOverlay(
    mood: NovaMood,
    motionMode: AvatarMotionMode,
    isSpeaking: Boolean,
    isListening: Boolean,
    audioAmplitude: Float,
    language: NovaLanguage,
    voiceLockEnabled: Boolean,
    observedPitchHz: Float?,
    liveTranscript: String,
    latestNovaMessage: String,
    onMicClick: () -> Unit,
    onStopSpeak: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCycleMood: () -> Unit,
    onMotionModeChanged: (AvatarMotionMode) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaObsidian)
    ) {
        NovaAvatarStage(
            mood = if (isSpeaking) NovaMood.SPEAKING else mood,
            motionMode = motionMode,
            isSpeaking = isSpeaking,
            isListening = isListening,
            audioAmplitude = audioAmplitude,
            showMotionControls = false,
            onMotionModeChanged = onMotionModeChanged,
            onAvatarTap = onCycleMood,
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = NovaCardSurface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.border(1.dp, NovaBorderGlow, RoundedCornerShape(999.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (voiceLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = null,
                        tint = if (voiceLockEnabled) NovaEmerald else NovaCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append(if (voiceLockEnabled) "OWNER LOCK" else "OPEN VOICE")
                            observedPitchHz?.let { append(" • ${it.toInt()} Hz") }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = NovaTextPrimary
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("live_lang_toggle"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NovaCardSurface.copy(alpha = 0.85f),
                        contentColor = NovaCyan
                    )
                ) {
                    Icon(Icons.Default.Translate, contentDescription = "Switch language")
                }

                FilledTonalIconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_live_stage_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = NovaCardSurface.copy(alpha = 0.85f),
                        contentColor = NovaTextPrimary
                    )
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Exit Live Stage")
                }
            }
        }

        // Bottom Interactive Motion Controls + Waveform + Transcript + Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AvatarMotionControls(
                motionMode = motionMode,
                onMotionModeChanged = onMotionModeChanged
            )

            Spacer(Modifier.height(10.dp))

            Surface(
                color = NovaCardSurface.copy(alpha = 0.86f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaBorderGlow, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = when {
                            isListening -> if (liveTranscript.isBlank()) "Listening (${language.shortLabel})..." else "\"$liveTranscript\""
                            isSpeaking -> latestNovaMessage
                            else -> latestNovaMessage
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = NovaTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(14.dp))

                    RealTimeAudioWaveform(
                        isActive = isListening || isSpeaking,
                        amplitude = if (isSpeaking) 0.72f else audioAmplitude,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (isSpeaking) {
                    FilledTonalIconButton(
                        onClick = onStopSpeak,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("live_stop_tts"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = NovaCrimson.copy(alpha = 0.24f),
                            contentColor = NovaCrimson
                        )
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop NOVA voice")
                    }
                }

                FloatingActionButton(
                    onClick = onMicClick,
                    shape = CircleShape,
                    containerColor = if (isListening) NovaCrimson else NovaCyan,
                    contentColor = NovaObsidian,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("live_mic_fab")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                        contentDescription = "Toggle voice conversation",
                        modifier = Modifier.size(32.dp)
                    )
                }

                Surface(
                    color = NovaCardSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = language.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = NovaCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RealTimeAudioWaveform(
    isActive: Boolean,
    amplitude: Float,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 28
        val spacing = size.width / (barCount * 1.6f)
        val barWidth = spacing * 0.85f
        val startX = (size.width - (barCount * (barWidth + spacing))) * 0.5f
        val centerY = size.height * 0.5f

        for (i in 0 until barCount) {
            val env = sin((i.toFloat() / barCount) * PI).toFloat()
            val dynamicScale = if (isActive) {
                (0.22f + amplitude.coerceIn(0.15f, 1f) * 0.78f) *
                    abs(sin(phase + i * 0.48f))
            } else {
                0.08f + 0.06f * abs(sin(phase * 0.4f + i * 0.35f))
            }
            val barHeight = (size.height * dynamicScale * env).coerceIn(6f, size.height * 0.92f)
            val x = startX + i * (barWidth + spacing)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(NovaCyan, NovaVioletBright)),
                topLeft = Offset(x, centerY - barHeight * 0.5f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
            )
        }
    }
}
