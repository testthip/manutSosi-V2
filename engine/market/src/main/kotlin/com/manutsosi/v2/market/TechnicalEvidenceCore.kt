package com.manutsosi.v2.market

import kotlin.math.abs
import kotlin.math.max

/**
 * Evidence-backed technical subset reconstructed from the reviewed RC1 FINAL/FROZEN
 * TradingView port and frozen audit evidence. This is NOT yet the full canonical evaluator.
 *
 * Locked semantics represented here:
 * - swing L/R = 2/2
 * - relative equality tolerance = 0.1%
 * - BOS buffer = 0.05%
 * - bounded analysis history = 320 bars
 * - resistance UNKNOWN/OPEN/KNOWN
 * - target movement capacity = 3.0 * normalized 15m ATR
 *
 * The canonical Binance/runtime gates, full scoring/reason taxonomy and exact JS-oracle
 * snapshot parity remain pending until original oracle source/golden vectors are available.
 */
internal object Rc1TechnicalEvidenceCore {
    const val SWING_L = 2
    const val SWING_R = 2
    const val EQ_TOL = 0.001
    const val BOS_BUF = 0.0005
    const val HISTORY_BARS = 320
    const val ATR_CAP_MULT = 3.0
    const val MIN_RESISTANCE_EVIDENCE = 3

    data class Bar(
        val openTimeMs: Long,
        val high: Double,
        val low: Double,
        val close: Double,
        val isClosed: Boolean,
        val volume: Double = 0.0
    ) {
        init {
            require(openTimeMs >= 0)
            require(high > 0 && low > 0 && close > 0)
            require(high >= low)
            require(close in low..high)
            require(isClosed) { "TechnicalEvidenceCore accepts closed bars only" }
            require(volume >= 0)
        }
    }

    data class Swing(val originIndex: Int, val price: Double)
    enum class Structure { BULL, BEAR, TRANSITION, UNKNOWN }
    enum class Direction { UP, DOWN }
    enum class EventType { BOS, CHOCH }
    data class StructureEvent(val index: Int, val type: EventType, val direction: Direction, val brokenSwingOriginIndex: Int)
    enum class Breakout { NONE, BULL, BEAR, FAKE_UP, FAKE_DOWN }

    data class StructureSnapshot(
        val structure: Structure,
        val latestHigh: Swing?,
        val previousHigh: Swing?,
        val latestLow: Swing?,
        val previousLow: Swing?
    )

    enum class Feasibility { YES, NO, UNKNOWN }

    data class TargetFeasibility(
        val targetPrice: Double,
        val feasibility: Feasibility,
        val pathClear: Boolean?,
        val movementCapacityEnough: Boolean?
    )

    fun relativeEqual(a: Double, b: Double): Boolean {
        val scale = max(max(abs(a), abs(b)), 1e-12)
        return abs(a - b) / scale <= EQ_TOL
    }

    fun detectSwingHighs(bars: List<Bar>): List<Swing> {
        if (bars.size < 5) return emptyList()
        val out = mutableListOf<Swing>()
        for (i in SWING_L until bars.size - SWING_R) {
            val c = bars[i].high
            var dominates = true
            for (j in i - SWING_L..i + SWING_R) {
                if (j != i && c < bars[j].high) { dominates = false; break }
            }
            if (!dominates) continue
            // earliest equal wins: any equal value on the left invalidates this candidate
            if ((i - SWING_L until i).any { relativeEqual(bars[it].high, c) }) continue
            out += Swing(i, c)
        }
        return out
    }

    fun detectSwingLows(bars: List<Bar>): List<Swing> {
        if (bars.size < 5) return emptyList()
        val out = mutableListOf<Swing>()
        for (i in SWING_L until bars.size - SWING_R) {
            val c = bars[i].low
            var dominates = true
            for (j in i - SWING_L..i + SWING_R) {
                if (j != i && c > bars[j].low) { dominates = false; break }
            }
            if (!dominates) continue
            if ((i - SWING_L until i).any { relativeEqual(bars[it].low, c) }) continue
            out += Swing(i, c)
        }
        return out
    }

    private fun compare(current: Double?, previous: Double?): Int? {
        if (current == null || previous == null) return null
        val scale = max(max(abs(current), abs(previous)), 1e-12)
        val d = (current - previous) / scale
        return if (abs(d) <= EQ_TOL) 0 else if (d > 0) 1 else -1
    }

    fun structureSnapshot(bars: List<Bar>): StructureSnapshot {
        val bounded = bars.takeLast(HISTORY_BARS)
        val highs = detectSwingHighs(bounded)
        val lows = detectSwingLows(bounded)
        val h0 = highs.getOrNull(highs.lastIndex)
        val h1 = highs.getOrNull(highs.lastIndex - 1)
        val l0 = lows.getOrNull(lows.lastIndex)
        val l1 = lows.getOrNull(lows.lastIndex - 1)
        val hc = compare(h0?.price, h1?.price)
        val lc = compare(l0?.price, l1?.price)
        val s = when {
            hc == null || lc == null -> Structure.UNKNOWN
            hc == 1 && lc == 1 -> Structure.BULL
            hc == -1 && lc == -1 -> Structure.BEAR
            else -> Structure.TRANSITION
        }
        return StructureSnapshot(s, h0, h1, l0, l1)
    }

    /**
     * Detects one-shot breaks using levels known before each breaking bar closes.
     * If a bar breaks both sides, DOWN gets final precedence, matching the reviewed RC1 assignment order.
     */
    fun structureEvents(bars: List<Bar>): List<StructureEvent> {
        if (bars.size < 6) return emptyList()
        val result = mutableListOf<StructureEvent>()
        val brokenHighOrigins = mutableSetOf<Int>()
        val brokenLowOrigins = mutableSetOf<Int>()

        for (i in 1 until bars.size) {
            // Right-confirmed swings available strictly before bar i closes.
            val knownBars = bars.subList(0, i)
            val highs = detectSwingHighs(knownBars)
            val lows = detectSwingLows(knownBars)
            val h = highs.lastOrNull()
            val l = lows.lastOrNull()
            val rawUp = h != null && bars[i].close > h.price * (1.0 + BOS_BUF) && h.originIndex !in brokenHighOrigins
            val rawDown = l != null && bars[i].close < l.price * (1.0 - BOS_BUF) && l.originIndex !in brokenLowOrigins
            val prevStructure = structureSnapshot(knownBars).structure

            var event: StructureEvent? = null
            if (rawUp && !rawDown && h != null) {
                event = when (prevStructure) {
                    Structure.BULL -> StructureEvent(i, EventType.BOS, Direction.UP, h.originIndex)
                    Structure.BEAR -> StructureEvent(i, EventType.CHOCH, Direction.UP, h.originIndex)
                    else -> null
                }
                brokenHighOrigins += h.originIndex
            }
            if (rawDown && l != null) {
                event = when (prevStructure) {
                    Structure.BEAR -> StructureEvent(i, EventType.BOS, Direction.DOWN, l.originIndex)
                    Structure.BULL -> StructureEvent(i, EventType.CHOCH, Direction.DOWN, l.originIndex)
                    else -> null
                }
                brokenLowOrigins += l.originIndex
            }
            if (event != null) result += event
        }
        return result.takeLast(HISTORY_BARS)
    }

    fun breakout(bars: List<Bar>): Breakout {
        if (bars.size < 6) return Breakout.NONE
        val current = bars.last()
        val known = bars.dropLast(1)
        val high = detectSwingHighs(known).lastOrNull()
        val low = detectSwingLows(known).lastOrNull()
        if (high != null) {
            val buffer = high.price * BOS_BUF
            if (current.close > high.price + buffer) return Breakout.BULL
            if (current.high > high.price + buffer && current.close <= high.price) return Breakout.FAKE_UP
        }
        if (low != null) {
            val buffer = low.price * BOS_BUF
            if (current.close < low.price - buffer) return Breakout.BEAR
            if (current.low < low.price - buffer && current.close >= low.price) return Breakout.FAKE_DOWN
        }
        return Breakout.NONE
    }

    fun resistance(bars: List<Bar>, referencePrice: Double = bars.lastOrNull()?.close ?: 0.0): ResistanceAssessment {
        require(referencePrice > 0)
        val highs = detectSwingHighs(bars.takeLast(HISTORY_BARS))
        if (highs.size < MIN_RESISTANCE_EVIDENCE) return ResistanceAssessment(ResistanceState.UNKNOWN, null)
        val nearest = highs.asSequence().map { it.price }.filter { it > referencePrice }.minOrNull()
        return if (nearest == null) ResistanceAssessment(ResistanceState.OPEN, null)
        else ResistanceAssessment(ResistanceState.KNOWN, nearest)
    }

    fun targetFeasibility(referencePrice: Double, targetPct: Double, atr15: Double?, resistance: ResistanceAssessment): TargetFeasibility {
        require(referencePrice > 0)
        require(targetPct > 0)
        val targetPrice = referencePrice * (1.0 + targetPct)
        val pathClear: Boolean? = when (resistance.state) {
            ResistanceState.UNKNOWN -> null
            ResistanceState.OPEN -> true
            ResistanceState.KNOWN -> resistance.nearestActiveResistance!! > targetPrice
        }
        val capEnough: Boolean? = atr15?.takeIf { it > 0 }?.let { (it / referencePrice) * ATR_CAP_MULT >= targetPct }
        val feas = when {
            pathClear == false -> Feasibility.NO
            pathClear == null || capEnough == null -> Feasibility.UNKNOWN
            capEnough == false -> Feasibility.NO
            else -> Feasibility.YES
        }
        return TargetFeasibility(targetPrice, feas, pathClear, capEnough)
    }

    fun target3(referencePrice: Double, atr15: Double?, resistance: ResistanceAssessment) =
        targetFeasibility(referencePrice, 0.03, atr15, resistance)

    fun target4(referencePrice: Double, atr15: Double?, resistance: ResistanceAssessment): TargetFeasibility {
        val t3 = target3(referencePrice, atr15, resistance)
        val raw = targetFeasibility(referencePrice, 0.04, atr15, resistance)
        if (raw.feasibility == Feasibility.YES && t3.feasibility != Feasibility.YES) {
            return raw.copy(feasibility = Feasibility.UNKNOWN)
        }
        if (resistance.state == ResistanceState.KNOWN && resistance.nearestActiveResistance!! <= referencePrice * 1.03) {
            return raw.copy(feasibility = Feasibility.NO, pathClear = false)
        }
        return raw
    }
}
