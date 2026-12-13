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
import java.util.Locale
import java.util.UUID

class NovaSpeechManager(
    context: Context,
    private val onSpeakingChanged: (Boolean) -> Unit,
    private val onPartialSpeechResult: (String) -> Unit,
    private val onFinalSpeechResult: (String) -> Unit,
    private val onSpeechAmplitude: (Float) -> Unit,
    private val onSpeechError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var ttsReady = false
    private var currentLanguage = NovaLanguage.EN_US
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                configureVoiceForLanguage(currentLanguage)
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
            }
        }
    }

    fun setLanguage(language: NovaLanguage) {
        currentLanguage = language
        if (ttsReady) {
            configureVoiceForLanguage(language)
        }
    }

    private fun configureVoiceForLanguage(language: NovaLanguage) {
        val engine = tts ?: return
        val locale = if (language == NovaLanguage.BN_BD) {
            Locale.forLanguageTag("bn-BD")
        } else {
            Locale.US
        }
        engine.language = locale
        engine.setPitch(1.12f)
        engine.setSpeechRate(0.98f)

        val femaleVoice: Voice? = runCatching {
            val matching = engine.voices?.filter { v ->
                v.locale.language.equals(locale.language, ignoreCase = true)
            }.orEmpty()
            val nonMale = matching.filterNot { v ->
                val n = v.name.lowercase()
                "male" in n && "female" !in n || "iom" in n || "iod" in n || "tpd" in n || "ban" in n && "x-ban" !in n
            }
            val pool = nonMale.ifEmpty { matching }
            pool.firstOrNull { v ->
                val n = v.name.lowercase()
                "female" in n || "woman" in n || "sfg" in n || "tpf" in n || "tpc" in n ||
                    "iob" in n || "iog" in n || "x-ban" in n || "wavenet-f" in n || "wavenet-c" in n || "wavenet-e" in n
            } ?: pool.firstOrNull()
        }.getOrNull()

        if (femaleVoice != null) {
            runCatching { engine.voice = femaleVoice }
        }
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val cleaned = text
            .replace(Regex("\\*\\*|__|`|#"), "")
            .take(900)
        configureVoiceForLanguage(currentLanguage)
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
