package com.example.ui.agents

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.data.WsConnectionState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCrimson
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright

@Composable
fun ControllerAgentTab(
    defaultWsUrl: String,
    connectionState: WsConnectionState,
    logs: List<String>,
    onConnectWs: (String) -> Unit,
    onDisconnectWs: () -> Unit,
    onSendWsCommand: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedEngine by rememberSaveable { mutableStateOf("Google") }

    var wsUrl by rememberSaveable(defaultWsUrl) { mutableStateOf(defaultWsUrl) }
    var customPayload by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Direct Web Search & Phone Intent Launcher
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Direct Web Search & Device Launcher", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Google", "YouTube", "GitHub", "DuckDuckGo").forEach { engine ->
                        val selected = engine == selectedEngine
                        Surface(
                            color = if (selected) NovaCyanContainer else NovaCardElevated,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .border(1.dp, if (selected) NovaCyan else NovaBorderGlow, RoundedCornerShape(999.dp))
                                .clickable { selectedEngine = engine }
                        ) {
                            Text(
                                text = engine,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) NovaCyan else NovaTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search query or URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaCyan,
                            unfocusedBorderColor = NovaBorderGlow,
                            focusedContainerColor = NovaObsidian,
                            unfocusedContainerColor = NovaObsidian,
                            focusedTextColor = NovaTextPrimary,
                            unfocusedTextColor = NovaTextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val q = searchQuery.trim()
                            if (q.isNotEmpty()) {
                                val targetUrl = if (q.startsWith("http://") || q.startsWith("https://")) {
                                    q
                                } else {
                                    val encoded = Uri.encode(q)
                                    when (selectedEngine) {
                                        "YouTube" -> "https://www.youtube.com/results?search_query=$encoded"
                                        "GitHub" -> "https://github.com/search?q=$encoded"
                                        "DuckDuckGo" -> "https://duckduckgo.com/?q=$encoded"
                                        else -> "https://www.google.com/search?q=$encoded"
                                    }
                                }
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("launch_browser_search_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Go")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Phone Settings", color = NovaTextPrimary)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL)) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Phone Dialer", color = NovaTextPrimary)
                    }
                }
            }
        }

        // 2. WebSocket System Bridge (ws://localhost:8765)
        val statusColor = when (connectionState) {
            WsConnectionState.CONNECTED -> NovaEmerald
            WsConnectionState.CONNECTING -> NovaAmber
            WsConnectionState.ERROR -> NovaCrimson
            WsConnectionState.DISCONNECTED -> NovaTextMuted
        }

        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PC / Local Bridge (SysLink WS)", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(connectionState.label, style = MaterialTheme.typography.labelMedium, color = statusColor)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wsUrl,
                        onValueChange = { wsUrl = it },
                        label = { Text("WebSocket Endpoint") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaCyan,
                            unfocusedBorderColor = NovaBorderGlow,
                            focusedContainerColor = NovaObsidian,
                            unfocusedContainerColor = NovaObsidian,
                            focusedTextColor = NovaTextPrimary,
                            unfocusedTextColor = NovaTextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (connectionState == WsConnectionState.CONNECTED) {
                                onDisconnectWs()
                            } else {
                                onConnectWs(wsUrl)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (connectionState == WsConnectionState.CONNECTED) NovaCrimson else NovaCyan,
                            contentColor = NovaObsidian
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("ws_connect_toggle_button")
                    ) {
                        Icon(Icons.Default.Cable, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (connectionState == WsConnectionState.CONNECTED) "Stop" else "Connect")
                    }
                }

                // Quick System Command Matrix
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickCommandChip(
                        icon = Icons.Default.Apps,
                        label = "Open App",
                        onClick = { onSendWsCommand("open_app", customPayload.ifBlank { "chrome" }) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickCommandChip(
                        icon = Icons.Default.Keyboard,
                        label = "Type Text",
                        onClick = { onSendWsCommand("type_text", customPayload.ifBlank { "Hello from NOVA!" }) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickCommandChip(
                        icon = Icons.Default.Memory,
                        label = "Sys Stats",
                        onClick = { onSendWsCommand("system_stats", "") },
                        modifier = Modifier.weight(1f)
                    )
                    QuickCommandChip(
                        icon = Icons.Default.ViewInAr,
                        label = "3D Studio",
                        onClick = {
                            if (connectionState == WsConnectionState.CONNECTED) {
                                onSendWsCommand("launch_3d_studio", "")
                            } else {
                                val host = runCatching { Uri.parse(wsUrl).host }.getOrNull().orEmpty().ifBlank { "localhost" }
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$host:8766")))
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customPayload,
                        onValueChange = { customPayload = it },
                        label = { Text("App name / text / command payload") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NovaVioletBright,
                            unfocusedBorderColor = NovaBorderGlow,
                            focusedContainerColor = NovaObsidian,
                            unfocusedContainerColor = NovaObsidian,
                            focusedTextColor = NovaTextPrimary,
                            unfocusedTextColor = NovaTextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (customPayload.isNotBlank()) {
                                onSendWsCommand("custom_exec", customPayload)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaVioletBright, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send")
                    }
                }

                // Live WebSocket Console Log
                Surface(
                    color = NovaObsidian,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(12.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("SYSLINK BRIDGE LOG", style = MaterialTheme.typography.labelSmall, color = NovaCyan)
                        logs.takeLast(8).forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = NovaTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Windows PC Bridge Export (.py -> .exe)
        val pcBridgeScript = remember {
            runCatching {
                context.assets.open("nova_pc_bridge.py").bufferedReader().use { it.readText() }
            }.getOrDefault("")
        }
        var copiedBanner by remember { mutableStateOf(false) }

        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Windows PC Bridge (.py / .exe 3D Studio)", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                Text(
                    text = "Run nova_pc_bridge.py or NOVA_PC_Bridge.exe on Windows to launch the 3D Isometric Studio (port 8766) and Android WebSocket Bridge (port 8765):",
                    style = MaterialTheme.typography.bodySmall,
                    color = NovaTextSecondary
                )
                Surface(
                    color = NovaObsidian,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = "pip install websockets pyautogui psutil pyinstaller\npyinstaller --onefile --name NOVA_PC_Bridge nova_pc_bridge.py",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = NovaCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (pcBridgeScript.isNotEmpty()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("nova_pc_bridge.py", pcBridgeScript))
                                copiedBanner = true
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("copy_pc_bridge_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (copiedBanner) "Copied!" else "Copy .py", color = NovaTextPrimary)
                    }
                    Button(
                        onClick = {
                            if (pcBridgeScript.isNotEmpty()) {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "nova_pc_bridge.py")
                                    putExtra(Intent.EXTRA_TEXT, pcBridgeScript)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Send PC Bridge Script"))
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_pc_bridge_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share to PC")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NovaCardElevated,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, NovaBorderGlow, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = NovaTextPrimary)
        }
    }
}
