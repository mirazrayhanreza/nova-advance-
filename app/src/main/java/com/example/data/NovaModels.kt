package com.example.data

import java.util.UUID

enum class NovaLanguage(val bcp47: String, val shortLabel: String, val displayName: String) {
    EN_US("en-US", "EN-US", "English (US)"),
    BN_BD("bn-BD", "BN-BD", "বাংলা (BD)")
}

enum class NovaMood(val label: String) {
    IDLE("Poised"),
    FOCUSED("Focused"),
    HAPPY("Delighted"),
    LAUGHING("Laughing"),
    SPEAKING("Speaking")
}

enum class AvatarMotionMode(val label: String) {
    POISED("Poised"),
    WALKING("Walk"),
    DANCING("Dance")
}

enum class AgentTab(val label: String, val agentName: String) {
    CODING("Coding & Dev", "DevBot"),
    TRADER("Pro Trader", "QuantAlpha"),
    DROPSHIP("Dropship & E-Com", "DropPulse"),
    HOSTING("Hosting & Social", "CloudOps"),
    CONTROLLER("PC & Browser", "SysLink")
}

enum class MessageSender {
    USER,
    NOVA,
    SYSTEM
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val agentTag: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

data class VoiceProfile(
    val isCalibrated: Boolean = false,
    val minPitchHz: Float = 95f,
    val maxPitchHz: Float = 175f,
    val medianPitchHz: Float = 135f,
    val sampleCount: Int = 0
)

data class TtsVoiceOption(
    val name: String,
    val label: String,
    val isLocal: Boolean
)

data class NovaSettings(
    val workerEndpointUrl: String = "https://nova.hmmirazreza2.workers.dev/api/chat",
    val wsEndpointUrl: String = "ws://localhost:8765",
    val fallbackApiKey: String = "",
    val voiceLockEnabled: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val language: NovaLanguage = NovaLanguage.EN_US,
    val preferredVoiceName: String = "",
    val ttsPitch: Float = 1.15f
)

enum class CodingLanguage(val label: String, val extension: String) {
    HTML_JS("HTML / JS", "html"),
    PYTHON("Python", "py"),
    PHP("PHP", "php")
}

data class MarketCandle(
    val label: String,
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float
)

data class TraderSymbol(
    val symbol: String,
    val name: String,
    val basePrice: Float,
    val candles: List<MarketCandle>
)

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered")
}

data class DropshipOrder(
    val id: String = "ORD-${(1000..9999).random()}",
    val customerName: String,
    val productName: String,
    val revenueUsd: Double,
    val costUsd: Double,
    val status: OrderStatus = OrderStatus.PENDING
)

data class HostEndpoint(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val provider: String,
    val isOnline: Boolean? = null,
    val statusCode: Int? = null,
    val latencyMs: Long? = null,
    val lastChecked: String = "Not checked"
)

data class SocialPostDraft(
    val id: String = UUID.randomUUID().toString(),
    val platform: String,
    val caption: String,
    val scheduledTime: String,
    val isPublished: Boolean = false
)

enum class WsConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    ERROR("Error")
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}
