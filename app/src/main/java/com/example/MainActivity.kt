package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.AgentTab
import com.example.data.CodingLanguage
import com.example.data.MessageSender
import com.example.ui.agents.CodingAgentTab
import com.example.ui.agents.ControllerAgentTab
import com.example.ui.agents.DropshipAgentTab
import com.example.ui.agents.HostingSocialTab
import com.example.ui.agents.TraderAgentTab
import com.example.ui.components.LiveVoiceStageOverlay
import com.example.ui.components.NovaLeftStagePanel
import com.example.ui.components.NovaSettingsDialog
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaNavySurface
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaTheme
import com.example.viewmodel.NovaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            NovaTheme {
                NovaAppRoot()
            }
        }
    }
}

private enum class CompactDestination {
    STAGE,
    AGENTS
}

@Composable
fun NovaAppRoot(
    viewModel: NovaViewModel = viewModel()
) {
    val context = LocalContext.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceProfile by viewModel.voiceProfile.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeAgentTab.collectAsStateWithLifecycle()
    val mood by viewModel.novaMood.collectAsStateWithLifecycle()
    val motionMode by viewModel.motionMode.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val liveAmplitude by viewModel.liveAmplitude.collectAsStateWithLifecycle()
    val observedPitchHz by viewModel.lastObservedPitchHz.collectAsStateWithLifecycle()
    val voiceLockStatus by viewModel.voiceLockStatusMessage.collectAsStateWithLifecycle()
    val isCalibrating by viewModel.isCalibratingVoice.collectAsStateWithLifecycle()
    val calibrationProgress by viewModel.calibrationProgress.collectAsStateWithLifecycle()
    val liveTranscript by viewModel.liveTranscript.collectAsStateWithLifecycle()
    val isLiveStageOpen by viewModel.isLiveStageOpen.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()

    val codingLang by viewModel.codingLanguage.collectAsStateWithLifecycle()
    val codeSnippets by viewModel.codeSnippets.collectAsStateWithLifecycle()
    val codingAiOutput by viewModel.codingAiOutput.collectAsStateWithLifecycle()

    val selectedSymbolIndex by viewModel.selectedSymbolIndex.collectAsStateWithLifecycle()
    val traderAnalysisState by viewModel.traderAnalysisState.collectAsStateWithLifecycle()

    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val adCopyState by viewModel.adCopyState.collectAsStateWithLifecycle()

    val hostEndpoints by viewModel.hostEndpoints.collectAsStateWithLifecycle()
    val isCheckingHosts by viewModel.isCheckingHosts.collectAsStateWithLifecycle()
    val socialPosts by viewModel.socialPosts.collectAsStateWithLifecycle()
    val socialCaptionState by viewModel.socialCaptionState.collectAsStateWithLifecycle()

    val wsState by viewModel.wsConnectionState.collectAsStateWithLifecycle()
    val wsLogs by viewModel.wsLogs.collectAsStateWithLifecycle()

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var compactDestination by rememberSaveable { mutableStateOf(CompactDestination.STAGE) }
    var pendingAudioAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingAudioAction?.invoke()
        }
        pendingAudioAction = null
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingAudioAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(NovaObsidian)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isSplitScreen = maxWidth >= 720.dp

            if (isSplitScreen) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NovaLeftStagePanel(
                        mood = mood,
                        motionMode = motionMode,
                        isSpeaking = isSpeaking,
                        isListening = isListening,
                        audioAmplitude = liveAmplitude,
                        settings = settings,
                        voiceProfile = voiceProfile,
                        voiceLockStatus = voiceLockStatus,
                        chatMessages = chatMessages,
                        aiUiState = aiUiState,
                        onSendPrompt = viewModel::sendChatPrompt,
                        onMicClick = { runWithMicPermission { viewModel.startVoiceListening() } },
                        onStopSpeak = viewModel::stopSpeaking,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onOpenLiveStage = { viewModel.setLiveStageOpen(true) },
                        onOpenSettings = { showSettings = true },
                        onCycleMood = viewModel::cycleMoodPreview,
                        onMotionModeChanged = viewModel::setMotionMode,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(NovaBorderGlow)
                    )

                    NovaRightAgentsPanel(
                        activeTab = activeTab,
                        onSelectTab = viewModel::selectAgentTab,
                        codingLang = codingLang,
                        code = codeSnippets[codingLang].orEmpty(),
                        codingAiOutput = codingAiOutput,
                        onSelectCodingLang = viewModel::selectCodingLanguage,
                        onCodeChanged = viewModel::updateCodeContent,
                        onRunDevBot = viewModel::runCodingAssistant,
                        traderSymbols = viewModel.traderSymbols,
                        selectedSymbolIndex = selectedSymbolIndex,
                        traderAnalysisState = traderAnalysisState,
                        onSelectSymbol = viewModel::selectTraderSymbol,
                        onRunTraderAi = viewModel::runTraderAiAnalysis,
                        orders = orders,
                        adCopyState = adCopyState,
                        onGenerateAdCopy = viewModel::generateViralAdCopy,
                        onAddOrder = viewModel::addOrder,
                        onCycleOrderStatus = viewModel::cycleOrderStatus,
                        onDeleteOrder = viewModel::deleteOrder,
                        endpoints = hostEndpoints,
                        isCheckingHosts = isCheckingHosts,
                        socialPosts = socialPosts,
                        socialCaptionState = socialCaptionState,
                        onCheckAllHosts = viewModel::checkAllHosts,
                        onAddEndpoint = viewModel::addHostEndpoint,
                        onGenerateCaption = viewModel::generateSocialCaption,
                        onSchedulePost = viewModel::scheduleSocialPost,
                        onTogglePublished = viewModel::togglePostPublished,
                        onDeletePost = viewModel::deleteSocialPost,
                        defaultWsUrl = settings.wsEndpointUrl,
                        wsState = wsState,
                        wsLogs = wsLogs,
                        onConnectWs = viewModel::connectWebSocket,
                        onDisconnectWs = viewModel::disconnectWebSocket,
                        onSendWsCommand = viewModel::sendRemoteCommand,
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                }
            } else {
                if (compactDestination == CompactDestination.AGENTS) {
                    BackHandler { compactDestination = CompactDestination.STAGE }
                }

                Scaffold(
                    containerColor = NovaObsidian,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        NavigationBar(
                            containerColor = NovaNavySurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = compactDestination == CompactDestination.STAGE,
                                onClick = { compactDestination = CompactDestination.STAGE },
                                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "NOVA Stage") },
                                label = { Text("NOVA Stage") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NovaCyan,
                                    selectedTextColor = NovaCyan,
                                    indicatorColor = NovaCyanContainer,
                                    unselectedIconColor = NovaTextSecondary,
                                    unselectedTextColor = NovaTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_stage_tab")
                            )
                            NavigationBarItem(
                                selected = compactDestination == CompactDestination.AGENTS,
                                onClick = { compactDestination = CompactDestination.AGENTS },
                                icon = { Icon(Icons.Default.Build, contentDescription = "Subordinate Agents") },
                                label = { Text("Agents (5)") },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NovaCyan,
                                    selectedTextColor = NovaCyan,
                                    indicatorColor = NovaCyanContainer,
                                    unselectedIconColor = NovaTextSecondary,
                                    unselectedTextColor = NovaTextSecondary
                                ),
                                modifier = Modifier.testTag("nav_agents_tab")
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (compactDestination == CompactDestination.STAGE) {
                            NovaLeftStagePanel(
                                mood = mood,
                                motionMode = motionMode,
                                isSpeaking = isSpeaking,
                                isListening = isListening,
                                audioAmplitude = liveAmplitude,
                                settings = settings,
                                voiceProfile = voiceProfile,
                                voiceLockStatus = voiceLockStatus,
                                chatMessages = chatMessages,
                                aiUiState = aiUiState,
                                onSendPrompt = viewModel::sendChatPrompt,
                                onMicClick = { runWithMicPermission { viewModel.startVoiceListening() } },
                                onStopSpeak = viewModel::stopSpeaking,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onOpenLiveStage = { viewModel.setLiveStageOpen(true) },
                                onOpenSettings = { showSettings = true },
                                onCycleMood = viewModel::cycleMoodPreview,
                                onMotionModeChanged = viewModel::setMotionMode,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            NovaRightAgentsPanel(
                                activeTab = activeTab,
                                onSelectTab = viewModel::selectAgentTab,
                                codingLang = codingLang,
                                code = codeSnippets[codingLang].orEmpty(),
                                codingAiOutput = codingAiOutput,
                                onSelectCodingLang = viewModel::selectCodingLanguage,
                                onCodeChanged = viewModel::updateCodeContent,
                                onRunDevBot = viewModel::runCodingAssistant,
                                traderSymbols = viewModel.traderSymbols,
                                selectedSymbolIndex = selectedSymbolIndex,
                                traderAnalysisState = traderAnalysisState,
                                onSelectSymbol = viewModel::selectTraderSymbol,
                                onRunTraderAi = viewModel::runTraderAiAnalysis,
                                orders = orders,
                                adCopyState = adCopyState,
                                onGenerateAdCopy = viewModel::generateViralAdCopy,
                                onAddOrder = viewModel::addOrder,
                                onCycleOrderStatus = viewModel::cycleOrderStatus,
                                onDeleteOrder = viewModel::deleteOrder,
                                endpoints = hostEndpoints,
                                isCheckingHosts = isCheckingHosts,
                                socialPosts = socialPosts,
                                socialCaptionState = socialCaptionState,
                                onCheckAllHosts = viewModel::checkAllHosts,
                                onAddEndpoint = viewModel::addHostEndpoint,
                                onGenerateCaption = viewModel::generateSocialCaption,
                                onSchedulePost = viewModel::scheduleSocialPost,
                                onTogglePublished = viewModel::togglePostPublished,
                                onDeletePost = viewModel::deleteSocialPost,
                                defaultWsUrl = settings.wsEndpointUrl,
                                wsState = wsState,
                                wsLogs = wsLogs,
                                onConnectWs = viewModel::connectWebSocket,
                                onDisconnectWs = viewModel::disconnectWebSocket,
                                onSendWsCommand = viewModel::sendRemoteCommand,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        if (isLiveStageOpen) {
            val latestNova = chatMessages
                .lastOrNull { it.sender == MessageSender.NOVA }
                ?.text
                ?: "Ready for live command, Sir."
            LiveVoiceStageOverlay(
                mood = mood,
                motionMode = motionMode,
                isSpeaking = isSpeaking,
                isListening = isListening,
                audioAmplitude = liveAmplitude,
                language = settings.language,
                voiceLockEnabled = settings.voiceLockEnabled,
                observedPitchHz = observedPitchHz,
                liveTranscript = liveTranscript,
                latestNovaMessage = latestNova,
                onMicClick = { runWithMicPermission { viewModel.startVoiceListening() } },
                onStopSpeak = viewModel::stopSpeaking,
                onToggleLanguage = viewModel::toggleLanguage,
                onCycleMood = viewModel::cycleMoodPreview,
                onMotionModeChanged = viewModel::setMotionMode,
                onClose = { viewModel.setLiveStageOpen(false) }
            )
        }

        if (showSettings) {
            NovaSettingsDialog(
                settings = settings,
                voiceProfile = voiceProfile,
                isCalibratingVoice = isCalibrating,
                calibrationProgress = calibrationProgress,
                observedPitchHz = observedPitchHz,
                voiceLockStatus = voiceLockStatus,
                availableVoicesProvider = viewModel::getTtsVoicesForLanguage,
                onPreviewVoice = viewModel::previewTtsVoice,
                onCalibrateVoice = { runWithMicPermission { viewModel.calibrateOwnerVoice() } },
                onSaveSettings = viewModel::updateSettings,
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun NovaRightAgentsPanel(
    activeTab: AgentTab,
    onSelectTab: (AgentTab) -> Unit,
    codingLang: CodingLanguage,
    code: String,
    codingAiOutput: com.example.data.AiUiState,
    onSelectCodingLang: (CodingLanguage) -> Unit,
    onCodeChanged: (String) -> Unit,
    onRunDevBot: (String) -> Unit,
    traderSymbols: List<com.example.data.TraderSymbol>,
    selectedSymbolIndex: Int,
    traderAnalysisState: com.example.data.AiUiState,
    onSelectSymbol: (Int) -> Unit,
    onRunTraderAi: (com.example.data.TraderSymbol, Float, Float, String) -> Unit,
    orders: List<com.example.data.DropshipOrder>,
    adCopyState: com.example.data.AiUiState,
    onGenerateAdCopy: (String, String, String) -> Unit,
    onAddOrder: (String, String, Double, Double) -> Unit,
    onCycleOrderStatus: (String) -> Unit,
    onDeleteOrder: (String) -> Unit,
    endpoints: List<com.example.data.HostEndpoint>,
    isCheckingHosts: Boolean,
    socialPosts: List<com.example.data.SocialPostDraft>,
    socialCaptionState: com.example.data.AiUiState,
    onCheckAllHosts: () -> Unit,
    onAddEndpoint: (String, String, String) -> Unit,
    onGenerateCaption: (String, String) -> Unit,
    onSchedulePost: (String, String, String) -> Unit,
    onTogglePublished: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    defaultWsUrl: String,
    wsState: com.example.data.WsConnectionState,
    wsLogs: List<String>,
    onConnectWs: (String) -> Unit,
    onDisconnectWs: () -> Unit,
    onSendWsCommand: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NovaObsidian)
    ) {
        // Horizontal Subordinate Multi-Agent Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NovaNavySurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AgentTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = when (tab) {
                    AgentTab.CODING -> Icons.Default.Code
                    AgentTab.TRADER -> Icons.Default.CandlestickChart
                    AgentTab.DROPSHIP -> Icons.Default.ShoppingBag
                    AgentTab.HOSTING -> Icons.Default.Public
                    AgentTab.CONTROLLER -> Icons.Default.Computer
                }
                Surface(
                    color = if (selected) NovaCyanContainer else NovaCardSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (selected) NovaCyan else NovaBorderGlow,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectTab(tab) }
                        .testTag("agent_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) NovaCyan else NovaTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Column {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) NovaCyan else NovaTextPrimary
                            )
                            Text(
                                text = tab.agentName,
                                style = MaterialTheme.typography.labelSmall,
                                color = NovaTextSecondary
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeTab) {
                AgentTab.CODING -> CodingAgentTab(
                    selectedLanguage = codingLang,
                    code = code,
                    aiOutput = codingAiOutput,
                    onSelectLanguage = onSelectCodingLang,
                    onCodeChanged = onCodeChanged,
                    onRunDevBot = onRunDevBot
                )
                AgentTab.TRADER -> TraderAgentTab(
                    symbols = traderSymbols,
                    selectedSymbolIndex = selectedSymbolIndex,
                    analysisState = traderAnalysisState,
                    onSelectSymbol = onSelectSymbol,
                    onRunAiAnalysis = onRunTraderAi
                )
                AgentTab.DROPSHIP -> DropshipAgentTab(
                    orders = orders,
                    adCopyState = adCopyState,
                    onGenerateAdCopy = onGenerateAdCopy,
                    onAddOrder = onAddOrder,
                    onCycleOrderStatus = onCycleOrderStatus,
                    onDeleteOrder = onDeleteOrder
                )
                AgentTab.HOSTING -> HostingSocialTab(
                    endpoints = endpoints,
                    isCheckingHosts = isCheckingHosts,
                    socialPosts = socialPosts,
                    captionState = socialCaptionState,
                    onCheckAllHosts = onCheckAllHosts,
                    onAddEndpoint = onAddEndpoint,
                    onGenerateCaption = onGenerateCaption,
                    onSchedulePost = onSchedulePost,
                    onTogglePublished = onTogglePublished,
                    onDeletePost = onDeletePost
                )
                AgentTab.CONTROLLER -> ControllerAgentTab(
                    defaultWsUrl = defaultWsUrl,
                    connectionState = wsState,
                    logs = wsLogs,
                    onConnectWs = onConnectWs,
                    onDisconnectWs = onDisconnectWs,
                    onSendWsCommand = onSendWsCommand
                )
            }
        }
    }
}
