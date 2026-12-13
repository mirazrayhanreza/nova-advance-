package com.example.data

import kotlin.math.abs

data class FibLevel(val ratio: Float, val price: Float, val label: String)

data class MacdPoint(val macd: Float, val signal: Float, val histogram: Float)

data class PositionRiskResult(
    val riskAmountUsd: Double,
    val stopDistance: Double,
    val positionUnits: Double,
    val positionNotionalUsd: Double,
    val riskRewardRatio: Double,
    val potentialProfitUsd: Double
)

object TradingMarketData {

    fun getSymbols(): List<TraderSymbol> = listOf(
        TraderSymbol("BTC/USDT", "Bitcoin Perpetual", 96420f, generateCandles(92800f, 360f, 40, seed = 11)),
        TraderSymbol("ETH/USDT", "Ethereum Perpetual", 3480f, generateCandles(3290f, 24f, 40, seed = 23)),
        TraderSymbol("XAU/USD", "Gold Spot", 2745f, generateCandles(2680f, 9.5f, 40, seed = 37)),
        TraderSymbol("EUR/USD", "Euro / US Dollar", 1.0845f, generateCandles(1.0720f, 0.0024f, 40, seed = 51)),
        TraderSymbol("NVDA", "NVIDIA Corp.", 144.80f, generateCandles(134.50f, 1.85f, 40, seed = 73))
    )

    private fun generateCandles(start: Float, stepScale: Float, count: Int, seed: Int): List<MarketCandle> {
        val list = ArrayList<MarketCandle>(count)
        var price = start
        for (i in 0 until count) {
            val wave = kotlin.math.sin((i + seed) * 0.42).toFloat()
            val micro = kotlin.math.cos((i * 1.7 + seed)).toFloat() * 0.45f
            val trend = if (i > count / 2) 0.28f else 0.12f
            val delta = (wave * 0.9f + micro + trend) * stepScale
            val open = price
            val close = (open + delta).coerceAtLeast(stepScale * 2f)
            val wickUp = abs(micro) * stepScale * 0.9f + stepScale * 0.25f
            val wickDown = abs(wave) * stepScale * 0.65f + stepScale * 0.2f
            val high = maxOf(open, close) + wickUp
            val low = (minOf(open, close) - wickDown).coerceAtLeast(stepScale)
            list.add(
                MarketCandle(
                    label = "C${i + 1}",
                    open = open,
                    high = high,
                    low = low,
                    close = close
                )
            )
            price = close
        }
        return list
    }

    fun computeRsiSeries(candles: List<MarketCandle>, period: Int = 14): List<Float> {
        if (candles.size < 2) return emptyList()
        val rsiValues = MutableList(candles.size) { 50f }
        var avgGain = 0f
        var avgLoss = 0f

        for (i in 1 until candles.size) {
            val change = candles[i].close - candles[i - 1].close
            val gain = if (change > 0f) change else 0f
            val loss = if (change < 0f) -change else 0f

            if (i <= period) {
                avgGain += gain
                avgLoss += loss
                if (i == period) {
                    avgGain /= period
                    avgLoss /= period
                }
            } else {
                avgGain = ((avgGain * (period - 1)) + gain) / period
                avgLoss = ((avgLoss * (period - 1)) + loss) / period
            }

            if (i >= period) {
                rsiValues[i] = if (avgLoss == 0f) 100f else {
                    val rs = avgGain / avgLoss
                    100f - (100f / (1f + rs))
                }
            }
        }
        return rsiValues
    }

    fun computeMacdSeries(candles: List<MarketCandle>): List<MacdPoint> {
        if (candles.isEmpty()) return emptyList()
        val closes = candles.map { it.close }
        val ema12 = computeEma(closes, 12)
        val ema26 = computeEma(closes, 26)
        val macdLine = closes.indices.map { idx -> ema12[idx] - ema26[idx] }
        val signalLine = computeEma(macdLine, 9)
        return closes.indices.map { idx ->
            val m = macdLine[idx]
            val s = signalLine[idx]
            MacdPoint(macd = m, signal = s, histogram = m - s)
        }
    }

    private fun computeEma(values: List<Float>, period: Int): List<Float> {
        if (values.isEmpty()) return emptyList()
        val k = 2f / (period + 1f)
        val out = MutableList(values.size) { values.first() }
        var prev = values.first()
        for (i in 1 until values.size) {
            prev = values[i] * k + prev * (1f - k)
            out[i] = prev
        }
        return out
    }

    fun computeFibonacciLevels(candles: List<MarketCandle>): List<FibLevel> {
        if (candles.isEmpty()) return emptyList()
        val high = candles.maxOf { it.high }
        val low = candles.minOf { it.low }
        val span = (high - low).coerceAtLeast(0.0001f)
        val ratios = listOf(0f, 0.236f, 0.382f, 0.5f, 0.618f, 0.786f, 1f)
        return ratios.map { ratio ->
            val price = high - (span * ratio)
            FibLevel(ratio = ratio, price = price, label = String.format(java.util.Locale.US, "%.3f", ratio))
        }
    }

    fun calculatePositionRisk(
        accountBalance: Double,
        riskPercent: Double,
        entryPrice: Double,
        stopLoss: Double,
        takeProfit: Double
    ): PositionRiskResult {
        val safeBalance = accountBalance.coerceAtLeast(0.0)
        val safeRiskPct = riskPercent.coerceIn(0.0, 100.0)
        val riskAmount = safeBalance * (safeRiskPct / 100.0)
        val stopDist = abs(entryPrice - stopLoss).coerceAtLeast(0.00001)
        val rewardDist = abs(takeProfit - entryPrice)
        val units = riskAmount / stopDist
        val notional = units * entryPrice
        val rr = rewardDist / stopDist
        val profit = units * rewardDist
        return PositionRiskResult(
            riskAmountUsd = riskAmount,
            stopDistance = stopDist,
            positionUnits = units,
            positionNotionalUsd = notional,
            riskRewardRatio = rr,
            potentialProfitUsd = profit
        )
    }
}
