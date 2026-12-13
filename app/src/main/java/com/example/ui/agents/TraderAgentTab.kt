package com.example.ui.agents

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AiUiState
import com.example.data.FibLevel
import com.example.data.MacdPoint
import com.example.data.MarketCandle
import com.example.data.TraderSymbol
import com.example.data.TradingMarketData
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
import java.util.Locale
import kotlin.math.abs

@Composable
fun TraderAgentTab(
    symbols: List<TraderSymbol>,
    selectedSymbolIndex: Int,
    analysisState: AiUiState,
    onSelectSymbol: (Int) -> Unit,
    onRunAiAnalysis: (TraderSymbol, Float, Float, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSymbol = symbols[selectedSymbolIndex]
    val candles = activeSymbol.candles
    val rsiSeries = remember(activeSymbol) { TradingMarketData.computeRsiSeries(candles) }
    val macdSeries = remember(activeSymbol) { TradingMarketData.computeMacdSeries(candles) }
    val fibLevels = remember(activeSymbol) { TradingMarketData.computeFibonacciLevels(candles) }

    var showFib by rememberSaveable { mutableStateOf(true) }
    var showRsi by rememberSaveable { mutableStateOf(true) }
    var showMacd by rememberSaveable { mutableStateOf(true) }

    val latestClose = candles.last().close
    var balanceText by rememberSaveable { mutableStateOf("10000") }
    var riskPctText by rememberSaveable { mutableStateOf("1.5") }
    var entryText by rememberSaveable { mutableStateOf(formatPrice(latestClose)) }
    var slText by rememberSaveable { mutableStateOf(formatPrice(latestClose * 0.985f)) }
    var tpText by rememberSaveable { mutableStateOf(formatPrice(latestClose * 1.035f)) }

    LaunchedEffect(selectedSymbolIndex) {
        val c = symbols[selectedSymbolIndex].candles.last().close
        entryText = formatPrice(c)
        slText = formatPrice(c * 0.985f)
        tpText = formatPrice(c * 1.035f)
    }

    val riskResult = remember(balanceText, riskPctText, entryText, slText, tpText) {
        TradingMarketData.calculatePositionRisk(
            accountBalance = balanceText.toDoubleOrNull() ?: 10000.0,
            riskPercent = riskPctText.toDoubleOrNull() ?: 1.0,
            entryPrice = entryText.toDoubleOrNull() ?: latestClose.toDouble(),
            stopLoss = slText.toDoubleOrNull() ?: (latestClose * 0.985),
            takeProfit = tpText.toDoubleOrNull() ?: (latestClose * 1.035)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Symbol Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            symbols.forEachIndexed { idx, sym ->
                val selected = idx == selectedSymbolIndex
                Surface(
                    color = if (selected) NovaCyanContainer else NovaCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, if (selected) NovaCyan else NovaBorderGlow, RoundedCornerShape(12.dp))
                        .clickable { onSelectSymbol(idx) }
                        .testTag("trader_symbol_${sym.symbol}")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(sym.symbol, style = MaterialTheme.typography.labelLarge, color = if (selected) NovaCyan else NovaTextPrimary)
                        Text(formatPrice(sym.candles.last().close), style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
                    }
                }
            }
        }

        // Overlay Toggle Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("Fibonacci", showFib) { showFib = !showFib },
                Triple("RSI (14)", showRsi) { showRsi = !showRsi },
                Triple("MACD", showMacd) { showMacd = !showMacd }
            ).forEach { (label, active, onClick) ->
                FilterChip(
                    selected = active,
                    onClick = onClick,
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NovaCyanContainer,
                        selectedLabelColor = NovaCyan
                    )
                )
            }
        }

        // Chart Canvas Card
        Surface(
            color = NovaObsidian,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${activeSymbol.symbol} • ${formatPrice(latestClose)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = NovaTextPrimary
                    )
                    Text(
                        text = "RSI ${String.format(Locale.US, "%.1f", rsiSeries.lastOrNull() ?: 50f)} | MACD ${String.format(Locale.US, "%.2f", macdSeries.lastOrNull()?.macd ?: 0f)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NovaCyan
                    )
                }
                Spacer(Modifier.height(10.dp))
                ProTraderChartCanvas(
                    candles = candles,
                    fibLevels = fibLevels,
                    rsiSeries = rsiSeries,
                    macdSeries = macdSeries,
                    showFib = showFib,
                    showRsi = showRsi,
                    showMacd = showMacd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                )
            }
        }

        // Position Size & Risk Calculator
        Surface(
            color = NovaCardSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NovaBorderGlow, RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Position Size & Risk Calculator", style = MaterialTheme.typography.titleMedium, color = NovaTextPrimary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TraderNumberField("Balance ($)", balanceText, { balanceText = it }, Modifier.weight(1f))
                    TraderNumberField("Risk (%)", riskPctText, { riskPctText = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TraderNumberField("Entry", entryText, { entryText = it }, Modifier.weight(1f))
                    TraderNumberField("Stop Loss", slText, { slText = it }, Modifier.weight(1f))
                    TraderNumberField("Take Profit", tpText, { tpText = it }, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NovaCardElevated)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricItem("Units", String.format(Locale.US, "%.4f", riskResult.positionUnits), NovaCyan)
                    MetricItem("Risk $", String.format(Locale.US, "$%.2f", riskResult.riskAmountUsd), NovaCrimson)
                    MetricItem("R : R", String.format(Locale.US, "1 : %.2f", riskResult.riskRewardRatio), NovaEmerald)
                    MetricItem("Target $", String.format(Locale.US, "$%.2f", riskResult.potentialProfitUsd), NovaAmber)
                }
            }
        }

        // QuantAlpha AI Market Analysis
        Button(
            onClick = {
                val summary = "Entry=$entryText, SL=$slText, TP=$tpText, Risk=${riskPctText}%, R:R=1:${String.format(Locale.US, "%.2f", riskResult.riskRewardRatio)}"
                onRunAiAnalysis(
                    activeSymbol,
                    rsiSeries.lastOrNull() ?: 50f,
                    macdSeries.lastOrNull()?.macd ?: 0f,
                    summary
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = NovaCyan, contentColor = NovaObsidian),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("trader_ai_analysis_button")
        ) {
            Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Run QuantAlpha AI Analysis")
        }

        if (analysisState !is AiUiState.Idle) {
            Surface(
                color = NovaCardSurface,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, NovaBorderGlow, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("QUANTALPHA BRIEF", style = MaterialTheme.typography.labelMedium, color = NovaVioletBright)
                    Spacer(Modifier.height(6.dp))
                    when (analysisState) {
                        is AiUiState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NovaCyan, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Calculating institutional market structure...", style = MaterialTheme.typography.bodySmall, color = NovaCyan)
                        }
                        is AiUiState.Streaming -> Text(analysisState.text, style = MaterialTheme.typography.bodyMedium, color = NovaTextPrimary)
                        is AiUiState.Success -> Text(analysisState.text, style = MaterialTheme.typography.bodyMedium, color = NovaTextPrimary)
                        is AiUiState.Error -> Text(analysisState.message, style = MaterialTheme.typography.bodySmall, color = NovaCrimson)
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ProTraderChartCanvas(
    candles: List<MarketCandle>,
    fibLevels: List<FibLevel>,
    rsiSeries: List<Float>,
    macdSeries: List<MacdPoint>,
    showFib: Boolean,
    showRsi: Boolean,
    showMacd: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (candles.isEmpty()) return@Canvas
        val totalH = size.height
        val totalW = size.width

        val subPanels = (if (showRsi) 1 else 0) + (if (showMacd) 1 else 0)
        val priceHeight = when (subPanels) {
            2 -> totalH * 0.56f
            1 -> totalH * 0.72f
            else -> totalH
        }
        val subPanelHeight = if (subPanels > 0) (totalH - priceHeight - 12f * subPanels) / subPanels else 0f

        val maxHigh = candles.maxOf { it.high }
        val minLow = candles.minOf { it.low }
        val span = (maxHigh - minLow).coerceAtLeast(0.0001f)

        fun yForPrice(p: Float): Float = priceHeight - ((p - minLow) / span) * (priceHeight * 0.9f) - priceHeight * 0.05f

        // Fibonacci Retracement dashed overlays
        if (showFib) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            fibLevels.forEachIndexed { idx, fib ->
                val y = yForPrice(fib.price)
                val color = if (idx == 3 || idx == 4) NovaAmber.copy(alpha = 0.7f) else NovaVioletBright.copy(alpha = 0.45f)
                drawLine(
                    color = color,
                    start = Offset(0f, y),
                    end = Offset(totalW, y),
                    strokeWidth = 1.5f,
                    pathEffect = dash
                )
            }
        }

        // Candlesticks
        val stepW = totalW / candles.size.toFloat()
        val bodyW = (stepW * 0.62f).coerceAtLeast(3f)
        candles.forEachIndexed { idx, c ->
            val cx = idx * stepW + stepW * 0.5f
            val bullish = c.close >= c.open
            val color = if (bullish) NovaEmerald else NovaCrimson
            drawLine(
                color = color,
                start = Offset(cx, yForPrice(c.high)),
                end = Offset(cx, yForPrice(c.low)),
                strokeWidth = 2f
            )
            val topY = yForPrice(maxOf(c.open, c.close))
            val botY = yForPrice(minOf(c.open, c.close))
            drawRect(
                color = color,
                topLeft = Offset(cx - bodyW * 0.5f, topY),
                size = Size(bodyW, (botY - topY).coerceAtLeast(2.5f))
            )
        }

        var nextPanelTop = priceHeight + 12f

        // RSI Sub-Panel
        if (showRsi && rsiSeries.isNotEmpty()) {
            val top = nextPanelTop
            drawLine(NovaBorderGlow, Offset(0f, top), Offset(totalW, top), strokeWidth = 1f)
            val y70 = top + subPanelHeight * 0.3f
            val y30 = top + subPanelHeight * 0.7f
            drawLine(NovaCrimson.copy(alpha = 0.35f), Offset(0f, y70), Offset(totalW, y70), strokeWidth = 1f)
            drawLine(NovaEmerald.copy(alpha = 0.35f), Offset(0f, y30), Offset(totalW, y30), strokeWidth = 1f)

            val path = Path()
            rsiSeries.forEachIndexed { idx, rsi ->
                val x = idx * stepW + stepW * 0.5f
                val y = top + subPanelHeight - (rsi / 100f) * subPanelHeight
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = NovaCyan, style = Stroke(width = 2.4f))
            nextPanelTop += subPanelHeight + 12f
        }

        // MACD Sub-Panel
        if (showMacd && macdSeries.isNotEmpty()) {
            val top = nextPanelTop
            val midY = top + subPanelHeight * 0.5f
            drawLine(NovaBorderGlow, Offset(0f, midY), Offset(totalW, midY), strokeWidth = 1f)
            val maxAbs = macdSeries.maxOf { maxOf(abs(it.macd), abs(it.histogram), 0.0001f) }
            val scale = (subPanelHeight * 0.45f) / maxAbs

            val macdPath = Path()
            val sigPath = Path()
            macdSeries.forEachIndexed { idx, pt ->
                val x = idx * stepW + stepW * 0.5f
                val hBar = pt.histogram * scale
                drawRect(
                    color = (if (pt.histogram >= 0f) NovaEmerald else NovaCrimson).copy(alpha = 0.65f),
                    topLeft = Offset(x - bodyW * 0.4f, if (hBar >= 0f) midY - hBar else midY),
                    size = Size(bodyW * 0.8f, abs(hBar).coerceAtLeast(1.5f))
                )
                val my = midY - pt.macd * scale
                val sy = midY - pt.signal * scale
                if (idx == 0) {
                    macdPath.moveTo(x, my)
                    sigPath.moveTo(x, sy)
                } else {
                    macdPath.lineTo(x, my)
                    sigPath.lineTo(x, sy)
                }
            }
            drawPath(macdPath, color = NovaCyan, style = Stroke(width = 2f))
            drawPath(sigPath, color = NovaAmber, style = Stroke(width = 1.8f))
        }
    }
}

@Composable
private fun TraderNumberField(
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
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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

@Composable
private fun MetricItem(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NovaTextSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

private fun formatPrice(price: Float): String = when {
    price >= 1000f -> String.format(Locale.US, "%.1f", price)
    price >= 10f -> String.format(Locale.US, "%.2f", price)
    else -> String.format(Locale.US, "%.4f", price)
}
