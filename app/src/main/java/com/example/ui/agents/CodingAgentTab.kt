package com.example.ui.agents

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.AiUiState
import com.example.data.CodingLanguage
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NovaBorderGlow
import com.example.ui.theme.NovaCardElevated
import com.example.ui.theme.NovaCardSurface
import com.example.ui.theme.NovaCrimson
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaCyanContainer
import com.example.ui.theme.NovaObsidian
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaTextPrimary
import com.example.ui.theme.NovaTextSecondary
import com.example.ui.theme.NovaVioletBright

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CodingAgentTab(
    selectedLanguage: CodingLanguage,
    code: String,
    aiOutput: AiUiState,
    onSelectLanguage: (CodingLanguage) -> Unit,
    onCodeChanged: (String) -> Unit,
    onRunDevBot: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var devPrompt by rememberSaveable { mutableStateOf("") }
    var renderedHtml by remember(selectedLanguage) { mutableStateOf(code) }
    var showPreviewOnCompact by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Language Selector + Run/Preview Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CodingLanguage.entries.forEach { lang ->
                    val selected = lang == selectedLanguage
                    Surface(
                        color = if (selected) NovaCyanContainer else NovaCardSurface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                1.dp,
                                if (selected) NovaCyan else NovaBorderGlow,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectLanguage(lang) }
                            .testTag("coding_lang_${lang.extension}")
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) NovaCyan else NovaTextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (selectedLanguage == CodingLanguage.HTML_JS) {
                        renderedHtml = code
                        showPreviewOnCompact = true
                    } else {
                        onRunDevBot("Simulate execution and check for bugs in this ${selectedLanguage.label} code.")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NovaCyan,
                    contentColor = NovaObsidian
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("coding_run_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (selectedLanguage == CodingLanguage.HTML_JS) "Run Preview" else "Run AI Check")
            }
        }

        // DevBot AI Instruction Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = devPrompt,
                onValueChange = { devPrompt = it },
                placeholder = { Text("Ask DevBot to build, refactor, or debug...", color = NovaTextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NovaVioletBright,
                    unfocusedBorderColor = NovaBorderGlow,
                    focusedContainerColor = NovaCardSurface,
                    unfocusedContainerColor = NovaCardSurface,
                    focusedTextColor = NovaTextPrimary,
                    unfocusedTextColor = NovaTextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    if (devPrompt.isNotBlank()) {
                        onRunDevBot(devPrompt)
                        devPrompt = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NovaVioletBright,
                    contentColor = NovaObsidian
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("DevBot")
            }
        }

        // Split-Screen or Compact Toggle Editor + Live Preview
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWide = maxWidth >= 560.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CodeEditorPane(
                        code = code,
                        onCodeChanged = onCodeChanged,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    PreviewOrOutputPane(
                        selectedLanguage = selectedLanguage,
                        htmlToRender = renderedHtml,
                        aiOutput = aiOutput,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (!showPreviewOnCompact) NovaCyanContainer else NovaCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, NovaBorderGlow, RoundedCornerShape(10.dp))
                                .clickable { showPreviewOnCompact = false }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Editor", style = MaterialTheme.typography.labelLarge, color = NovaTextPrimary)
                            }
                        }
                        Surface(
                            color = if (showPreviewOnCompact) NovaCyanContainer else NovaCardSurface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, NovaBorderGlow, RoundedCornerShape(10.dp))
                                .clickable {
                                    if (selectedLanguage == CodingLanguage.HTML_JS) renderedHtml = code
                                    showPreviewOnCompact = true
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, tint = NovaCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Live Preview", style = MaterialTheme.typography.labelLarge, color = NovaTextPrimary)
                            }
                        }
                    }

                    if (!showPreviewOnCompact) {
                        CodeEditorPane(
                            code = code,
                            onCodeChanged = onCodeChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        PreviewOrOutputPane(
                            selectedLanguage = selectedLanguage,
                            htmlToRender = renderedHtml,
                            aiOutput = aiOutput,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeEditorPane(
    code: String,
    onCodeChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = code,
        onValueChange = onCodeChanged,
        textStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = NovaTextPrimary
        ),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NovaCyan,
            unfocusedBorderColor = NovaBorderGlow,
            focusedContainerColor = NovaObsidian,
            unfocusedContainerColor = NovaObsidian
        ),
        modifier = modifier.testTag("coding_editor_field")
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewOrOutputPane(
    selectedLanguage: CodingLanguage,
    htmlToRender: String,
    aiOutput: AiUiState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(NovaCardSurface)
            .border(1.dp, NovaBorderGlow, RoundedCornerShape(16.dp))
    ) {
        if (selectedLanguage == CodingLanguage.HTML_JS) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = WebViewClient()
                        loadDataWithBaseURL(null, htmlToRender, "text/html", "UTF-8", null)
                    }
                },
                update = { webView ->
                    if (webView.tag != htmlToRender) {
                        webView.tag = htmlToRender
                        webView.loadDataWithBaseURL(null, htmlToRender, "text/html", "UTF-8", null)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                Text(
                    text = "DEVBOT CONSOLE (${selectedLanguage.label})",
                    style = MaterialTheme.typography.labelMedium,
                    color = NovaCyan
                )
                Spacer(Modifier.height(10.dp))
                when (aiOutput) {
                    is AiUiState.Idle -> Text(
                        text = "Tap 'Run AI Check' or ask DevBot above to simulate execution, inspect logic, or refactor your ${selectedLanguage.label} code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NovaTextSecondary
                    )
                    is AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = NovaCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("DevBot compiling analysis...", style = MaterialTheme.typography.bodyMedium, color = NovaCyan)
                    }
                    is AiUiState.Streaming -> Text(
                        text = aiOutput.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = NovaTextPrimary
                    )
                    is AiUiState.Success -> Text(
                        text = aiOutput.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = NovaTextPrimary
                    )
                    is AiUiState.Error -> Surface(
                        color = NovaCrimson.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiOutput.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = NovaCrimson,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}
