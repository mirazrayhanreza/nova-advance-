package com.example.network

import com.example.data.HostEndpoint
import com.example.data.WsConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class HostMonitorService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun checkEndpoint(endpoint: HostEndpoint): HostEndpoint = withContext(Dispatchers.IO) {
        val normalizedUrl = if (endpoint.url.startsWith("http://") || endpoint.url.startsWith("https://")) {
            endpoint.url
        } else {
            "https://${endpoint.url}"
        }
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val startNs = System.nanoTime()
        try {
            val req = Request.Builder()
                .url(normalizedUrl)
                .get()
                .header("User-Agent", "NOVA-CloudOps-Monitor/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                endpoint.copy(
                    isOnline = res.code in 200..399,
                    statusCode = res.code,
                    latencyMs = latency,
                    lastChecked = stamp
                )
            }
        } catch (_: Exception) {
            val latency = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            endpoint.copy(
                isOnline = false,
                statusCode = null,
                latencyMs = latency,
                lastChecked = stamp
            )
        }
    }
}

class RemoteBridgeClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) {
    private var webSocket: WebSocket? = null

    private val _connectionState = MutableStateFlow(WsConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WsConnectionState> = _connectionState.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(
        listOf("[SysLink] Ready to bridge to ws://localhost:8765")
    )
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    fun connect(url: String) {
        disconnect()
        val target = url.trim().ifEmpty { "ws://localhost:8765" }
        _connectionState.value = WsConnectionState.CONNECTING
        appendLog("Connecting to $target ...")

        val request = try {
            Request.Builder().url(target).build()
        } catch (e: Exception) {
            _connectionState.value = WsConnectionState.ERROR
            appendLog("Invalid WebSocket URL: ${e.message}")
            return
        }

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionState.value = WsConnectionState.CONNECTED
                appendLog("CONNECTED -> $target (HTTP ${response.code})")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                appendLog("RX <- $text")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                appendLog("Closing ($code): $reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionState.value = WsConnectionState.DISCONNECTED
                appendLog("Disconnected ($code)")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionState.value = WsConnectionState.ERROR
                appendLog("Bridge error: ${t.localizedMessage ?: "Connection refused"}")
            }
        })
    }

    fun sendCommand(action: String, payload: String = "") {
        val json = JSONObject().apply {
            put("source", "NOVA_ANDROID")
            put("action", action)
            put("payload", payload)
            put("timestamp", System.currentTimeMillis())
        }.toString()

        val ws = webSocket
        if (ws != null && _connectionState.value == WsConnectionState.CONNECTED) {
            ws.send(json)
            appendLog("TX -> $json")
        } else {
            appendLog("TX queued (not connected): $json")
        }
    }

    fun disconnect() {
        runCatching { webSocket?.close(1000, "User disconnect") }
        webSocket = null
        _connectionState.value = WsConnectionState.DISCONNECTED
    }

    private fun appendLog(entry: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _logs.value = (_logs.value + "[$stamp] $entry").takeLast(40)
    }
}
