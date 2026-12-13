package com.example.ui.agents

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiUiState
import com.example.data.HostEndpoint
import com.example.data.SocialPostDraft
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
fun HostingSocialTab(
    endpoints: List<HostEndpoint>,
    isCheckingHosts: Boolean,
    socialPosts: List<SocialPostDraft>,
    captionState: AiUiState,
    onCheckAllHosts: () -> Unit,
    onAddEndpoint: (String, String, String) -> Unit,
    onGenerateCaption: (String, String) -> Unit,
    onSchedulePost: (String, String, String) -> Unit,
    onTogglePublished: (String) -> Unit,
    onDeletePost: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var newHostName by rememberSaveable { mutableStateOf("") }
    var newHostUrl by rememberSaveable { mutableStateOf("") }
    var newProvider by rememberSaveable { mutableStateOf("Cloudflare") }

    val platforms = listOf("X / Twitter", "Instagram", "LinkedIn", "Facebook")
    var selectedPlatform by rememberSaveable { mutableStateOf(platforms.first()) }
    var topicInput by rememberSaveable { mutableStateOf("") }
    var captionInput by rememberSaveable { mutableStateOf("") }
    var scheduleTime by rememberSaveable { mutableStateOf("Today 19:30") }

    LaunchedEffect(captionState) {
        if (captionState is AiUiState.Success) {
            captionInput = captionState.text
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Cloudflare / cPanel Live Status Monitor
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
                    Column {
                        Text("Cloudflare & cPanel Monitor", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                        Text("Live HTTP/TLS latency probes", style = MaterialTheme.typography.bodySmall, color = NovaTextSecondary)
                    }
                    OutlinedButton(
                        onClick = onCheckAllHosts,
                        enabled = !isCheckingHosts,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hosting_ping_all_button")
                    ) {
                        if (isCheckingHosts) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NovaCyan, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Ping All", color = NovaCyan)
                    }
                }

                endpoints.forEach { ep ->
                    val statusColor = when (ep.isOnline) {
                        true -> NovaEmerald
                        false -> NovaCrimson
                        null -> NovaAmber
                    }
                    Surface(
                        color = NovaCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("${ep.name} (${ep.provider})", style = MaterialTheme.typography.titleSmall, color = NovaTextPrimary)
                                    Text(ep.url, style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = when (ep.isOnline) {
                                        true -> "HTTP ${ep.statusCode ?: 200}"
                                        false -> if (ep.statusCode != null) "HTTP ${ep.statusCode}" else "OFFLINE"
                                        null -> "UNCHECKED"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor
                                )
                                Text(
                                    text = ep.latencyMs?.let { "${it} ms • ${ep.lastChecked}" } ?: ep.lastChecked,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NovaTextMuted
                                )
                            }
                        }
                    }
                }

                // Add custom monitor
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HostingField("Label", newHostName, { newHostName = it }, Modifier.weight(0.9f))
                    HostingField("https://domain.com", newHostUrl, { newHostUrl = it }, Modifier.weight(1.3f))
                    Button(
                        onClick = {
                            onAddEndpoint(newHostName, newHostUrl, newProvider)
                            newHostName = ""
                            newHostUrl = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Host", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 2. Social Post & Caption Scheduler
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Social Post & Caption Scheduler", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    platforms.forEach { p ->
                        val selected = p == selectedPlatform
                        Surface(
                            color = if (selected) NovaCyanContainer else NovaCardElevated,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .border(1.dp, if (selected) NovaCyan else NovaBorderGlow, RoundedCornerShape(999.dp))
                                .clickable { selectedPlatform = p }
                        ) {
                            Text(
                                text = p,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) NovaCyan else NovaTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HostingField("Topic for CloudOps AI", topicInput, { topicInput = it }, Modifier.weight(1f))
                    Button(
                        onClick = { onGenerateCaption(topicInput, selectedPlatform) },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaVioletBright, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Write")
                    }
                }

                if (captionState is AiUiState.Loading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), color = NovaCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("CloudOps drafting post...", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                    }
                } else if (captionState is AiUiState.Error) {
                    Text(captionState.message, style = MaterialTheme.typography.bodySmall, color = NovaCrimson)
                }

                OutlinedTextField(
                    value = captionInput,
                    onValueChange = { captionInput = it },
                    label = { Text("Caption & Hashtags") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NovaCyan,
                        unfocusedBorderColor = NovaBorderGlow,
                        focusedContainerColor = NovaObsidian,
                        unfocusedContainerColor = NovaObsidian,
                        focusedTextColor = NovaTextPrimary,
                        unfocusedTextColor = NovaTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    HostingField("Schedule Time", scheduleTime, { scheduleTime = it }, Modifier.weight(1f))
                    Button(
                        onClick = {
                            onSchedulePost(selectedPlatform, captionInput, scheduleTime)
                            captionInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("schedule_social_post_button")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Queue")
                    }
                }

                socialPosts.forEach { post ->
                    Surface(
                        color = NovaCardElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${post.platform} • ${post.scheduledTime}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NovaCyan
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(post.caption, style = MaterialTheme.typography.bodySmall, color = NovaTextPrimary)
                            }
                            Surface(
                                color = if (post.isPublished) NovaEmerald.copy(alpha = 0.16f) else NovaAmber.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onTogglePublished(post.id) }
                            ) {
                                Text(
                                    text = if (post.isPublished) "Published" else "Queued",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (post.isPublished) NovaEmerald else NovaAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            IconButton(onClick = { onDeletePost(post.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Post", tint = NovaTextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NovaCyan,
            unfocusedBorderColor = NovaBorderGlow,
            focusedContainerColor = NovaObsidian,
            unfocusedContainerColor = NovaObsidian,
            focusedTextColor = NovaTextPrimary,
            unfocusedTextColor = NovaTextPrimary,
            focusedLabelColor = NovaCyan,
            unfocusedLabelColor = NovaTextMuted
        ),
        modifier = modifier
    )
}
