package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NovaLanguage
import com.example.data.NovaSettings
import com.example.data.TtsVoiceOption
import com.example.data.VoiceProfile
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaNavySurface
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright

@Composable
fun NovaSettingsDialog(
    settings: NovaSettings,
    voiceProfile: VoiceProfile,
    isCalibratingVoice: Boolean,
    calibrationProgress: Float,
    observedPitchHz: Float?,
    voiceLockStatus: String?,
    availableVoicesProvider: (NovaLanguage) -> List<TtsVoiceOption>,
    onPreviewVoice: (NovaLanguage, String, Float) -> Unit,
    onCalibrateVoice: () -> Unit,
    onSaveSettings: (NovaSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var workerUrl by remember(settings.workerEndpointUrl) { mutableStateOf(settings.workerEndpointUrl) }
    var wsUrl by remember(settings.wsEndpointUrl) { mutableStateOf(settings.wsEndpointUrl) }
    var apiKey by remember(settings.fallbackApiKey) { mutableStateOf(settings.fallbackApiKey) }
    var voiceLockEnabled by remember(settings.voiceLockEnabled) { mutableStateOf(settings.voiceLockEnabled) }
    var autoSpeak by remember(settings.autoSpeakEnabled) { mutableStateOf(settings.autoSpeakEnabled) }
    var language by remember(settings.language) { mutableStateOf(settings.language) }
    var preferredVoice by remember(settings.preferredVoiceName) { mutableStateOf(settings.preferredVoiceName) }
    var ttsPitch by remember(settings.ttsPitch) { mutableStateOf(settings.ttsPitch) }
    val voicesForLanguage = remember(language) { availableVoicesProvider(language) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = NovaNavySurface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("NOVA Core & Voice Lock", style = MaterialTheme.typography.titleLarge, color = NovaTextPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Settings", tint = NovaTextSecondary)
                    }
                }

                // Voice Biometric Calibration Section
                Surface(
                    color = NovaCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = NovaCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Owner Voice Biometric Lock", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                        }

                        Text(
                            text = if (voiceProfile.isCalibrated) {
                                "Calibrated Range: ${voiceProfile.minPitchHz.toInt()}–${voiceProfile.maxPitchHz.toInt()} Hz (Median ${voiceProfile.medianPitchHz.toInt()} Hz, ${voiceProfile.sampleCount} frames)"
                            } else {
                                "Not calibrated yet. Speak for 3 seconds to lock NOVA exclusively to your vocal pitch range."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceProfile.isCalibrated) NovaEmerald else NovaTextSecondary
                        )

                        if (isCalibratingVoice) {
                            LinearProgressIndicator(
                                progress = { calibrationProgress },
                                color = NovaCyan,
                                trackColor = NovaCardElevated,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Recording voiceprint... ${observedPitchHz?.let { "${it.toInt()} Hz" } ?: "Speak naturally"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = NovaCyan
                            )
                        }

                        voiceLockStatus?.let { status ->
                            Text(status, style = MaterialTheme.typography.labelSmall, color = NovaVioletBright)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enforce Owner Voice Lock", style = MaterialTheme.typography.bodyMedium, color = NovaTextPrimary)
                            Switch(
                                checked = voiceLockEnabled,
                                onCheckedChange = { voiceLockEnabled = it },
                                modifier = Modifier.testTag("settings_voice_lock_switch")
                            )
                        }

                        Button(
                            onClick = onCalibrateVoice,
                            enabled = !isCalibratingVoice,
                            colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calibrate_voice_button")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (voiceProfile.isCalibrated) "Re-Calibrate Owner Voice (3s)" else "Calibrate Owner Voice (3s)")
                        }
                    }
                }

                // Bilingual & TTS Section
                Surface(
                    color = NovaCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Bilingual Female Voice", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NovaLanguage.entries.forEach { lang ->
                                val selected = lang == language
                                Button(
                                    onClick = {
                                        if (language != lang) {
                                            language = lang
                                            preferredVoice = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selected) NovaCyan else NovaCardElevated,
                                        contentColor = if (selected) NovaObsidian else NovaTextPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(lang.displayName)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto-Speak NOVA Replies (TTS)", style = MaterialTheme.typography.bodyMedium, color = NovaTextPrimary)
                            Switch(checked = autoSpeak, onCheckedChange = { autoSpeak = it })
                        }

                        Text(
                            text = "Select Device Female Voice",
                            style = MaterialTheme.typography.labelMedium,
                            color = NovaTextSecondary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val autoSelected = preferredVoice.isBlank()
                            Surface(
                                color = if (autoSelected) NovaCyanContainer else NovaCardElevated,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .border(1.dp, if (autoSelected) NovaCyan else NovaBorderGlow, RoundedCornerShape(999.dp))
                                    .clickable { preferredVoice = "" }
                            ) {
                                Text(
                                    text = "Auto (Female)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (autoSelected) NovaCyan else NovaTextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            voicesForLanguage.forEach { voice ->
                                val isChosen = preferredVoice == voice.name
                                Surface(
                                    color = if (isChosen) NovaCyanContainer else NovaCardElevated,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(1.dp, if (isChosen) NovaCyan else NovaBorderGlow, RoundedCornerShape(999.dp))
                                        .clickable { preferredVoice = voice.name }
                                ) {
                                    Text(
                                        text = voice.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isChosen) NovaCyan else NovaTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Voice Tone / Pitch",
                                style = MaterialTheme.typography.bodySmall,
                                color = NovaTextSecondary
                            )
                            Text(
                                text = "${"%.2f".format(ttsPitch)}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = NovaCyan
                            )
                        }
                        Slider(
                            value = ttsPitch,
                            onValueChange = { ttsPitch = it },
                            valueRange = 0.85f..1.45f,
                            colors = SliderDefaults.colors(
                                thumbColor = NovaCyan,
                                activeTrackColor = NovaCyan,
                                inactiveTrackColor = NovaCardElevated
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewVoice(language, preferredVoice, ttsPitch) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp), tint = NovaCyan)
                                Spacer(Modifier.width(5.dp))
                                Text("Test Voice", color = NovaCyan, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent("com.android.settings.TTS_SETTINGS")
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = NovaTextSecondary)
                                Spacer(Modifier.width(5.dp))
                                Text("Phone TTS", color = NovaTextPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Cloudflare Worker & Bridge Endpoints
                Surface(
                    color = NovaCardSurface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NovaBorderGlow, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI Routing & Bridge Endpoints", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)
                        Text(
                            "Leave Worker URL blank to use built-in Gemini AI Logic directly (no API key needed), or enter your Cloudflare Worker /api/chat endpoint.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NovaTextSecondary
                        )
                        OutlinedTextField(
                            value = workerUrl,
                            onValueChange = { workerUrl = it },
                            label = { Text("Cloudflare Worker /api/chat URL (Optional)") },
                            placeholder = { Text("https://nova-worker.example.workers.dev/api/chat", color = NovaTextMuted) },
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
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("Gemini API Key / Worker Auth (Optional)") },
                            visualTransformation = PasswordVisualTransformation(),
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
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = wsUrl,
                            onValueChange = { wsUrl = it },
                            label = { Text("Default WebSocket Bridge URL") },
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Button(
                    onClick = {
                        onSaveSettings(
                            settings.copy(
                                workerEndpointUrl = workerUrl,
                                wsEndpointUrl = wsUrl.ifBlank { "ws://localhost:8765" },
                                fallbackApiKey = apiKey,
                                voiceLockEnabled = voiceLockEnabled,
                                autoSpeakEnabled = autoSpeak,
                                language = language,
                                preferredVoiceName = preferredVoice,
                                ttsPitch = ttsPitch
                            )
                        )
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NovaVioletBright, contentColor = NovaObsidian),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_settings_button")
                ) {
                    Text("Save Configuration")
                }
            }
        }
    }
}
