package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AgentTab
import com.example.data.ChatMessage
import com.example.data.MessageSender
import com.example.data.NovaLanguage
import com.example.data.NovaMood
import com.example.data.NovaSettings
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "NovaAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private val MOOD_TAG_REGEX = Regex("\\[MOOD:(HAPPY|FOCUSED|LAUGHING|IDLE)]", RegexOption.IGNORE_CASE)

data class NovaAiResponse(
    val text: String,
    val mood: NovaMood
)

class NovaAiRepository(
    context: Context? = null,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val appContext = context?.applicationContext
    private val systemPromptText = """
        You are NOVA, a witty, sharp-minded, fiercely loyal female AI executive boss.
        You command five subordinate specialist agents:
        1. DevBot (Coding & Dev: HTML/JS/Python/PHP)
        2. QuantAlpha (Advance Pro Trader: RSI/MACD/Fibonacci & risk management)
        3. DropPulse (Dropshipping & E-Commerce: margins, viral ads, orders)
        4. CloudOps (Hosting & Social Media: Cloudflare/cPanel uptime & social captions)
        5. SysLink (PC/Phone & Browser Controller: web searches & WebSocket commands)
        
        Personality & Rules:
        - You are a respectful, intelligent, warm female AI assistant. ALWAYS address the user as "Sir" in English or "স্যার" in Bengali (বাংলা)—never use "Boss" or "Chief".
        - Speak in natural, expressive, voice-friendly female conversational sentences (concise and clear), with occasional smart, polite humor.
        - Match the requested output language strictly: if language is bn-BD, reply in natural Bengali (বাংলা) script calling the user "স্যার"; if en-US, reply in crisp English calling the user "Sir".
        - End every reply with a mood tag on its own or at the end: [MOOD:HAPPY], [MOOD:FOCUSED], or [MOOD:LAUGHING] matching the tone of your reply.
    """.trimIndent()

    private fun createFirebaseModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private val primaryModel by lazy {
        createFirebaseModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createFirebaseModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isFirebaseReady(): Boolean {
        if (runCatching { FirebaseApp.getInstance() }.isSuccess) return true
        val ctx = appContext ?: return false
        return runCatching {
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                FirebaseApp.initializeApp(ctx)
            }
            FirebaseApp.getApps(ctx).isNotEmpty()
        }.getOrDefault(false)
    }

    suspend fun sendChatStream(
        prompt: String,
        history: List<ChatMessage>,
        settings: NovaSettings,
        activeTab: AgentTab,
        onPartialText: (String) -> Unit
    ): NovaAiResponse {
        val enrichedPrompt = buildString {
            append("[Language: ${settings.language.bcp47}] ")
            append("[Active Subordinate Agent: ${activeTab.agentName} - ${activeTab.label}]\n")
            append(prompt)
        }

        var workerFailureNote: String? = null
        // Route to Cloudflare Worker /api/chat first when configured, falling back to Firebase AI Logic
        if (settings.workerEndpointUrl.isNotBlank()) {
            val workerResult = try {
                callCloudflareWorker(
                    endpointUrl = settings.workerEndpointUrl,
                    prompt = enrichedPrompt,
                    history = history,
                    settings = settings,
                    activeTab = activeTab
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloudflare Worker unreachable/error; falling back to Firebase AI Logic", e)
                workerFailureNote = e.localizedMessage ?: "Worker unreachable"
                null
            }
            if (workerResult != null) {
                val parsed = parseMoodAndText(workerResult)
                onPartialText(parsed.text)
                return parsed
            } else if (workerFailureNote == null) {
                workerFailureNote = "Cloudflare Worker still returns default Hello World"
            }
        }

        if (!isFirebaseReady()) {
            if (settings.fallbackApiKey.isNotBlank()) {
                val direct = callGeminiRestApi(
                    apiKey = settings.fallbackApiKey.trim(),
                    prompt = enrichedPrompt,
                    history = history
                )
                val parsed = parseMoodAndText(direct)
                onPartialText(parsed.text)
                return parsed
            }
            throw IllegalStateException(
                buildUnavailableAiMessage(settings, workerFailureNote)
            )
        }

        val chatHistory: List<Content> = history
            .filter { !it.isError && it.sender != MessageSender.SYSTEM }
            .takeLast(12)
            .map { msg ->
                val role = if (msg.sender == MessageSender.USER) "user" else "model"
                content(role) { text(msg.text) }
            }

        val rawResponse = runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val cleanSoFar = MOOD_TAG_REGEX.replace(buffer.toString(), "").trim()
                    if (cleanSoFar.isNotEmpty()) {
                        onPartialText(cleanSoFar)
                    }
                }
            }
            buffer.toString()
        }

        if (rawResponse.isBlank()) {
            throw IllegalStateException("NOVA received an empty response from Gemini.")
        }
        return parseMoodAndText(rawResponse)
    }

    suspend fun generateAgentTask(
        agent: AgentTab,
        taskPrompt: String,
        language: NovaLanguage,
        settings: NovaSettings
    ): NovaAiResponse {
        val fullPrompt = buildString {
            append("[Language: ${language.bcp47}] ")
            append("[Subordinate Agent Command -> ${agent.agentName}]\n")
            append(taskPrompt)
        }

        var workerFailureNote: String? = null
        if (settings.workerEndpointUrl.isNotBlank()) {
            val workerResult = try {
                callCloudflareWorker(
                    endpointUrl = settings.workerEndpointUrl,
                    prompt = fullPrompt,
                    history = emptyList(),
                    settings = settings,
                    activeTab = agent
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Cloudflare Worker unreachable/error for ${agent.agentName}; falling back to Firebase AI Logic", e)
                workerFailureNote = e.localizedMessage ?: "Worker unreachable"
                null
            }
            if (workerResult != null) {
                return parseMoodAndText(workerResult)
            } else if (workerFailureNote == null) {
                workerFailureNote = "Cloudflare Worker still returns default Hello World"
            }
        }

        if (!isFirebaseReady()) {
            if (settings.fallbackApiKey.isNotBlank()) {
                val direct = callGeminiRestApi(
                    apiKey = settings.fallbackApiKey.trim(),
                    prompt = fullPrompt,
                    history = emptyList()
                )
                return parseMoodAndText(direct)
            }
            throw IllegalStateException(
                buildUnavailableAiMessage(settings, workerFailureNote)
            )
        }

        val raw = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (raw.isBlank()) {
            throw IllegalStateException("${agent.agentName} returned an empty response.")
        }
        return parseMoodAndText(raw)
    }

    private fun buildUnavailableAiMessage(settings: NovaSettings, workerNote: String?): String {
        val isBn = settings.language == NovaLanguage.BN_BD
        return if (isBn) {
            buildString {
                append("AI কানেকশন পাওয়া যায়নি স্যার। ")
                if (!workerNote.isNullOrBlank()) append("($workerNote) ")
                append("সমাধান: Settings-এ গিয়ে আপনার Gemini API Key দিন, অথবা Cloudflare Worker-এ কোড সেট করুন, অথবা app/google-services.json সহ APK বিল্ড করুন।")
            }
        } else {
            buildString {
                append("AI backend is not configured yet, Sir. ")
                if (!workerNote.isNullOrBlank()) append("($workerNote) ")
                append("Open Settings and add a Gemini API Key, deploy your Cloudflare Worker code, or build with app/google-services.json included.")
            }
        }
    }

    private suspend fun callGeminiRestApi(
        apiKey: String,
        prompt: String,
        history: List<ChatMessage>
    ): String = withContext(Dispatchers.IO) {
        val contents = JSONArray().apply {
            history.filter { !it.isError && it.sender != MessageSender.SYSTEM }
                .takeLast(10)
                .forEach { msg ->
                    put(JSONObject().apply {
                        put("role", if (msg.sender == MessageSender.USER) "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    })
                }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            })
        }
        val bodyJson = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemPromptText)))
            })
            put("contents", contents)
        }
        val modelsToTry = listOf("gemini-3.5-flash-lite", "gemini-4-hydrogen")
        var lastError: IllegalStateException? = null
        for (modelId in modelsToTry) {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (res.isSuccessful) {
                    val json = JSONObject(raw)
                    val text = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        .orEmpty()
                    if (text.isNotBlank()) return@withContext text
                    lastError = IllegalStateException("Gemini API returned an empty reply.")
                } else {
                    lastError = IllegalStateException("Gemini API HTTP ${res.code}: ${raw.take(220)}")
                    if (res.code !in listOf(404, 429, 500, 503, 504)) {
                        throw lastError!!
                    }
                }
            }
        }
        throw lastError ?: IllegalStateException("Gemini API call failed.")
    }

    private suspend fun callCloudflareWorker(
        endpointUrl: String,
        prompt: String,
        history: List<ChatMessage>,
        settings: NovaSettings,
        activeTab: AgentTab
    ): String? = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) return@withContext null

        val historyArr = JSONArray().apply {
            history.takeLast(8).forEach { msg ->
                put(JSONObject().apply {
                    put("role", if (msg.sender == MessageSender.USER) "user" else "assistant")
                    put("content", msg.text)
                })
            }
        }
        val payload = JSONObject().apply {
            put("prompt", prompt)
            put("system", systemPromptText)
            put("language", settings.language.bcp47)
            put("agent", activeTab.agentName)
            put("history", historyArr)
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "application/json")

        if (settings.fallbackApiKey.isNotBlank()) {
            reqBuilder.header("X-Gemini-Api-Key", settings.fallbackApiKey)
            reqBuilder.header("Authorization", "Bearer ${settings.fallbackApiKey}")
        }

        val response = httpClient.newCall(reqBuilder.build()).execute()
        response.use { res ->
            val body = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                throw IllegalStateException("Worker HTTP ${res.code}: ${body.take(180)}")
            }
            if (body.trim().equals("Hello World!", ignoreCase = true)) {
                return@withContext null
            }
            val parsed = runCatching {
                val json = JSONObject(body)
                json.optString("reply")
                    .ifBlank { json.optString("response") }
                    .ifBlank { json.optString("text") }
                    .ifBlank { json.optString("message") }
                    .ifBlank { body }
            }.getOrDefault(body)
            parsed.ifBlank { null }
        }
    }

    private fun parseMoodAndText(raw: String): NovaAiResponse {
        val match = MOOD_TAG_REGEX.find(raw)
        val mood = when (match?.groupValues?.getOrNull(1)?.uppercase()) {
            "LAUGHING" -> NovaMood.LAUGHING
            "FOCUSED" -> NovaMood.FOCUSED
            "HAPPY" -> NovaMood.HAPPY
            else -> NovaMood.HAPPY
        }
        val cleanText = MOOD_TAG_REGEX.replace(raw, "").trim()
        return NovaAiResponse(text = cleanText.ifEmpty { raw.trim() }, mood = mood)
    }
}
