package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NovaMood
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanSoft
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaVioletBright
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NovaAvatarStage(
    mood: NovaMood,
    isSpeaking: Boolean,
    isListening: Boolean,
    audioAmplitude: Float,
    modifier: Modifier = Modifier,
    onAvatarTap: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "nova_real_stage_anim")

    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath"
    )

    val shiftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(6400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weight_shift"
    )

    val speechPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "speech_cadence"
    )

    val pulseGlow by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    var useRoyalSareeStage by rememberSaveable { mutableStateOf(true) }

    val targetDrawable = if (useRoyalSareeStage) {
        R.drawable.img_nova_saree_stage
    } else {
        when (mood) {
            NovaMood.FOCUSED -> R.drawable.img_nova_real_focused_1797156771680
            NovaMood.LAUGHING -> R.drawable.img_nova_real_laughing_1797156772283
            NovaMood.HAPPY, NovaMood.IDLE, NovaMood.SPEAKING -> R.drawable.img_nova_real_poised_1797156771442
        }
    }

    val cdAvatar = stringResource(R.string.cd_nova_avatar)

    val breathScaleY = 1f + 0.012f * sin(breathPhase)
    val breathScaleX = 1f + 0.004f * sin(breathPhase)
    val weightShiftX = sin(shiftPhase) * 7f
    val weightTiltZ = sin(shiftPhase) * 0.55f
    val speechBounceY = if (isSpeaking) -abs(sin(speechPhase)) * 3.5f else -sin(breathPhase) * 2.5f

    Box(
        modifier = modifier
            .background(NovaObsidian)
            .semantics { contentDescription = cdAvatar }
            .clickable(onClick = onAvatarTap)
    ) {
        // Photorealistic full-body NOVA portrait with smooth expression Crossfade + breathing/sway physics
        Crossfade(
            targetState = targetDrawable,
            animationSpec = tween(durationMillis = 420),
            label = "nova_expression_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { drawableRes ->
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = cdAvatar,
                contentScale = ContentScale.Crop,
                alignment = if (useRoyalSareeStage) Alignment.Center else Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0.92f)
                        scaleX = breathScaleX * 1.03f
                        scaleY = breathScaleY * 1.03f
                        translationX = weightShiftX
                        translationY = speechBounceY
                        rotationZ = weightTiltZ
                    }
            )
        }

        // Holographic Stage Overlays, Dais Glow & Voice-Reactive Lip-Sync HUD
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f

            // Edge vignette blending portrait seamlessly into dark UI
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NovaObsidian.copy(alpha = 0.35f),
                        Color.Transparent,
                        Color.Transparent,
                        NovaObsidian.copy(alpha = 0.65f)
                    )
                )
            )

            // Reactive holographic floor dais pulse
            val daisY = h * 0.91f
            val daisAlpha = if (isSpeaking || isListening) 0.72f else 0.32f * pulseGlow
            drawOval(
                color = (if (isListening) NovaEmerald else NovaCyan).copy(alpha = daisAlpha),
                topLeft = Offset(cx - w * 0.34f, daisY - h * 0.032f),
                size = Size(w * 0.68f, h * 0.064f),
                style = Stroke(width = 3f)
            )
            drawOval(
                color = NovaVioletBright.copy(alpha = daisAlpha * 0.75f),
                topLeft = Offset(cx - w * 0.24f, daisY - h * 0.020f),
                size = Size(w * 0.48f, h * 0.040f),
                style = Stroke(width = 2f)
            )

            // Floating ambient holographic particles
            for (i in 0..7) {
                val angle = shiftPhase * 0.6f + i * 0.78f
                val px = cx + cos(angle) * (w * 0.36f)
                val py = h * (0.22f + (i % 4) * 0.16f) + sin(breathPhase + i) * 10f
                drawCircle(
                    color = (if (i % 2 == 0) NovaCyanSoft else NovaVioletBright).copy(alpha = 0.35f * pulseGlow),
                    radius = if (i % 3 == 0) 3.5f else 2.2f,
                    center = Offset(px, py)
                )
            }

            // Voice-synced holographic equalizer HUD beside NOVA when speaking or listening
            if (isSpeaking || isListening) {
                val hudX = w * 0.73f
                val hudY = h * 0.22f
                val hudW = w * 0.21f
                val hudH = h * 0.085f
                drawRoundRect(
                    color = NovaObsidian.copy(alpha = 0.68f),
                    topLeft = Offset(hudX, hudY),
                    size = Size(hudW, hudH),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                drawRoundRect(
                    color = (if (isListening) NovaEmerald else NovaCyan).copy(alpha = 0.78f),
                    topLeft = Offset(hudX, hudY),
                    size = Size(hudW, hudH),
                    cornerRadius = CornerRadius(14f, 14f),
                    style = Stroke(width = 2f)
                )
                val barCount = 7
                val barSpacing = hudW / (barCount + 2)
                for (b in 0 until barCount) {
                    val amp = if (isSpeaking) {
                        0.30f + 0.70f * abs(sin(speechPhase + b * 0.75f))
                    } else {
                        (0.20f + audioAmplitude * 0.80f) * abs(sin(speechPhase + b * 0.6f))
                    }
                    val bh = (hudH * 0.68f * amp).coerceAtLeast(4f)
                    val bx = hudX + barSpacing * (b + 1.2f)
                    drawLine(
                        color = if (isListening) NovaEmerald else NovaCyanSoft,
                        start = Offset(bx, hudY + hudH * 0.82f),
                        end = Offset(bx, hudY + hudH * 0.82f - bh),
                        strokeWidth = 4.2f
                    )
                }
            }
        }

        // Top-left stage look switcher (Royal Saree Stage / Cyber Suit)
        Surface(
            color = NovaObsidian.copy(alpha = 0.72f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { useRoyalSareeStage = !useRoyalSareeStage }
        ) {
            Text(
                text = if (useRoyalSareeStage) "Saree Stage" else "Cyber Suit",
                style = MaterialTheme.typography.labelSmall,
                color = NovaCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // Top-right expression & live voice pill
        Surface(
            color = NovaObsidian.copy(alpha = 0.72f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isListening -> NovaEmerald
                                isSpeaking -> NovaCyan
                                else -> NovaVioletBright
                            }
                        )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        isSpeaking -> "Speaking"
                        isListening -> "Listening"
                        else -> mood.label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaTextPrimary
                )
            }
        }
    }
}
