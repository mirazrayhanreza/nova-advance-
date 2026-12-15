package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_core_prefs")

class NovaPreferencesRepository(private val context: Context) {

    private object Keys {
        val WORKER_URL = stringPreferencesKey("worker_endpoint_url")
        val WS_URL = stringPreferencesKey("ws_endpoint_url")
        val FALLBACK_API_KEY = stringPreferencesKey("fallback_api_key")
        val VOICE_LOCK_ENABLED = booleanPreferencesKey("voice_lock_enabled")
        val AUTO_SPEAK_ENABLED = booleanPreferencesKey("auto_speak_enabled")
        val LANGUAGE = stringPreferencesKey("nova_language")
        val PREFERRED_VOICE_NAME = stringPreferencesKey("preferred_voice_name")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")

        val VOICE_CALIBRATED = booleanPreferencesKey("voice_calibrated")
        val VOICE_MIN_HZ = floatPreferencesKey("voice_min_hz")
        val VOICE_MAX_HZ = floatPreferencesKey("voice_max_hz")
        val VOICE_MEDIAN_HZ = floatPreferencesKey("voice_median_hz")
        val VOICE_SAMPLES = intPreferencesKey("voice_samples")

        val DROPSHIP_ORDERS_JSON = stringPreferencesKey("dropship_orders_json")
        val HOST_ENDPOINTS_JSON = stringPreferencesKey("host_endpoints_json")
        val SOCIAL_POSTS_JSON = stringPreferencesKey("social_posts_json")
    }

    val settingsFlow: Flow<NovaSettings> = context.novaDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: NovaLanguage.EN_US.bcp47
        val language = NovaLanguage.entries.firstOrNull { it.bcp47 == langCode } ?: NovaLanguage.EN_US
        NovaSettings(
            workerEndpointUrl = prefs[Keys.WORKER_URL] ?: "https://nova.hmmirazreza2.workers.dev/api/chat",
            wsEndpointUrl = prefs[Keys.WS_URL] ?: "ws://localhost:8765",
            fallbackApiKey = prefs[Keys.FALLBACK_API_KEY] ?: "",
            voiceLockEnabled = prefs[Keys.VOICE_LOCK_ENABLED] ?: false,
            autoSpeakEnabled = prefs[Keys.AUTO_SPEAK_ENABLED] ?: true,
            language = language,
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE_NAME] ?: "",
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.15f
        )
    }

    val voiceProfileFlow: Flow<VoiceProfile> = context.novaDataStore.data.map { prefs ->
        VoiceProfile(
            isCalibrated = prefs[Keys.VOICE_CALIBRATED] ?: false,
            minPitchHz = prefs[Keys.VOICE_MIN_HZ] ?: 95f,
            maxPitchHz = prefs[Keys.VOICE_MAX_HZ] ?: 175f,
            medianPitchHz = prefs[Keys.VOICE_MEDIAN_HZ] ?: 135f,
            sampleCount = prefs[Keys.VOICE_SAMPLES] ?: 0
        )
    }

    val ordersFlow: Flow<List<DropshipOrder>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[Keys.DROPSHIP_ORDERS_JSON]
        if (raw.isNullOrBlank()) emptyList() else parseOrders(raw)
    }

    val hostEndpointsFlow: Flow<List<HostEndpoint>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[Keys.HOST_ENDPOINTS_JSON]
        if (raw.isNullOrBlank()) defaultHostEndpoints() else parseHostEndpoints(raw)
    }

    val socialPostsFlow: Flow<List<SocialPostDraft>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[Keys.SOCIAL_POSTS_JSON]
        if (raw.isNullOrBlank()) emptyList() else parseSocialPosts(raw)
    }

    suspend fun saveSettings(settings: NovaSettings) {
        context.novaDataStore.edit { prefs ->
            prefs[Keys.WORKER_URL] = settings.workerEndpointUrl.trim()
            prefs[Keys.WS_URL] = settings.wsEndpointUrl.trim().ifEmpty { "ws://localhost:8765" }
            prefs[Keys.FALLBACK_API_KEY] = settings.fallbackApiKey.trim()
            prefs[Keys.VOICE_LOCK_ENABLED] = settings.voiceLockEnabled
            prefs[Keys.AUTO_SPEAK_ENABLED] = settings.autoSpeakEnabled
            prefs[Keys.LANGUAGE] = settings.language.bcp47
            prefs[Keys.PREFERRED_VOICE_NAME] = settings.preferredVoiceName.trim()
            prefs[Keys.TTS_PITCH] = settings.ttsPitch.coerceIn(0.85f, 1.45f)
        }
    }

    suspend fun saveVoiceProfile(profile: VoiceProfile) {
        context.novaDataStore.edit { prefs ->
            prefs[Keys.VOICE_CALIBRATED] = profile.isCalibrated
            prefs[Keys.VOICE_MIN_HZ] = profile.minPitchHz
            prefs[Keys.VOICE_MAX_HZ] = profile.maxPitchHz
            prefs[Keys.VOICE_MEDIAN_HZ] = profile.medianPitchHz
            prefs[Keys.VOICE_SAMPLES] = profile.sampleCount
        }
    }

    suspend fun saveOrders(orders: List<DropshipOrder>) {
        val arr = JSONArray()
        orders.forEach { order ->
            arr.put(JSONObject().apply {
                put("id", order.id)
                put("customerName", order.customerName)
                put("productName", order.productName)
                put("revenueUsd", order.revenueUsd)
                put("costUsd", order.costUsd)
                put("status", order.status.name)
            })
        }
        context.novaDataStore.edit { it[Keys.DROPSHIP_ORDERS_JSON] = arr.toString() }
    }

    suspend fun saveHostEndpoints(endpoints: List<HostEndpoint>) {
        val arr = JSONArray()
        endpoints.forEach { ep ->
            arr.put(JSONObject().apply {
                put("id", ep.id)
                put("name", ep.name)
                put("url", ep.url)
                put("provider", ep.provider)
            })
        }
        context.novaDataStore.edit { it[Keys.HOST_ENDPOINTS_JSON] = arr.toString() }
    }

    suspend fun saveSocialPosts(posts: List<SocialPostDraft>) {
        val arr = JSONArray()
        posts.forEach { post ->
            arr.put(JSONObject().apply {
                put("id", post.id)
                put("platform", post.platform)
                put("caption", post.caption)
                put("scheduledTime", post.scheduledTime)
                put("isPublished", post.isPublished)
            })
        }
        context.novaDataStore.edit { it[Keys.SOCIAL_POSTS_JSON] = arr.toString() }
    }

    private fun parseOrders(raw: String): List<DropshipOrder> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            DropshipOrder(
                id = obj.getString("id"),
                customerName = obj.getString("customerName"),
                productName = obj.getString("productName"),
                revenueUsd = obj.getDouble("revenueUsd"),
                costUsd = obj.getDouble("costUsd"),
                status = OrderStatus.entries.firstOrNull { it.name == obj.optString("status") }
                    ?: OrderStatus.PENDING
            )
        }
    }.getOrDefault(emptyList())

    private fun parseHostEndpoints(raw: String): List<HostEndpoint> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            HostEndpoint(
                id = obj.getString("id"),
                name = obj.getString("name"),
                url = obj.getString("url"),
                provider = obj.optString("provider", "Cloudflare")
            )
        }
    }.getOrDefault(defaultHostEndpoints())

    private fun parseSocialPosts(raw: String): List<SocialPostDraft> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            SocialPostDraft(
                id = obj.getString("id"),
                platform = obj.getString("platform"),
                caption = obj.getString("caption"),
                scheduledTime = obj.getString("scheduledTime"),
                isPublished = obj.optBoolean("isPublished", false)
            )
        }
    }.getOrDefault(emptyList())

    private fun defaultHostEndpoints(): List<HostEndpoint> = listOf(
        HostEndpoint(
            id = "nova-worker",
            name = "NOVA Worker",
            url = "https://nova.hmmirazreza2.workers.dev",
            provider = "Cloudflare"
        ),
        HostEndpoint(
            id = "cf-edge",
            name = "Cloudflare Edge DNS",
            url = "https://1.1.1.1/cdn-cgi/trace",
            provider = "Cloudflare"
        ),
        HostEndpoint(
            id = "cf-pages",
            name = "Cloudflare Status API",
            url = "https://www.cloudflarestatus.com/api/v2/status.json",
            provider = "Cloudflare"
        ),
        HostEndpoint(
            id = "cpanel-hub",
            name = "cPanel Services Check",
            url = "https://cpanel.net",
            provider = "cPanel"
        )
    )
}
