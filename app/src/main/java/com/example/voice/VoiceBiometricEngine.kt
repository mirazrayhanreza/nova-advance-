package com.example.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.data.VoiceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt

data class CalibrationResult(
    val profile: VoiceProfile,
    val message: String
)

class VoiceBiometricEngine {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val MIN_VOICE_HZ = 70f
        private const val MAX_VOICE_HZ = 360f
        private const val RMS_SPEECH_THRESHOLD = 350.0
    }

    @SuppressLint("MissingPermission")
    suspend fun calibrateOwnerVoice(
        durationMs: Long = 2800L,
        onProgress: (Float, Float, Float) -> Unit
    ): CalibrationResult = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Microphone hardware could not be initialized.")
        }

        val detectedPitches = mutableListOf<Float>()
        val buffer = ShortArray(1024)
        val startMs = System.currentTimeMillis()

        try {
            recorder.startRecording()
            while (isActive) {
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed >= durationMs) break

                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = computeRms(buffer, read)
                    val normAmp = (rms / 6500.0).toFloat().coerceIn(0f, 1f)
                    val pitch = if (rms >= RMS_SPEECH_THRESHOLD) {
                        estimateFundamentalHz(buffer, read)
                    } else {
                        0f
                    }
                    if (pitch in MIN_VOICE_HZ..MAX_VOICE_HZ) {
                        detectedPitches.add(pitch)
                    }
                    val progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    onProgress(progress, normAmp, pitch)
                }
                delay(20L)
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }

        if (detectedPitches.size < 4) {
            throw IllegalStateException("Not enough voice audio detected. Speak clearly closer to the mic.")
        }

        val sorted = detectedPitches.sorted()
        val median = sorted[sorted.size / 2]
        val p15 = sorted[(sorted.size * 0.15f).toInt().coerceIn(0, sorted.lastIndex)]
        val p85 = sorted[(sorted.size * 0.85f).toInt().coerceIn(0, sorted.lastIndex)]

        val minBound = (minOf(p15, median - 26f) - 12f).coerceAtLeast(65f)
        val maxBound = (maxOf(p85, median + 28f) + 14f).coerceAtMost(380f)

        val profile = VoiceProfile(
            isCalibrated = true,
            minPitchHz = minBound,
            maxPitchHz = maxBound,
            medianPitchHz = median,
            sampleCount = detectedPitches.size
        )

        CalibrationResult(
            profile = profile,
            message = "Owner voiceprint locked at ${median.toInt()} Hz (${minBound.toInt()}–${maxBound.toInt()} Hz)."
        )
    }

    @SuppressLint("MissingPermission")
    suspend fun monitorLiveAudioSample(
        durationMs: Long = 2200L,
        onAmplitudeAndPitch: (Float, Float) -> Unit
    ): Float? = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext null
        }

        val pitches = mutableListOf<Float>()
        val buffer = ShortArray(1024)
        val startMs = System.currentTimeMillis()

        try {
            recorder.startRecording()
            while (isActive && (System.currentTimeMillis() - startMs) < durationMs) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = computeRms(buffer, read)
                    val normAmp = (rms / 6500.0).toFloat().coerceIn(0f, 1f)
                    val pitch = if (rms >= RMS_SPEECH_THRESHOLD) {
                        estimateFundamentalHz(buffer, read)
                    } else {
                        0f
                    }
                    if (pitch in MIN_VOICE_HZ..MAX_VOICE_HZ) {
                        pitches.add(pitch)
                    }
                    onAmplitudeAndPitch(normAmp, pitch)
                }
                delay(20L)
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }

        if (pitches.isEmpty()) null else pitches.sorted()[pitches.size / 2]
    }

    fun isPitchAuthorized(observedHz: Float?, profile: VoiceProfile): Boolean {
        if (!profile.isCalibrated || observedHz == null) return true
        return observedHz in profile.minPitchHz..profile.maxPitchHz
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return sqrt(sumSq / count.coerceAtLeast(1))
    }

    private fun estimateFundamentalHz(samples: ShortArray, count: Int): Float {
        val minLag = (SAMPLE_RATE / MAX_VOICE_HZ).toInt().coerceAtLeast(20)
        val maxLag = (SAMPLE_RATE / MIN_VOICE_HZ).toInt().coerceAtMost(count / 2)
        if (maxLag <= minLag) return 0f

        var bestLag = -1
        var bestCorr = 0.0

        var zeroLagEnergy = 0.0
        for (i in 0 until count - maxLag) {
            val s = samples[i].toDouble()
            zeroLagEnergy += s * s
        }
        if (zeroLagEnergy < 1.0) return 0f

        for (lag in minLag..maxLag) {
            var corr = 0.0
            for (i in 0 until count - maxLag) {
                corr += samples[i].toDouble() * samples[i + lag].toDouble()
            }
            val normalized = corr / zeroLagEnergy
            if (normalized > bestCorr) {
                bestCorr = normalized
                bestLag = lag
            }
        }

        return if (bestLag > 0 && bestCorr > 0.35 && abs(bestCorr) <= 1.2) {
            SAMPLE_RATE.toFloat() / bestLag.toFloat()
        } else {
            0f
        }
    }
}
