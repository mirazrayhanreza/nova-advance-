package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AvatarMotionMode
import com.example.data.NovaMood
import com.example.ui.components.NovaHumanRig.drawArticulatedGirl
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaCyanSoft
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright
import com.example.ui.theme.NovaVioletContainer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NovaAvatarStage(
    mood: NovaMood,
    motionMode: AvatarMotionMode = AvatarMotionMode.POISED,
    isSpeaking: Boolean,
    isListening: Boolean,
    audioAmplitude: Float,
    modifier: Modifier = Modifier,
    showMotionControls: Boolean = true,
    onMotionModeChanged: (AvatarMotionMode) -> Unit = {},
    onAvatarTap: () -> Unit = {}
) {
    val context = LocalContext.current
    val infinite = rememberInfiniteTransition(label = "nova_real_stage_anim")

    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath"
    )

    val shiftPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weight_shift"
    )

    val walkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "walk_cycle"
    )

    val dancePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dance_cycle"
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

    val blinkClock by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "human_blink"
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

    val walkWeight by animateFloatAsState(
        targetValue = if (motionMode == AvatarMotionMode.WALKING) 1f else 0f,
        animationSpec = tween(durationMillis = 380),
        label = "walk_weight"
    )
    val danceWeight by animateFloatAsState(
        targetValue = if (motionMode == AvatarMotionMode.DANCING) 1f else 0f,
        animationSpec = tween(durationMillis = 380),
        label = "dance_weight"
    )

    // Smooth ~220ms eyelid close-open pulse inside each 3.9s blink cycle
    val blinkAmount = when {
        blinkClock in 0.90f..0.93f -> ((blinkClock - 0.90f) / 0.03f).coerceIn(0f, 1f)
        blinkClock in 0.93f..0.96f -> (1f - (blinkClock - 0.93f) / 0.03f).coerceIn(0f, 1f)
        else -> 0f
    }

    var useRoyalSareeStage by rememberSaveable { mutableStateOf(true) }

    val girlBitmap = remember(context) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_nova_saree_girl)
    }
    val meshVerts = remember { NovaHumanRig.createVertexBuffer() }
    val meshPaint = remember { NovaHumanRig.createMeshPaint() }

    val cyberSuitDrawable = when {
        motionMode == AvatarMotionMode.DANCING && !isSpeaking ->
            R.drawable.img_nova_real_laughing_1797156772283
        mood == NovaMood.FOCUSED -> R.drawable.img_nova_real_focused_1797156771680
        mood == NovaMood.LAUGHING -> R.drawable.img_nova_real_laughing_1797156772283
        else -> R.drawable.img_nova_real_poised_1797156771442
    }

    val cdAvatar = stringResource(R.string.cd_nova_avatar)

    Box(
        modifier = modifier
            .background(NovaObsidian)
            .clipToBounds()
            .semantics { contentDescription = cdAvatar }
            .clickable(onClick = onAvatarTap)
    ) {
        if (useRoyalSareeStage) {
            // Layer 1: Stationary Stage Background (monitors, walls, and floor dais NEVER move)
            Image(
                painter = painterResource(id = R.drawable.img_nova_saree_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            )

            // Layer 2: Articulated skeletal mesh on ONLY the girl (head tilt, breathing, blinking,
            // shoulder-vs-hip contrapposto, alternating walk footsteps, knee-bend dance & cloth lag)
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (girlBitmap != null) {
                    drawArticulatedGirl(
                        bitmap = girlBitmap,
                        verts = meshVerts,
                        paint = meshPaint,
                        pose = NovaHumanRig.RigPoseState(
                            breathPhase = breathPhase,
                            shiftPhase = shiftPhase,
                            walkPhase = walkPhase,
                            dancePhase = dancePhase,
                            speechPhase = speechPhase,
                            blinkAmount = blinkAmount,
                            walkWeight = walkWeight,
                            danceWeight = danceWeight,
                            isSpeaking = isSpeaking,
                            isListening = isListening
                        )
                    )
                }
            }
        } else {
            // Cyber Suit look with expression Crossfade
            val cyberScale = 1.06f + danceWeight * 0.03f * abs(sin(dancePhase * 2f))
            val cyberX = walkWeight * sin(walkPhase) * 28f + danceWeight * sin(dancePhase) * 20f
            val cyberY = -walkWeight * abs(sin(walkPhase * 2f)) * 9f - danceWeight * abs(sin(dancePhase * 2f)) * 13f
            val cyberRotZ = walkWeight * cos(walkPhase * 2f) * 1.8f + danceWeight * sin(dancePhase * 2f) * 3.8f
            Crossfade(
                targetState = cyberSuitDrawable,
                animationSpec = tween(durationMillis = 420),
                label = "nova_expression_crossfade",
                modifier = Modifier.fillMaxSize()
            ) { drawableRes ->
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = cdAvatar,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            transformOrigin = TransformOrigin(0.5f, 0.92f)
                            scaleX = cyberScale
                            scaleY = cyberScale + 0.01f * sin(breathPhase)
                            translationX = cyberX
                            translationY = cyberY
                            rotationZ = cyberRotZ
                        }
                )
            }
        }

        // Subtle Edge Vignette + Voice Equalizer HUD (stationary)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NovaObsidian.copy(alpha = 0.28f),
                        Color.Transparent,
                        Color.Transparent,
                        NovaObsidian.copy(alpha = 0.58f)
                    )
                )
            )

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

            // Subtle ambient floating particles around stage
            val cx = w * 0.5f
            for (i in 0..5) {
                val angle = shiftPhase * 0.5f + i * 1.04f
                val px = cx + cos(angle) * (w * 0.36f)
                val py = h * (0.24f + (i % 3) * 0.18f) + sin(breathPhase + i) * 8f
                drawCircle(
                    color = (if (i % 2 == 0) NovaCyanSoft else NovaVioletBright).copy(alpha = 0.26f * pulseGlow),
                    radius = 2.4f,
                    center = Offset(px, py)
                )
            }
        }

        // Top-left stage look switcher (Saree Stage / Cyber Suit)
        Surface(
            color = NovaObsidian.copy(alpha = 0.74f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable { useRoyalSareeStage = !useRoyalSareeStage }
                .testTag("stage_look_toggle")
        ) {
            Text(
                text = if (useRoyalSareeStage) "Saree Stage" else "Cyber Suit",
                style = MaterialTheme.typography.labelSmall,
                color = NovaCyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Top-right expression, motion & live voice pill
        Surface(
            color = NovaObsidian.copy(alpha = 0.74f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                motionMode == AvatarMotionMode.DANCING -> NovaVioletBright
                                motionMode == AvatarMotionMode.WALKING -> NovaEmerald
                                else -> NovaVioletBright
                            }
                        )
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        isSpeaking -> "Speaking"
                        isListening -> "Listening"
                        motionMode == AvatarMotionMode.DANCING -> "Dancing"
                        motionMode == AvatarMotionMode.WALKING -> "Walking"
                        else -> mood.label
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaTextPrimary
                )
            }
        }

        if (showMotionControls) {
            AvatarMotionControls(
                motionMode = motionMode,
                onMotionModeChanged = onMotionModeChanged,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp, start = 10.dp, end = 10.dp)
            )
        }
    }
}

@Composable
fun AvatarMotionControls(
    motionMode: AvatarMotionMode,
    onMotionModeChanged: (AvatarMotionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NovaObsidian.copy(alpha = 0.80f),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, NovaBorderGlow, RoundedCornerShape(999.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarMotionMode.entries.forEach { mode ->
                val selected = mode == motionMode
                val icon = when (mode) {
                    AvatarMotionMode.POISED -> Icons.Default.AccessibilityNew
                    AvatarMotionMode.WALKING -> Icons.AutoMirrored.Filled.DirectionsWalk
                    AvatarMotionMode.DANCING -> Icons.Default.MusicNote
                }
                val bgColor = when {
                    !selected -> Color.Transparent
                    mode == AvatarMotionMode.DANCING -> NovaVioletContainer
                    else -> NovaCyanContainer
                }
                val contentColor = when {
                    !selected -> NovaTextSecondary
                    mode == AvatarMotionMode.DANCING -> NovaVioletBright
                    else -> NovaCyan
                }

                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onMotionModeChanged(mode) }
                        .testTag("motion_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.label,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}
