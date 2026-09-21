package com.manutsosi.v2.discovery

import com.manutsosi.v2.model.Timeframe
import kotlin.math.abs
import kotlin.math.max

/**
 * Discovery-only closed-bar representation.
 *
 * P3C intentionally keeps transport models out of Discovery. A later adapter may map
 * Binance/local closed candles into this type. Open/in-progress bars are rejected.
 */
data class DiscoveryBar(
    val openTimeMs: Long,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val isClosed: Boolean = true
) {
    init {
        require(openTimeMs >= 0)
        require(high > 0.0 && low > 0.0 && close > 0.0)
        require(high >= low)
        require(close in low..high)
        require(volume >= 0.0)
        require(isClosed) { "PatternDetector accepts closed bars only" }
    }
}

data class PatternDetectorPolicy(
    val version: String = "P3C_PATTERN_V1_HEURISTIC",
    val pivotRadius: Int = 2,
    val levelTolerancePct: Double = 0.006,
    val minPivotSeparationBars: Int = 3,
    val breakoutBufferPct: Double = 0.001,
    val historyBars: Int = 120
) {
    init {
        require(version.isNotBlank())
        require(pivotRadius >= 1)
        require(levelTolerancePct > 0.0)
        require(minPivotSeparationBars >= 1)
        require(breakoutBufferPct >= 0.0)
        require(historyBars >= pivotRadius * 2 + 5)
    }
}

private data class Pivot(val index: Int, val price: Double)

object PatternDetectorV1 {

    fun detect(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy = PatternDetectorPolicy()
    ): List<PatternCandidate> {
        require(symbol.isNotBlank())
        require(detectedAtMs >= 0)
        if (bars.size < policy.pivotRadius * 2 + 5) return emptyList()

        val bounded = bars.takeLast(policy.historyBars)
        val offset = bars.size - bounded.size
        val highs = swingHighs(bounded, policy).map { it.copy(index = it.index + offset) }
        val lows = swingLows(bounded, policy).map { it.copy(index = it.index + offset) }
        val out = mutableListOf<PatternCandidate>()

        detectDoubleTop(symbol, timeframe, bars, highs, lows, detectedAtMs, policy)?.let(out::add)
        detectDoubleBottom(symbol, timeframe, bars, highs, lows, detectedAtMs, policy)?.let(out::add)
        detectAscendingTriangle(symbol, timeframe, bars, highs, lows, detectedAtMs, policy)?.let(out::add)
        detectDescendingTriangle(symbol, timeframe, bars, highs, lows, detectedAtMs, policy)?.let(out::add)
        detectRectangle(symbol, timeframe, bars, highs, lows, detectedAtMs, policy)?.let(out::add)

        return out.distinctBy { it.pattern }
    }

    private fun swingHighs(
        bars: List<DiscoveryBar>,
        policy: PatternDetectorPolicy
    ): List<Pivot> {
        val r = policy.pivotRadius
        if (bars.size < r * 2 + 1) return emptyList()
        val out = mutableListOf<Pivot>()
        for (i in r until bars.size - r) {
            val value = bars[i].high
            val window = (i - r..i + r).filter { it != i }
            if (window.all { bars[it].high < value }) out += Pivot(i, value)
        }
        return out
    }

    private fun swingLows(
        bars: List<DiscoveryBar>,
        policy: PatternDetectorPolicy
    ): List<Pivot> {
        val r = policy.pivotRadius
        if (bars.size < r * 2 + 1) return emptyList()
        val out = mutableListOf<Pivot>()
        for (i in r until bars.size - r) {
            val value = bars[i].low
            val window = (i - r..i + r).filter { it != i }
            if (window.all { bars[it].low > value }) out += Pivot(i, value)
        }
        return out
    }

    private fun relativeDistance(a: Double, b: Double): Double {
        val scale = max(max(abs(a), abs(b)), 1e-12)
        return abs(a - b) / scale
    }

    private fun nearLevel(values: List<Double>, tolerance: Double): Boolean {
        if (values.size < 2) return false
        val avg = values.average()
        return values.all { relativeDistance(it, avg) <= tolerance }
    }

    private fun pairConfidence(a: Double, b: Double, tolerance: Double): Double {
        val distance = relativeDistance(a, b)
        return (1.0 - (distance / tolerance).coerceIn(0.0, 1.0)) * 0.35 + 0.6
    }

    private fun detectDoubleTop(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        highs: List<Pivot>,
        lows: List<Pivot>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy
    ): PatternCandidate? {
        if (highs.size < 2) return null
        val pairs = highs.zipWithNext()
            .filter { (a, b) ->
                b.index - a.index >= policy.minPivotSeparationBars &&
                    relativeDistance(a.price, b.price) <= policy.levelTolerancePct
            }
        val (a, b) = pairs.lastOrNull() ?: return null
        val neckline = lows
            .filter { it.index in (a.index + 1) until b.index }
            .minByOrNull { it.price }
            ?: return null

        val current = bars.last()
        val breakLevel = neckline.price * (1.0 - policy.breakoutBufferPct)
        return PatternCandidate(
            symbol = symbol,
            timeframe = timeframe,
            pattern = PatternType.DOUBLE_TOP,
            family = PatternFamily.REVERSAL,
            bias = DiscoveryBias.BEARISH,
            confidence = pairConfidence(a.price, b.price, policy.levelTolerancePct),
            patternStartMs = bars[a.index].openTimeMs,
            patternEndMs = bars[b.index].openTimeMs,
            breakoutLevel = neckline.price,
            supportLevel = neckline.price,
            resistanceLevel = (a.price + b.price) / 2.0,
            invalidationLevel = max(a.price, b.price),
            touchesSupport = 1,
            touchesResistance = 2,
            breakoutConfirmed = current.close < breakLevel,
            volumeConfirmed = false,
            detectedAtMs = detectedAtMs
        )
    }

    private fun detectDoubleBottom(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        highs: List<Pivot>,
        lows: List<Pivot>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy
    ): PatternCandidate? {
        if (lows.size < 2) return null
        val pairs = lows.zipWithNext()
            .filter { (a, b) ->
                b.index - a.index >= policy.minPivotSeparationBars &&
                    relativeDistance(a.price, b.price) <= policy.levelTolerancePct
            }
        val (a, b) = pairs.lastOrNull() ?: return null
        val neckline = highs
            .filter { it.index in (a.index + 1) until b.index }
            .maxByOrNull { it.price }
            ?: return null

        val current = bars.last()
        val breakLevel = neckline.price * (1.0 + policy.breakoutBufferPct)
        return PatternCandidate(
            symbol = symbol,
            timeframe = timeframe,
            pattern = PatternType.DOUBLE_BOTTOM,
            family = PatternFamily.REVERSAL,
            bias = DiscoveryBias.BULLISH,
            confidence = pairConfidence(a.price, b.price, policy.levelTolerancePct),
            patternStartMs = bars[a.index].openTimeMs,
            patternEndMs = bars[b.index].openTimeMs,
            breakoutLevel = neckline.price,
            supportLevel = (a.price + b.price) / 2.0,
            resistanceLevel = neckline.price,
            invalidationLevel = kotlin.math.min(a.price, b.price),
            touchesSupport = 2,
            touchesResistance = 1,
            breakoutConfirmed = current.close > breakLevel,
            volumeConfirmed = false,
            detectedAtMs = detectedAtMs
        )
    }

    private fun detectAscendingTriangle(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        highs: List<Pivot>,
        lows: List<Pivot>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy
    ): PatternCandidate? {
        if (highs.size < 3 || lows.size < 3) return null
        val hs = highs.takeLast(3)
        val ls = lows.takeLast(3)
        if (!nearLevel(hs.map { it.price }, policy.levelTolerancePct)) return null
        if (!ls.zipWithNext().all { (a, b) -> b.price > a.price }) return null

        val resistance = hs.map { it.price }.average()
        val current = bars.last()
        return PatternCandidate(
            symbol = symbol,
            timeframe = timeframe,
            pattern = PatternType.ASCENDING_TRIANGLE,
            family = PatternFamily.CONTINUATION,
            bias = DiscoveryBias.BULLISH,
            confidence = 0.78,
            patternStartMs = bars[minOf(hs.first().index, ls.first().index)].openTimeMs,
            patternEndMs = bars[maxOf(hs.last().index, ls.last().index)].openTimeMs,
            breakoutLevel = resistance,
            supportLevel = ls.last().price,
            resistanceLevel = resistance,
            invalidationLevel = ls.last().price,
            touchesSupport = 3,
            touchesResistance = 3,
            breakoutConfirmed = current.close > resistance * (1.0 + policy.breakoutBufferPct),
            volumeConfirmed = false,
            detectedAtMs = detectedAtMs
        )
    }

    private fun detectDescendingTriangle(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        highs: List<Pivot>,
        lows: List<Pivot>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy
    ): PatternCandidate? {
        if (highs.size < 3 || lows.size < 3) return null
        val hs = highs.takeLast(3)
        val ls = lows.takeLast(3)
        if (!nearLevel(ls.map { it.price }, policy.levelTolerancePct)) return null
        if (!hs.zipWithNext().all { (a, b) -> b.price < a.price }) return null

        val support = ls.map { it.price }.average()
        val current = bars.last()
        return PatternCandidate(
            symbol = symbol,
            timeframe = timeframe,
            pattern = PatternType.DESCENDING_TRIANGLE,
            family = PatternFamily.CONTINUATION,
            bias = DiscoveryBias.BEARISH,
            confidence = 0.78,
            patternStartMs = bars[minOf(hs.first().index, ls.first().index)].openTimeMs,
            patternEndMs = bars[maxOf(hs.last().index, ls.last().index)].openTimeMs,
            breakoutLevel = support,
            supportLevel = support,
            resistanceLevel = hs.last().price,
            invalidationLevel = hs.last().price,
            touchesSupport = 3,
            touchesResistance = 3,
            breakoutConfirmed = current.close < support * (1.0 - policy.breakoutBufferPct),
            volumeConfirmed = false,
            detectedAtMs = detectedAtMs
        )
    }

    private fun detectRectangle(
        symbol: String,
        timeframe: Timeframe,
        bars: List<DiscoveryBar>,
        highs: List<Pivot>,
        lows: List<Pivot>,
        detectedAtMs: Long,
        policy: PatternDetectorPolicy
    ): PatternCandidate? {
        if (highs.size < 2 || lows.size < 2) return null
        val hs = highs.takeLast(3.coerceAtMost(highs.size))
        val ls = lows.takeLast(3.coerceAtMost(lows.size))
        if (!nearLevel(hs.map { it.price }, policy.levelTolerancePct)) return null
        if (!nearLevel(ls.map { it.price }, policy.levelTolerancePct)) return null

        val resistance = hs.map { it.price }.average()
        val support = ls.map { it.price }.average()
        if (support >= resistance) return null
        val current = bars.last()
        val up = current.close > resistance * (1.0 + policy.breakoutBufferPct)
        val down = current.close < support * (1.0 - policy.breakoutBufferPct)

        return PatternCandidate(
            symbol = symbol,
            timeframe = timeframe,
            pattern = PatternType.RECTANGLE,
            family = PatternFamily.CONTINUATION,
            bias = when {
                up -> DiscoveryBias.BULLISH
                down -> DiscoveryBias.BEARISH
                else -> DiscoveryBias.NEUTRAL
            },
            confidence = 0.72,
            patternStartMs = bars[minOf(hs.first().index, ls.first().index)].openTimeMs,
            patternEndMs = bars[maxOf(hs.last().index, ls.last().index)].openTimeMs,
            breakoutLevel = if (up) resistance else if (down) support else null,
            supportLevel = support,
            resistanceLevel = resistance,
            invalidationLevel = null,
            touchesSupport = ls.size,
            touchesResistance = hs.size,
            breakoutConfirmed = up || down,
            volumeConfirmed = false,
            detectedAtMs = detectedAtMs
        )
    }
}
