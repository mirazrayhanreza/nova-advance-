package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Real-human skeletal mesh kinematics over the cropped 320x800 NOVA saree cutout
 * (origin (644, 65) inside the 1600x900 stage background).
 *
 * Drives independent head tilt/nod, chest breathing, shoulder-vs-hip contrapposto,
 * alternating left/right leg footsteps, knee-bend bounce, flowing saree cloth lag,
 * and eye-blink / mouth-sync tracking without ever moving the stage background.
 */
object NovaHumanRig {
    const val STAGE_W = 1600f
    const val STAGE_H = 900f
    const val CROP_X = 644f
    const val CROP_Y = 65f
    const val CROP_W = 320f
    const val CROP_H = 800f

    const val MESH_COLS = 18
    const val MESH_ROWS = 36

    // Normalized anatomical landmarks on the 320x800 girl crop
    private const val U_CENTER = 0.50f
    private const val U_LEFT_EYE = 0.447f
    private const val U_RIGHT_EYE = 0.528f
    private const val V_EYE = 0.1025f
    private const val V_MOUTH = 0.136f
    private const val V_NECK = 0.168f
    private const val V_SHOULDER = 0.222f
    private const val V_WAIST = 0.405f
    private const val V_HIP = 0.530f
    private const val V_KNEE = 0.730f
    private const val V_FOOT = 0.960f

    data class RigPoseState(
        val breathPhase: Float,
        val shiftPhase: Float,
        val walkPhase: Float,
        val dancePhase: Float,
        val speechPhase: Float,
        val blinkAmount: Float,
        val walkWeight: Float,
        val danceWeight: Float,
        val isSpeaking: Boolean,
        val isListening: Boolean
    )

    data class DeformedPoint(val x: Float, val y: Float)

    fun createMeshPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun createVertexBuffer(): FloatArray = FloatArray((MESH_COLS + 1) * (MESH_ROWS + 1) * 2)

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun computeStageProjection(canvasSize: Size): FloatArray {
        val scale = max(canvasSize.width / STAGE_W, canvasSize.height / STAGE_H)
        val drawnW = STAGE_W * scale
        val drawnH = STAGE_H * scale
        val offX = (canvasSize.width - drawnW) * 0.5f
        val offY = (canvasSize.height - drawnH) * 0.5f
        return floatArrayOf(scale, drawnW, drawnH, offX, offY)
    }

    fun deformPoint(
        u: Float,
        v: Float,
        proj: FloatArray,
        pose: RigPoseState
    ): DeformedPoint {
        val unit = proj[0]
        val drawnW = proj[1]
        val drawnH = proj[2]
        val offX = proj[3]
        val offY = proj[4]

        val restX = offX + ((CROP_X + u * CROP_W) / STAGE_W) * drawnW
        val restY = offY + ((CROP_Y + v * CROP_H) / STAGE_H) * drawnH

        val walkW = pose.walkWeight
        val danceW = pose.danceWeight
        val idleW = (1f - walkW - danceW).coerceIn(0f, 1f)

        val du = u - U_CENTER
        val breath = sin(pose.breathPhase)

        // 1) Whole-body horizontal walk across the stage floor (feet lead/follow smoothly)
        val walkStageX = sin(pose.walkPhase) * 82f * unit
        val danceStageX = sin(pose.dancePhase) * 26f * unit
        val idleSwayX = sin(pose.shiftPhase) * 3.5f * unit

        // 2) Natural human breathing (ribcage expands & shoulders rise gently)
        val chestMask = smoothstep(0.18f, 0.25f, v) * (1f - smoothstep(0.35f, 0.46f, v))
        val breathDx = du * chestMask * breath * 9f * unit
        val breathDy = -chestMask * breath * 2.4f * unit

        // 3) Head & neck articulation (nodding, curiosity tilt, attentive look, speaking jaw)
        val headWeight = 1f - smoothstep(0.145f, 0.205f, v)
        val neckX = offX + ((CROP_X + U_CENTER * CROP_W) / STAGE_W) * drawnW
        val neckY = offY + ((CROP_Y + V_NECK * CROP_H) / STAGE_H) * drawnH
        val relHeadX = restX - neckX
        val relHeadY = restY - neckY

        val idleHeadAngle = sin(pose.shiftPhase * 0.85f) * 0.045f + (if (pose.isListening) 0.04f else 0f)
        val walkHeadAngle = -cos(pose.walkPhase) * 0.045f
        val danceHeadAngle = sin(pose.dancePhase * 2f) * 0.115f
        val headAngle = (idleW * idleHeadAngle) + (walkW * walkHeadAngle) + (danceW * danceHeadAngle)

        val cosH = cos(headAngle)
        val sinH = sin(headAngle)
        val headRotDx = (relHeadX * cosH - relHeadY * sinH) - relHeadX
        val headRotDy = (relHeadX * sinH + relHeadY * cosH) - relHeadY

        val speakHeadNod = if (pose.isSpeaking) sin(pose.speechPhase * 0.5f) * 2.2f * unit else 0f
        val idleHeadLookX = sin(pose.shiftPhase * 0.5f) * 2.4f * unit
        val danceHeadGrooveY = abs(sin(pose.dancePhase * 2f)) * 4.5f * unit

        // Subtle lip-sync mouth opening when NOVA speaks
        val mouthMask = (1f - smoothstep(0.015f, 0.036f, abs(u - U_CENTER))) *
            smoothstep(0.128f, 0.136f, v) * (1f - smoothstep(0.142f, 0.156f, v))
        val mouthDy = if (pose.isSpeaking) {
            mouthMask * (0.4f + 0.6f * abs(sin(pose.speechPhase))) * 3.8f * unit
        } else 0f

        // 4) Shoulder & arm articulation (contrapposto counter-twist vs hips + arm bounce)
        val upperTorsoMask = smoothstep(0.17f, 0.23f, v) * (1f - smoothstep(0.41f, 0.53f, v))
        val armSide = ((abs(du) - 0.16f) / 0.22f).coerceIn(0f, 1f)
        val sideSign = if (du >= 0f) 1f else -1f

        val walkShoulderCounterX = -sin(pose.walkPhase * 2f) * 5.5f * unit
        val walkArmSwingY = sideSign * cos(pose.walkPhase) * 6.5f * armSide * unit
        val walkArmSwingX = -cos(pose.walkPhase) * 4.5f * armSide * unit

        val danceShoulderSwayX = -sin(pose.dancePhase) * 14f * unit
        val danceShoulderPopY = sideSign * sin(pose.dancePhase * 2f) * 9.5f * unit
        val danceArmBounceY = -abs(sin(pose.dancePhase * 2f)) * 7f * armSide * unit

        // 5) Waist & hip sway (pelvis shifts naturally over planted foot / dance figure-8)
        val hipMask = smoothstep(0.35f, 0.50f, v) * (1f - smoothstep(0.68f, 0.88f, v))
        val walkHipSwayX = sin(pose.walkPhase * 2f) * 11f * unit
        val walkHipTiltY = sideSign * sin(pose.walkPhase * 2f) * 3.2f * unit

        val danceHipSwayX = (sin(pose.dancePhase) * 24f + sin(pose.dancePhase * 2f) * 7f) * unit
        val danceHipDropY = abs(sin(pose.dancePhase * 2f)) * 7f * unit

        // 6) Knee bend & alternating left/right leg footsteps (keeps feet grounded instead of floating!)
        val legMask = smoothstep(0.50f, 0.68f, v)
        val footMask = smoothstep(0.78f, 0.94f, v)
        val leftWeight = smoothstep(0.06f, -0.06f, du)
        val rightWeight = smoothstep(-0.06f, 0.06f, du)

        // Walking alternating stride: left foot lifts/strides while right plants, then swaps
        val strideWave = sin(pose.walkPhase * 2f)
        val leftLift = max(0f, strideWave)
        val rightLift = max(0f, -strideWave)
        val walkLegLiftY = -(leftWeight * leftLift + rightWeight * rightLift) * 15f * footMask * unit
        val walkLegStrideX = (leftWeight * cos(pose.walkPhase * 2f) - rightWeight * cos(pose.walkPhase * 2f)) * 10f * legMask * unit
        val walkBodyBounceY = -abs(sin(pose.walkPhase * 2f)) * 7f * (1f - footMask * 0.55f) * unit

        // Dancing knee-bend compression & alternating heel-toe foot taps (feet stay near dais!)
        val danceKneeFlexY = abs(sin(pose.dancePhase * 2f)) * 16f * (1f - smoothstep(0.72f, 0.94f, v)) * unit
        val danceStepTapWave = sin(pose.dancePhase * 2f)
        val danceFootTapY = -(leftWeight * max(0f, danceStepTapWave) + rightWeight * max(0f, -danceStepTapWave)) * 9f * footMask * unit
        val danceFootSwayX = sin(pose.dancePhase) * 6f * footMask * unit

        // 7) Flowing saree silk cloth lag at lower skirt & pallu
        val skirtLagMask = smoothstep(0.56f, 0.93f, v)
        val walkSkirtWaveX = sin(pose.walkPhase * 2f - (v - 0.55f) * 3.0f) * 9f * skirtLagMask * unit
        val danceSkirtWaveX = sin(pose.dancePhase * 2f - (v - 0.55f) * 3.4f) * 16f * skirtLagMask * unit

        val totalDx =
            (idleW * (idleSwayX + idleHeadLookX * headWeight)) +
                (walkW * (walkStageX * (1f - 0.08f * skirtLagMask) +
                    upperTorsoMask * (walkShoulderCounterX + walkArmSwingX) +
                    hipMask * walkHipSwayX +
                    walkLegStrideX +
                    walkSkirtWaveX)) +
                (danceW * (danceStageX * (1f - 0.35f * footMask) +
                    upperTorsoMask * danceShoulderSwayX +
                    hipMask * danceHipSwayX +
                    danceFootSwayX +
                    danceSkirtWaveX)) +
                breathDx +
                headWeight * headRotDx

        val totalDy =
            (idleW * (-breath * 1.4f * (1f - footMask) * unit)) +
                (walkW * (walkBodyBounceY +
                    upperTorsoMask * walkArmSwingY +
                    hipMask * walkHipTiltY +
                    walkLegLiftY)) +
                (danceW * (danceKneeFlexY +
                    headWeight * danceHeadGrooveY +
                    upperTorsoMask * (danceShoulderPopY + danceArmBounceY) +
                    hipMask * danceHipDropY +
                    danceFootTapY)) +
                breathDy +
                headWeight * (headRotDy + speakHeadNod) +
                mouthDy

        return DeformedPoint(restX + totalDx, restY + totalDy)
    }

    fun DrawScope.drawArticulatedGirl(
        bitmap: Bitmap,
        verts: FloatArray,
        paint: Paint,
        pose: RigPoseState
    ) {
        val proj = computeStageProjection(size)
        val unit = proj[0]

        // Populate mesh vertices row by row
        var idx = 0
        for (row in 0..MESH_ROWS) {
            val v = row.toFloat() / MESH_ROWS
            for (col in 0..MESH_COLS) {
                val u = col.toFloat() / MESH_COLS
                val p = deformPoint(u, v, proj, pose)
                verts[idx++] = p.x
                verts[idx++] = p.y
            }
        }

        // Dynamic foot contact shadow anchored directly beneath deformed feet
        val leftFoot = deformPoint(0.45f, V_FOOT, proj, pose)
        val rightFoot = deformPoint(0.55f, V_FOOT, proj, pose)
        val footCx = (leftFoot.x + rightFoot.x) * 0.5f
        val footCy = max(leftFoot.y, rightFoot.y) + 3f * unit
        val shadowRx = 48f * unit
        val shadowRy = 13f * unit
        drawOval(
            brush = androidx.compose.ui.graphics.Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.46f), Color.Transparent),
                center = Offset(footCx, footCy),
                radius = shadowRx
            ),
            topLeft = Offset(footCx - shadowRx, footCy - shadowRy),
            size = Size(shadowRx * 2f, shadowRy * 2f)
        )

        // Draw seamless articulated mesh
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawBitmapMesh(
                bitmap,
                MESH_COLS,
                MESH_ROWS,
                verts,
                0,
                null,
                0,
                paint
            )
        }

        // Natural human eyelid blink synced to deformed face landmarks
        if (pose.blinkAmount > 0.05f) {
            val eyeL = deformPoint(U_LEFT_EYE, V_EYE, proj, pose)
            val eyeR = deformPoint(U_RIGHT_EYE, V_EYE, proj, pose)
            val eyeW = 10.5f * unit
            val eyeH = 5.2f * unit * pose.blinkAmount
            val skinTone = Color(0xFFBE8B6E).copy(alpha = 0.92f * pose.blinkAmount)
            val lashTone = Color(0xFF231917).copy(alpha = 0.85f * pose.blinkAmount)

            for (eyePos in listOf(eyeL, eyeR)) {
                drawOval(
                    color = skinTone,
                    topLeft = Offset(eyePos.x - eyeW * 0.5f, eyePos.y - eyeH * 0.5f),
                    size = Size(eyeW, eyeH)
                )
                drawLine(
                    color = lashTone,
                    start = Offset(eyePos.x - eyeW * 0.48f, eyePos.y + eyeH * 0.25f),
                    end = Offset(eyePos.x + eyeW * 0.48f, eyePos.y + eyeH * 0.25f),
                    strokeWidth = (1.6f * unit).coerceAtLeast(1.2f)
                )
            }
        }
    }
}
