package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.NovaLanguage
import com.example.data.TtsVoiceOption
import java.util.Locale
import java.util.UUID

class NovaSpeechManager(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onPartialSpeechResult: (String) -> Unit,
    private val onFinalSpeechResult: (String) -> Unit,
    private val onSpeechAmplitude: (Float) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onTtsReady: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private var ttsReady = false
    private var currentLanguage = NovaLanguage.EN_US
    private var currentPreferredVoice = ""
    private var currentPitch = 1.15f
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                configureVoice(currentLanguage, currentPreferredVoice, currentPitch)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingChanged(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingChanged(false)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        onSpeakingChanged(false)
                    }
                })
                onTtsReady()
            }
        }
    }

    fun updateTtsConfig(language: NovaLanguage, preferredVoiceName: String, pitch: Float) {
        currentLanguage = language
        currentPreferredVoice = preferredVoiceName
        currentPitch = pitch.coerceIn(0.85f, 1.45f)
        if (ttsReady) {
            configureVoice(currentLanguage, currentPreferredVoice, currentPitch)
        }
    }

    fun getAvailableVoices(language: NovaLanguage): List<TtsVoiceOption> {
        val engine = tts ?: return emptyList()
        if (!ttsReady) return emptyList()
        val langCode = if (language == NovaLanguage.BN_BD) "bn" else "en"
        return runCatching {
            engine.voices.orEmpty()
                .filter { it.locale.language.equals(langCode, ignoreCase = true) }
                .sortedWith(
                    compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                        .thenByDescending { isLikelyFemaleVoice(it.name) }
                        .thenBy { isLikelyMaleVoice(it.name) }
                        .thenBy { it.name }
                )
                .distinctBy { it.name }
                .take(12)
                .map { v ->
                    val tag = when {
                        isLikelyFemaleVoice(v.name) -> "Female"
                        isLikelyMaleVoice(v.name) -> "Male"
                        else -> "Voice"
                    }
                    val shortId = v.name
                        .removeSuffix("-local")
                        .removeSuffix("-network")
                        .substringAfterLast("-x-", v.name)
                    TtsVoiceOption(
                        name = v.name,
                        label = "${v.locale.toLanguageTag()} • $shortId ($tag)",
                        isLocal = !v.isNetworkConnectionRequired
                    )
                }
        }.getOrDefault(emptyList())
    }

    private fun isLikelyMaleVoice(voiceName: String): Boolean {
        val n = voiceName.lowercase()
        return ("male" in n && "female" !in n) ||
            "-x-ban" in n || "bnm" in n || "bnd" in n ||
            "-x-iom" in n || "-x-iol" in n || "-x-iod" in n || "-x-tpd" in n ||
            "wavenet-b" in n || "wavenet-d" in n
    }

    private fun isLikelyFemaleVoice(voiceName: String): Boolean {
        val n = voiceName.lowercase()
        if (isLikelyMaleVoice(n)) return false
        return "female" in n || "woman" in n ||
            "-x-sfg" in n || "-x-tpf" in n || "-x-tpc" in n ||
            "-x-iob" in n || "-x-iog" in n ||
            "-x-bnf" in n || "-x-bin" in n ||
            "wavenet-a" in n || "wavenet-c" in n || "wavenet-e" in n || "wavenet-f" in n
    }

    private fun configureVoice(language: NovaLanguage, preferredVoiceName: String, pitch: Float) {
        val engine = tts ?: return
        val locale = if (language == NovaLanguage.BN_BD) {
            Locale.forLanguageTag("bn-BD")
        } else {
            Locale.US
        }
        engine.language = locale
        engine.setSpeechRate(0.98f)

        val allVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val langVoices = allVoices.filter { v ->
            v.locale.language.equals(locale.language, ignoreCase = true)
        }

        // 1. Honor explicit user-selected voice if present
        val explicit = if (preferredVoiceName.isNotBlank()) {
            allVoices.firstOrNull { it.name == preferredVoiceName }
        } else null

        // 2. Otherwise auto-pick the best installed female voice (checking bn-BD & bn-IN for Bengali)
        val autoFemale = langVoices
            .sortedBy { it.isNetworkConnectionRequired }
            .let { sorted ->
                sorted.firstOrNull { isLikelyFemaleVoice(it.name) }
                    ?: sorted.firstOrNull { !isLikelyMaleVoice(it.name) }
                    ?: sorted.firstOrNull()
            }

        val chosen = explicit ?: autoFemale
        if (chosen != null) {
            runCatching {
                engine.language = chosen.locale
                engine.voice = chosen
            }
        }

        // Gentle pitch lift if device only had a male/unlabeled fallback voice
        val effectivePitch = if (explicit == null && chosen != null && isLikelyMaleVoice(chosen.name)) {
            (pitch + 0.14f).coerceIn(0.85f, 1.45f)
        } else {
            pitch.coerceIn(0.85f, 1.45f)
        }
        engine.setPitch(effectivePitch)
    }

    fun previewVoice(language: NovaLanguage, preferredVoiceName: String, pitch: Float) {
        if (!ttsReady) return
        configureVoice(language, preferredVoiceName, pitch)
        val sample = if (language == NovaLanguage.BN_BD) {
            "নমস্কার স্যার, আমি নোভা বলছি। আপনার নির্দেশের অপেক্ষায় আছি।"
        } else {
            "Hello Sir, I am NOVA. Everything is ready at your command."
        }
        tts?.speak(sample, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val cleaned = text
            .replace(Regex("\\*\\*|__|`|#"), "")
            .take(900)
        configureVoice(currentLanguage, currentPreferredVoice, currentPitch)
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        tts?.stop()
        onSpeakingChanged(false)
    }

    fun startListening(language: NovaLanguage) {
        currentLanguage = language
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onSpeechError("On-device Speech Recognition service is unavailable on this device.")
            return
        }

        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                onSpeechAmplitude(norm)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                    else -> "Voice recognizer error ($error)"
                }
                onSpeechError(msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val top = matches?.firstOrNull().orEmpty()
                if (top.isNotBlank()) {
                    onFinalSpeechResult(top)
                } else {
                    onSpeechError("Could not transcribe speech.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    onPartialSpeechResult(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun release() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
