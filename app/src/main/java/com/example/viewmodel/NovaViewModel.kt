package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NovaAiRepository
import com.example.data.AgentTab
import com.example.data.AiUiState
import com.example.data.AvatarMotionMode
import com.example.data.ChatMessage
import com.example.data.CodingLanguage
import com.example.data.DropshipOrder
import com.example.data.HostEndpoint
import com.example.data.MessageSender
import com.example.data.NovaLanguage
import com.example.data.NovaMood
import com.example.data.NovaPreferencesRepository
import com.example.data.NovaSettings
import com.example.data.OrderStatus
import com.example.data.SocialPostDraft
import com.example.data.TraderSymbol
import com.example.data.TradingMarketData
import com.example.data.TtsVoiceOption
import com.example.data.VoiceProfile
import com.example.data.WsConnectionState
import com.example.network.HostMonitorService
import com.example.network.RemoteBridgeClient
import com.example.voice.NovaSpeechManager
import com.example.voice.VoiceBiometricEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NovaViewModel"

class NovaViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = NovaPreferencesRepository(application)
    private val aiRepo = NovaAiRepository(application)
    private val biometricEngine = VoiceBiometricEngine()
    private val hostMonitorService = HostMonitorService()
    private val remoteBridge = RemoteBridgeClient()

    val settings: StateFlow<NovaSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, NovaSettings())

    val voiceProfile: StateFlow<VoiceProfile> = prefsRepo.voiceProfileFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoiceProfile())

    val orders: StateFlow<List<DropshipOrder>> = prefsRepo.ordersFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val socialPosts: StateFlow<List<SocialPostDraft>> = prefsRepo.socialPostsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _hostEndpoints = MutableStateFlow<List<HostEndpoint>>(emptyList())
    val hostEndpoints: StateFlow<List<HostEndpoint>> = _hostEndpoints.asStateFlow()

    val wsConnectionState: StateFlow<WsConnectionState> = remoteBridge.connectionState
    val wsLogs: StateFlow<List<String>> = remoteBridge.logs

    private val _activeAgentTab = MutableStateFlow(AgentTab.CODING)
    val activeAgentTab: StateFlow<AgentTab> = _activeAgentTab.asStateFlow()

    private val _novaMood = MutableStateFlow(NovaMood.IDLE)
    val novaMood: StateFlow<NovaMood> = _novaMood.asStateFlow()

    private val _motionMode = MutableStateFlow(AvatarMotionMode.POISED)
    val motionMode: StateFlow<AvatarMotionMode> = _motionMode.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _liveAmplitude = MutableStateFlow(0f)
    val liveAmplitude: StateFlow<Float> = _liveAmplitude.asStateFlow()

    private val _lastObservedPitchHz = MutableStateFlow<Float?>(null)
    val lastObservedPitchHz: StateFlow<Float?> = _lastObservedPitchHz.asStateFlow()

    private val _voiceLockStatusMessage = MutableStateFlow<String?>(null)
    val voiceLockStatusMessage: StateFlow<String?> = _voiceLockStatusMessage.asStateFlow()

    private val _isCalibratingVoice = MutableStateFlow(false)
    val isCalibratingVoice: StateFlow<Boolean> = _isCalibratingVoice.asStateFlow()

    private val _calibrationProgress = MutableStateFlow(0f)
    val calibrationProgress: StateFlow<Float> = _calibrationProgress.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _isLiveStageOpen = MutableStateFlow(false)
    val isLiveStageOpen: StateFlow<Boolean> = _isLiveStageOpen.asStateFlow()

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                sender = MessageSender.NOVA,
                text = "Online and ready at your service, Sir. Five subordinate agents are standing by—what would you like to work on today?",
                agentTag = "NOVA Core"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    // Coding Agent State
    private val _codingLanguage = MutableStateFlow(CodingLanguage.HTML_JS)
    val codingLanguage: StateFlow<CodingLanguage> = _codingLanguage.asStateFlow()

    private val _codeSnippets = MutableStateFlow(
        mapOf(
            CodingLanguage.HTML_JS to defaultHtmlCode(),
            CodingLanguage.PYTHON to defaultPythonCode(),
            CodingLanguage.PHP to defaultPhpCode()
        )
    )
    val codeSnippets: StateFlow<Map<CodingLanguage, String>> = _codeSnippets.asStateFlow()

    private val _codingAiOutput = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val codingAiOutput: StateFlow<AiUiState> = _codingAiOutput.asStateFlow()

    // Trader Agent State
    val traderSymbols: List<TraderSymbol> = TradingMarketData.getSymbols()
    private val _selectedSymbolIndex = MutableStateFlow(0)
    val selectedSymbolIndex: StateFlow<Int> = _selectedSymbolIndex.asStateFlow()

    private val _traderAnalysisState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val traderAnalysisState: StateFlow<AiUiState> = _traderAnalysisState.asStateFlow()

    // Dropship Agent State
    private val _adCopyState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val adCopyState: StateFlow<AiUiState> = _adCopyState.asStateFlow()

    // Hosting & Social Agent State
    private val _isCheckingHosts = MutableStateFlow(false)
    val isCheckingHosts: StateFlow<Boolean> = _isCheckingHosts.asStateFlow()

    private val _socialCaptionState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val socialCaptionState: StateFlow<AiUiState> = _socialCaptionState.asStateFlow()

    private var voiceMonitorJob: Job? = null

    private val _availableTtsVoices = MutableStateFlow<List<TtsVoiceOption>>(emptyList())
    val availableTtsVoices: StateFlow<List<TtsVoiceOption>> = _availableTtsVoices.asStateFlow()

    private val speechManager: NovaSpeechManager = NovaSpeechManager(
        context = application,
        onSpeakingChanged = { speaking ->
            _isSpeaking.value = speaking
            if (!speaking && _novaMood.value == NovaMood.SPEAKING) {
                _novaMood.value = NovaMood.IDLE
            }
        },
        onPartialSpeechResult = { partial ->
            _liveTranscript.value = partial
        },
        onFinalSpeechResult = { transcript ->
            _isListening.value = false
            _liveTranscript.value = transcript
            handleRecognizedVoiceCommand(transcript)
        },
        onSpeechAmplitude = { amp ->
            _liveAmplitude.value = amp
        },
        onSpeechError = { errMsg ->
            _isListening.value = false
            _voiceLockStatusMessage.value = errMsg
        },
        onTtsReady = {
            _availableTtsVoices.value = speechManager.getAvailableVoices(settings.value.language)
        }
    )

    init {
        viewModelScope.launch {
            prefsRepo.hostEndpointsFlow.collect { stored ->
                if (_hostEndpoints.value.isEmpty()) {
                    _hostEndpoints.value = stored
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.settingsFlow.collect { cfg ->
                speechManager.updateTtsConfig(cfg.language, cfg.preferredVoiceName, cfg.ttsPitch)
                _availableTtsVoices.value = speechManager.getAvailableVoices(cfg.language)
            }
        }
    }

    fun getTtsVoicesForLanguage(language: NovaLanguage): List<TtsVoiceOption> =
        speechManager.getAvailableVoices(language)

    fun previewTtsVoice(language: NovaLanguage, voiceName: String, pitch: Float) {
        speechManager.previewVoice(language, voiceName, pitch)
    }

    fun selectAgentTab(tab: AgentTab) {
        _activeAgentTab.value = tab
    }

    fun setLiveStageOpen(open: Boolean) {
        _isLiveStageOpen.value = open
    }

    fun setMotionMode(mode: AvatarMotionMode) {
        _motionMode.value = mode
        when (mode) {
            AvatarMotionMode.DANCING -> _novaMood.value = NovaMood.LAUGHING
            AvatarMotionMode.WALKING -> _novaMood.value = NovaMood.HAPPY
            AvatarMotionMode.POISED -> _novaMood.value = NovaMood.IDLE
        }
    }

    fun cycleMoodPreview() {
        val next = when (_novaMood.value) {
            NovaMood.IDLE -> NovaMood.HAPPY
            NovaMood.HAPPY -> NovaMood.FOCUSED
            NovaMood.FOCUSED -> NovaMood.LAUGHING
            else -> NovaMood.IDLE
        }
        _novaMood.value = next
    }

    fun toggleLanguage() {
        val current = settings.value
        val nextLang = if (current.language == NovaLanguage.EN_US) NovaLanguage.BN_BD else NovaLanguage.EN_US
        updateSettings(current.copy(language = nextLang))
        val greeting = if (nextLang == NovaLanguage.BN_BD) {
            "বাংলা মোড চালু হয়েছে স্যার! বলুন, আমি আপনার জন্য কী করতে পারি?"
        } else {
            "Switched to English, Sir. Tell me what you would like to build or run."
        }
        appendNovaMessage(greeting, "NOVA Core", NovaMood.HAPPY)
    }

    fun updateSettings(newSettings: NovaSettings) {
        viewModelScope.launch {
            prefsRepo.saveSettings(newSettings)
        }
    }

    fun sendChatPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return

        val lower = clean.lowercase()
        when {
            lower.contains("stop danc") || lower.contains("stop walk") || lower.contains("stand still") ||
                lower.contains("থাম") || lower.contains("দাড়া") || lower.contains("দাঁড়া") -> {
                _motionMode.value = AvatarMotionMode.POISED
            }
            lower.contains("dance") || lower.contains("dench") || lower.contains("নাচ") ||
                lower.contains("ড্যান্স") || lower.contains("nach") -> {
                _motionMode.value = AvatarMotionMode.DANCING
                _novaMood.value = NovaMood.LAUGHING
            }
            lower.contains("walk") || lower.contains("stroll") || lower.contains("হাঁট") ||
                lower.contains("হাট") || lower.contains("হাঁটাচলা") || lower.contains("hato") -> {
                _motionMode.value = AvatarMotionMode.WALKING
                _novaMood.value = NovaMood.HAPPY
            }
        }

        val currentTab = _activeAgentTab.value
        val userMsg = ChatMessage(sender = MessageSender.USER, text = clean)
        _chatMessages.value = _chatMessages.value + userMsg
        _aiUiState.value = AiUiState.Loading
        if (_motionMode.value == AvatarMotionMode.POISED) {
            _novaMood.value = NovaMood.FOCUSED
        }

        viewModelScope.launch {
            try {
                val res = aiRepo.sendChatStream(
                    prompt = clean,
                    history = _chatMessages.value,
                    settings = settings.value,
                    activeTab = currentTab,
                    onPartialText = { partial ->
                        _aiUiState.value = AiUiState.Streaming(partial)
                    }
                )
                _aiUiState.value = AiUiState.Success(res.text)
                appendNovaMessage(res.text, currentTab.agentName, res.mood)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                val msg = "Request timed out, Sir. Please give it another try."
                _aiUiState.value = AiUiState.Error(msg)
                appendErrorMessage(msg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                val msg = e.localizedMessage ?: "AI core error occurred."
                _aiUiState.value = AiUiState.Error(msg)
                appendErrorMessage(msg)
            }
        }
    }

    private fun appendNovaMessage(text: String, agentTag: String, mood: NovaMood) {
        _novaMood.value = mood
        _chatMessages.value = _chatMessages.value + ChatMessage(
            sender = MessageSender.NOVA,
            text = text,
            agentTag = agentTag
        )
        if (settings.value.autoSpeakEnabled) {
            speechManager.speak(text)
        }
    }

    private fun appendErrorMessage(message: String) {
        _novaMood.value = NovaMood.FOCUSED
        _chatMessages.value = _chatMessages.value + ChatMessage(
            sender = MessageSender.SYSTEM,
            text = message,
            agentTag = "Error",
            isError = true
        )
    }

    fun stopSpeaking() {
        speechManager.stopSpeaking()
    }

    fun calibrateOwnerVoice() {
        if (_isCalibratingVoice.value) return
        _isCalibratingVoice.value = true
        _calibrationProgress.value = 0f
        _voiceLockStatusMessage.value = "Listening to calibrate your vocal pitch..."
        viewModelScope.launch {
            try {
                val result = biometricEngine.calibrateOwnerVoice { progress, amp, pitch ->
                    _calibrationProgress.value = progress
                    _liveAmplitude.value = amp
                    if (pitch > 0f) _lastObservedPitchHz.value = pitch
                }
                prefsRepo.saveVoiceProfile(result.profile)
                prefsRepo.saveSettings(settings.value.copy(voiceLockEnabled = true))
                _voiceLockStatusMessage.value = result.message
                _novaMood.value = NovaMood.HAPPY
                appendNovaMessage(
                    if (settings.value.language == NovaLanguage.BN_BD) {
                        "ভয়েস লক সেট করা হয়েছে স্যার! আপনার কণ্ঠ (${result.profile.medianPitchHz.toInt()} Hz) ছাড়া আর কারো নির্দেশ আমি শুনব না।"
                    } else {
                        "Voiceprint locked at ${result.profile.medianPitchHz.toInt()} Hz, Sir. I will only respond to your voice."
                    },
                    "Security",
                    NovaMood.HAPPY
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _voiceLockStatusMessage.value = e.localizedMessage ?: "Calibration failed."
            } finally {
                _isCalibratingVoice.value = false
                _liveAmplitude.value = 0f
            }
        }
    }

    fun startVoiceListening() {
        if (_isListening.value) {
            stopVoiceListening()
            return
        }
        speechManager.stopSpeaking()
        _isListening.value = true
        _liveTranscript.value = ""
        _lastObservedPitchHz.value = null
        _voiceLockStatusMessage.value = if (settings.value.voiceLockEnabled) {
            "Verifying owner vocal pitch..."
        } else {
            "Listening (${settings.value.language.shortLabel})..."
        }

        // Capture brief pitch sample before or alongside recognizer if voice lock is armed
        voiceMonitorJob?.cancel()
        if (settings.value.voiceLockEnabled && voiceProfile.value.isCalibrated) {
            voiceMonitorJob = viewModelScope.launch {
                val medianHz = biometricEngine.monitorLiveAudioSample(durationMs = 1700L) { amp, pitch ->
                    _liveAmplitude.value = amp
                    if (pitch > 0f) _lastObservedPitchHz.value = pitch
                }
                _lastObservedPitchHz.value = medianHz
                _voiceLockStatusMessage.value = "Listening (${settings.value.language.shortLabel})..."
                speechManager.startListening(settings.value.language)
            }
        } else {
            speechManager.startListening(settings.value.language)
        }
    }

    fun stopVoiceListening() {
        voiceMonitorJob?.cancel()
        speechManager.stopListening()
        _isListening.value = false
        _liveAmplitude.value = 0f
        _voiceLockStatusMessage.value = null
    }

    private fun handleRecognizedVoiceCommand(transcript: String) {
        val currentSettings = settings.value
        val profile = voiceProfile.value
        val observedHz = _lastObservedPitchHz.value

        if (currentSettings.voiceLockEnabled && profile.isCalibrated && observedHz != null) {
            if (!biometricEngine.isPitchAuthorized(observedHz, profile)) {
                val rejection = if (currentSettings.language == NovaLanguage.BN_BD) {
                    "দুঃখিত, অচেনা কণ্ঠ (${observedHz.toInt()} Hz) শনাক্ত হয়েছে। আমি শুধু স্যারের নির্দেশ মানি!"
                } else {
                    "Excuse me, unrecognized voice (${observedHz.toInt()} Hz). My biometric lock only answers to Sir (${profile.minPitchHz.toInt()}–${profile.maxPitchHz.toInt()} Hz)!"
                }
                _voiceLockStatusMessage.value = "Rejected unrecognized voice (${observedHz.toInt()} Hz)"
                appendNovaMessage(rejection, "Voice Lock", NovaMood.LAUGHING)
                return
            } else {
                _voiceLockStatusMessage.value = "Owner verified (${observedHz.toInt()} Hz)"
            }
        }
        sendChatPrompt(transcript)
    }

    // --- Coding & Dev Agent ---
    fun selectCodingLanguage(lang: CodingLanguage) {
        _codingLanguage.value = lang
    }

    fun updateCodeContent(code: String) {
        val currentMap = _codeSnippets.value.toMutableMap()
        currentMap[_codingLanguage.value] = code
        _codeSnippets.value = currentMap
    }

    fun runCodingAssistant(instruction: String) {
        val lang = _codingLanguage.value
        val currentCode = _codeSnippets.value[lang].orEmpty()
        _codingAiOutput.value = AiUiState.Loading
        viewModelScope.launch {
            try {
                val prompt = """
                    Language: ${lang.label}
                    User request: $instruction
                    Current code:
                    ```${lang.extension}
                    $currentCode
                    ```
                    If Language is Python or PHP and the user asks to run/check output, provide the exact expected execution output and brief review. If asked to write or modify code, return clean improved code and a polite Sir-ready note.
                """.trimIndent()
                val res = aiRepo.generateAgentTask(AgentTab.CODING, prompt, settings.value.language, settings.value)
                _codingAiOutput.value = AiUiState.Success(res.text)
                _novaMood.value = res.mood
                extractCodeBlock(res.text)?.let { newCode ->
                    updateCodeContent(newCode)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codingAiOutput.value = AiUiState.Error(e.localizedMessage ?: "DevBot error")
            }
        }
    }

    private fun extractCodeBlock(text: String): String? {
        val regex = Regex("```(?:html|javascript|js|python|py|php)?\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    // --- Trader Agent ---
    fun selectTraderSymbol(index: Int) {
        _selectedSymbolIndex.value = index.coerceIn(0, traderSymbols.lastIndex)
    }

    fun runTraderAiAnalysis(
        symbol: TraderSymbol,
        latestRsi: Float,
        latestMacd: Float,
        riskSummary: String
    ) {
        _traderAnalysisState.value = AiUiState.Loading
        val latest = symbol.candles.last()
        viewModelScope.launch {
            try {
                val prompt = """
                    Analyze ${symbol.symbol} (${symbol.name}):
                    - Current Close: ${latest.close} (High: ${latest.high}, Low: ${latest.low})
                    - RSI(14): ${String.format(java.util.Locale.US, "%.1f", latestRsi)}
                    - MACD Line: ${String.format(java.util.Locale.US, "%.3f", latestMacd)}
                    - Risk Setup: $riskSummary
                    Provide key support/resistance bias, momentum read from RSI/MACD, and clear invalidation discipline.
                """.trimIndent()
                val res = aiRepo.generateAgentTask(AgentTab.TRADER, prompt, settings.value.language, settings.value)
                _traderAnalysisState.value = AiUiState.Success(res.text)
                _novaMood.value = res.mood
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _traderAnalysisState.value = AiUiState.Error(e.localizedMessage ?: "QuantAlpha error")
            }
        }
    }

    // --- Dropshipping & E-Commerce Agent ---
    fun generateViralAdCopy(productName: String, audience: String, angle: String) {
        if (productName.isBlank()) return
        _adCopyState.value = AiUiState.Loading
        viewModelScope.launch {
            try {
                val prompt = """
                    Create high-converting viral ad copy for:
                    - Product: $productName
                    - Target Audience: ${audience.ifBlank { "Online impulse shoppers" }}
                    - Angle: $angle
                    Include: 2 scroll-stopping TikTok/Reels hooks, primary Meta ad text, and a punchy CTA.
                """.trimIndent()
                val res = aiRepo.generateAgentTask(AgentTab.DROPSHIP, prompt, settings.value.language, settings.value)
                _adCopyState.value = AiUiState.Success(res.text)
                _novaMood.value = res.mood
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _adCopyState.value = AiUiState.Error(e.localizedMessage ?: "DropPulse error")
            }
        }
    }

    fun addOrder(customerName: String, productName: String, revenue: Double, cost: Double) {
        if (customerName.isBlank() || productName.isBlank()) return
        val updated = listOf(
            DropshipOrder(
                customerName = customerName.trim(),
                productName = productName.trim(),
                revenueUsd = revenue,
                costUsd = cost
            )
        ) + orders.value
        viewModelScope.launch { prefsRepo.saveOrders(updated) }
    }

    fun cycleOrderStatus(orderId: String) {
        val updated = orders.value.map { order ->
            if (order.id == orderId) {
                val nextStatus = when (order.status) {
                    OrderStatus.PENDING -> OrderStatus.SHIPPED
                    OrderStatus.SHIPPED -> OrderStatus.DELIVERED
                    OrderStatus.DELIVERED -> OrderStatus.PENDING
                }
                order.copy(status = nextStatus)
            } else order
        }
        viewModelScope.launch { prefsRepo.saveOrders(updated) }
    }

    fun deleteOrder(orderId: String) {
        val updated = orders.value.filterNot { it.id == orderId }
        viewModelScope.launch { prefsRepo.saveOrders(updated) }
    }

    // --- Hosting & Social Media Agent ---
    fun checkAllHosts() {
        if (_isCheckingHosts.value) return
        _isCheckingHosts.value = true
        viewModelScope.launch {
            try {
                val current = _hostEndpoints.value
                val checked = current.map { ep -> hostMonitorService.checkEndpoint(ep) }
                _hostEndpoints.value = checked
            } finally {
                _isCheckingHosts.value = false
            }
        }
    }

    fun addHostEndpoint(name: String, url: String, provider: String) {
        if (name.isBlank() || url.isBlank()) return
        val updated = _hostEndpoints.value + HostEndpoint(
            name = name.trim(),
            url = url.trim(),
            provider = provider
        )
        _hostEndpoints.value = updated
        viewModelScope.launch {
            prefsRepo.saveHostEndpoints(updated)
            checkAllHosts()
        }
    }

    fun generateSocialCaption(topic: String, platform: String) {
        if (topic.isBlank()) return
        _socialCaptionState.value = AiUiState.Loading
        viewModelScope.launch {
            try {
                val prompt = "Write an engaging $platform post with hashtags about: $topic"
                val res = aiRepo.generateAgentTask(AgentTab.HOSTING, prompt, settings.value.language, settings.value)
                _socialCaptionState.value = AiUiState.Success(res.text)
                _novaMood.value = res.mood
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _socialCaptionState.value = AiUiState.Error(e.localizedMessage ?: "CloudOps error")
            }
        }
    }

    fun scheduleSocialPost(platform: String, caption: String, scheduledTime: String) {
        if (caption.isBlank()) return
        val updated = listOf(
            SocialPostDraft(
                platform = platform,
                caption = caption.trim(),
                scheduledTime = scheduledTime.ifBlank { "Today 18:00" }
            )
        ) + socialPosts.value
        viewModelScope.launch { prefsRepo.saveSocialPosts(updated) }
    }

    fun togglePostPublished(postId: String) {
        val updated = socialPosts.value.map {
            if (it.id == postId) it.copy(isPublished = !it.isPublished) else it
        }
        viewModelScope.launch { prefsRepo.saveSocialPosts(updated) }
    }

    fun deleteSocialPost(postId: String) {
        val updated = socialPosts.value.filterNot { it.id == postId }
        viewModelScope.launch { prefsRepo.saveSocialPosts(updated) }
    }

    // --- PC/Phone & Browser Controller ---
    fun connectWebSocket(url: String) {
        remoteBridge.connect(url)
    }

    fun disconnectWebSocket() {
        remoteBridge.disconnect()
    }

    fun sendRemoteCommand(action: String, payload: String = "") {
        remoteBridge.sendCommand(action, payload)
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.release()
        remoteBridge.disconnect()
    }

    private fun defaultHtmlCode(): String = """
        <!DOCTYPE html>
        <html>
        <head>
          <style>
            body {
              margin: 0; font-family: system-ui, sans-serif;
              background: radial-gradient(circle at top, #112240, #060913);
              color: #f2f6ff; display: grid; place-items: center; min-height: 100vh;
            }
            .card {
              padding: 20px 24px; border-radius: 16px;
              border: 1px solid rgba(0,229,255,0.4);
              background: rgba(18,27,48,0.85); text-align: center;
              box-shadow: 0 0 28px rgba(0,229,255,0.18);
            }
            button {
              margin-top: 12px; padding: 10px 18px; border: 0; border-radius: 999px;
              background: linear-gradient(90deg, #00e5ff, #c77dff);
              color: #060913; font-weight: 700; cursor: pointer;
            }
          </style>
        </head>
        <body>
          <div class="card">
            <h2>NOVA Live Sandbox</h2>
            <p id="status">DevBot ready for deployment.</p>
            <button onclick="document.getElementById('status').innerText='Signal boosted at ' + new Date().toLocaleTimeString()">Ping Core</button>
          </div>
        </body>
        </html>
    """.trimIndent()

    private fun defaultPythonCode(): String = """
        def nova_profit_projection(capital: float, monthly_roi: float, months: int):
            balance = capital
            for m in range(1, months + 1):
                balance *= (1 + monthly_roi)
                print(f"Month {m}: ${'$'}{balance:,.2f}")
            return balance

        nova_profit_projection(2500.0, 0.08, 6)
    """.trimIndent()

    private fun defaultPhpCode(): String = """
        <?php
        header('Content-Type: application/json');
        ${'$'}agents = ['DevBot', 'QuantAlpha', 'DropPulse', 'CloudOps', 'SysLink'];
        echo json_encode([
            'status' => 'online',
            'boss' => 'NOVA',
            'active_agents' => count(${'$'}agents)
        ]);
    """.trimIndent()
}
