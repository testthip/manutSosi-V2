package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe

internal enum class Rc1CompatStructure { BULLISH, BEARISH, NEUTRAL, UNKNOWN }
internal enum class Rc1CompatBreakout {
    NONE, BULLISH_LIVE, BULLISH_CONFIRMED, BEARISH_LIVE, BEARISH_CONFIRMED,
    FAKEOUT_CANDIDATE, FAKEOUT_CONFIRMED
}
internal enum class Rc1CompatTransition { NONE, CHOCH_UP_PENDING, CHOCH_DOWN_PENDING, COMPLETED, CANCELLED }
internal enum class Rc1CompatFeasibility { FEASIBLE, NOT_FEASIBLE, UNKNOWN }
internal enum class Rc1CompatPath { CLEAR, BLOCKED, UNKNOWN }
internal enum class Rc1CompatCapacity { SUFFICIENT, INSUFFICIENT, UNKNOWN }
internal enum class Rc1CompatContextFreshness { FRESH, STALE, UNAVAILABLE }
internal enum class Rc1CompatContextState { SUPPORT, NEUTRAL, CONFLICT, UNKNOWN }

internal data class Rc1CompatTimeframeEvidence(
    val timeframe: Timeframe,
    val structure: Rc1CompatStructure,
    val breakout: Rc1CompatBreakout = Rc1CompatBreakout.NONE,
    val bosUp: Boolean = false,
    val chochUp: Boolean = false,
    val transition: Rc1CompatTransition = Rc1CompatTransition.NONE,
    val candleCount: Int = 100,
    val ageMs: Long = 0L,
    val hasClosedCandle: Boolean = true,
    val duplicateCandleIssue: Boolean = false,
    val atrNormalizedPct: Double? = 0.02,
    val emaAlignment: String = "MIXED",
    val ema200Available: Boolean = true
) {
    init {
        require(candleCount >= 0)
        require(ageMs >= 0)
        require(atrNormalizedPct == null || atrNormalizedPct >= 0.0)
        require(emaAlignment.isNotBlank())
    }
}

internal data class Rc1CompatInput(
    val symbol: String = "PEPEUSDT",
    val referencePrice: Double? = 100.0,
    val tradabilityKnown: Boolean = true,
    val trading: Boolean = true,
    val spotAllowed: Boolean = true,
    val m15: Rc1CompatTimeframeEvidence,
    val h1: Rc1CompatTimeframeEvidence,
    val resistanceSwingHighs: List<Double> = listOf(90.0, 95.0, 99.0),
    val liquidityValid: Boolean = true,
    val liquidityAgeMs: Long = 0L,
    val globalContextFreshness: Rc1CompatContextFreshness = Rc1CompatContextFreshness.FRESH,
    val globalContextState: Rc1CompatContextState = Rc1CompatContextState.SUPPORT,
    val ecosystemContextFreshness: Rc1CompatContextFreshness = Rc1CompatContextFreshness.FRESH,
    val ecosystemContextState: Rc1CompatContextState = Rc1CompatContextState.SUPPORT,
    val relativeStrengthReasonCode: String = "RS_UNKNOWN",
    val runtimeBlockingReasonCodes: List<String> = emptyList()
) {
    init {
        require(symbol.isNotBlank())
        require(referencePrice == null || referencePrice > 0.0)
        require(resistanceSwingHighs.all { it > 0.0 })
        require(liquidityAgeMs >= 0L)
        require(relativeStrengthReasonCode.isNotBlank())
        require(runtimeBlockingReasonCodes.none { it.isBlank() })
        require(m15.timeframe == Timeframe.M15)
        require(h1.timeframe == Timeframe.H1)
    }
}

internal data class Rc1CompatTarget(
    val feasibility: Rc1CompatFeasibility,
    val path: Rc1CompatPath,
    val capacity: Rc1CompatCapacity,
    val reasonCodes: List<String>
)

internal data class RecoveredRc1DecisionProjection(
    val setupStatus: SetupStatus,
    val direction: MarketDirection,
    val score: Int,
    val resistanceState: ResistanceState,
    val target3: Rc1CompatTarget,
    val target4: Rc1CompatTarget,
    val gateReasonCodes: List<String>,
    val reasonCodes: List<String>
)

internal object RecoveredRc1BehavioralPolicy {
    const val ENGINE_VERSION = "RC1_FC1_ENGINE"
    const val POLICY_VERSION = "RC1_V0_6_BASELINE"
    const val CALIBRATION_VERSION = "FC1_EMPIRICAL_REST90D_ATR3_H16_S16"
    const val MODE = "CALIBRATED_BASELINE"

    private const val MIN_CORE_HISTORY = 60
    private const val MIN_RESISTANCE_SWING_HIGHS = 3
    private const val ATR_CAP_MULT = 3.0
    private const val M15_FRESHNESS_MS = 35L * 60_000L
    private const val H1_FRESHNESS_MS = 130L * 60_000L
    private const val LIQUIDITY_FRESHNESS_MS = 120_000L

    fun evaluate(input: Rc1CompatInput): RecoveredRc1DecisionProjection {
        val blockingDataReasons = mutableListOf<String>()
        blockingDataReasons += dataBlockingReasons(input.m15)
        blockingDataReasons += dataBlockingReasons(input.h1)

        when (input.globalContextFreshness) {
            Rc1CompatContextFreshness.UNAVAILABLE -> blockingDataReasons += "CONTEXT_GLOBAL_UNAVAILABLE"
            Rc1CompatContextFreshness.STALE -> blockingDataReasons += "CONTEXT_GLOBAL_STALE"
            else -> Unit
        }
        when (input.ecosystemContextFreshness) {
            Rc1CompatContextFreshness.UNAVAILABLE -> blockingDataReasons += "CONTEXT_ECOSYSTEM_UNAVAILABLE"
            Rc1CompatContextFreshness.STALE -> blockingDataReasons += "CONTEXT_ECOSYSTEM_STALE"
            else -> Unit
        }
        if (!input.liquidityValid) blockingDataReasons += "LIQUIDITY_DATA_INVALID"
        else if (input.liquidityAgeMs > LIQUIDITY_FRESHNESS_MS) blockingDataReasons += "LIQUIDITY_DATA_STALE"
        blockingDataReasons += input.runtimeBlockingReasonCodes

        val bullishEvidence =
            input.m15.structure == Rc1CompatStructure.BULLISH ||
                input.h1.structure == Rc1CompatStructure.BULLISH ||
                input.m15.bosUp ||
                input.h1.bosUp ||
                (input.m15.transition == Rc1CompatTransition.COMPLETED && input.m15.chochUp) ||
                (input.h1.transition == Rc1CompatTransition.COMPLETED && input.h1.chochUp)

        val meaningfulDeveloping =
            input.m15.breakout == Rc1CompatBreakout.BULLISH_LIVE ||
                input.m15.breakout == Rc1CompatBreakout.BULLISH_CONFIRMED ||
                input.m15.chochUp ||
                input.m15.structure == Rc1CompatStructure.BULLISH ||
                input.h1.structure == Rc1CompatStructure.BULLISH

        val gateReasons = mutableListOf<String>()
        val eligible = input.tradabilityKnown && input.trading && input.spotAllowed

        gateReasons += when {
            !input.tradabilityKnown -> "TRADABILITY_UNAVAILABLE"
            eligible -> "UNIVERSE_ELIGIBLE"
            else -> "MARKET_NOT_TRADING"
        }

        gateReasons += if (blockingDataReasons.isEmpty()) "DATA_REQUIRED_OK" else "DATA_REQUIRED_BLOCK"

        gateReasons += when {
            !input.liquidityValid -> "LIQUIDITY_DATA_INVALID"
            input.liquidityAgeMs > LIQUIDITY_FRESHNESS_MS -> "LIQUIDITY_DATA_STALE"
            else -> "LIQUIDITY_DATA_VALID"
        }

        val bearishHardBlock = when {
            input.h1.structure == Rc1CompatStructure.BEARISH -> "STRONG_BEARISH_STRUCTURE"
            input.h1.breakout == Rc1CompatBreakout.BEARISH_CONFIRMED -> "ACTIVE_BEARISH_BREAKOUT"
            else -> null
        }

        gateReasons += when {
            bearishHardBlock != null -> bearishHardBlock
            input.m15.structure == Rc1CompatStructure.BEARISH ||
                input.m15.breakout == Rc1CompatBreakout.BEARISH_CONFIRMED -> "BEARISH_15M_PRESSURE"
            else -> "BEARISH_SAFETY_CLEAR"
        }

        gateReasons += if (bullishEvidence) "BULLISH_EVIDENCE_PRESENT" else "BULLISH_EVIDENCE_ABSENT"

        val resistance = resistance(input.referencePrice, input.resistanceSwingHighs)
        val target3 = target(input.referencePrice, 0.03, resistance, input.m15.atrNormalizedPct)
        var target4 = target(input.referencePrice, 0.04, resistance, input.m15.atrNormalizedPct)

        if (target4.feasibility == Rc1CompatFeasibility.FEASIBLE &&
            target3.feasibility != Rc1CompatFeasibility.FEASIBLE
        ) {
            target4 = target4.copy(feasibility = Rc1CompatFeasibility.UNKNOWN)
        }
        if (target3.path == Rc1CompatPath.BLOCKED) {
            target4 = target4.copy(feasibility = Rc1CompatFeasibility.NOT_FEASIBLE)
        }

        gateReasons += "TP3_" + target3.feasibility.name

        val referenceMissing = input.referencePrice == null
        val hasBlockingGate =
            !eligible ||
                blockingDataReasons.isNotEmpty() ||
                bearishHardBlock != null ||
                referenceMissing

        val setup = when {
            hasBlockingGate -> SetupStatus.BLOCKED
            bullishEvidence && target3.feasibility == Rc1CompatFeasibility.FEASIBLE -> SetupStatus.READY
            meaningfulDeveloping || bullishEvidence -> SetupStatus.WATCH
            else -> SetupStatus.NO_SETUP
        }

        val reasons = buildReasons(
            input,
            blockingDataReasons,
            eligible,
            bearishHardBlock,
            resistance.first,
            target3,
            target4
        )

        return RecoveredRc1DecisionProjection(
            setupStatus = setup,
            direction = if (setup == SetupStatus.NO_SETUP || setup == SetupStatus.BLOCKED) {
                MarketDirection.NONE
            } else {
                MarketDirection.LONG
            },
            score = 0,
            resistanceState = resistance.first,
            target3 = target3,
            target4 = target4,
            gateReasonCodes = gateReasons,
            reasonCodes = reasons
        )
    }

    private fun dataBlockingReasons(tf: Rc1CompatTimeframeEvidence): List<String> {
        val suffix = if (tf.timeframe == Timeframe.M15) "15m" else "1h"
        val out = mutableListOf<String>()
        if (tf.duplicateCandleIssue) out += "DATA_" + suffix + "_DUPLICATE_CANDLE"
        if (!tf.hasClosedCandle) out += "DATA_" + suffix + "_NO_CLOSED_CANDLE"
        val limit = if (tf.timeframe == Timeframe.M15) M15_FRESHNESS_MS else H1_FRESHNESS_MS
        if (tf.ageMs > limit) out += "DATA_" + suffix + "_STALE"
        if (tf.candleCount < MIN_CORE_HISTORY) out += "DATA_" + suffix + "_CORE_HISTORY_INSUFFICIENT"
        return out
    }

    private fun resistance(
        referencePrice: Double?,
        highs: List<Double>
    ): Pair<ResistanceState, Double?> {
        if (referencePrice == null) return ResistanceState.UNKNOWN to null
        if (highs.size < MIN_RESISTANCE_SWING_HIGHS) return ResistanceState.UNKNOWN to null
        val nearest = highs.filter { it > referencePrice }.minOrNull()
        return if (nearest == null) ResistanceState.OPEN to null
        else ResistanceState.KNOWN to nearest
    }

    private fun target(
        referencePrice: Double?,
        pct: Double,
        resistance: Pair<ResistanceState, Double?>,
        atrNormalizedPct: Double?
    ): Rc1CompatTarget {
        val targetPrice = referencePrice?.let { it * (1.0 + pct) }
        val resistancePrice = resistance.second
        val path = when {
            targetPrice == null -> Rc1CompatPath.UNKNOWN
            resistance.first == ResistanceState.UNKNOWN -> Rc1CompatPath.UNKNOWN
            resistance.first == ResistanceState.OPEN -> Rc1CompatPath.CLEAR
            resistancePrice != null && resistancePrice <= targetPrice -> Rc1CompatPath.BLOCKED
            else -> Rc1CompatPath.CLEAR
        }

        val capacity = if (atrNormalizedPct == null) {
            Rc1CompatCapacity.UNKNOWN
        } else if (atrNormalizedPct * ATR_CAP_MULT >= pct) {
            Rc1CompatCapacity.SUFFICIENT
        } else {
            Rc1CompatCapacity.INSUFFICIENT
        }

        val feasibility = when {
            path == Rc1CompatPath.BLOCKED -> Rc1CompatFeasibility.NOT_FEASIBLE
            path == Rc1CompatPath.CLEAR && capacity == Rc1CompatCapacity.INSUFFICIENT ->
                Rc1CompatFeasibility.NOT_FEASIBLE
            path == Rc1CompatPath.CLEAR && capacity == Rc1CompatCapacity.SUFFICIENT ->
                Rc1CompatFeasibility.FEASIBLE
            else -> Rc1CompatFeasibility.UNKNOWN
        }

        val label = if (pct == 0.03) "TP3" else "TP4"
        val reasons = mutableListOf<String>()
        if (path == Rc1CompatPath.BLOCKED) reasons += label + "_RESISTANCE_BLOCKED"
        if (path == Rc1CompatPath.UNKNOWN) reasons += label + "_RESISTANCE_UNKNOWN"
        if (capacity == Rc1CompatCapacity.UNKNOWN) reasons += label + "_ATR_CAPACITY_UNKNOWN"
        if (capacity == Rc1CompatCapacity.INSUFFICIENT) reasons += label + "_ATR_CAPACITY_INSUFFICIENT"
        if (feasibility == Rc1CompatFeasibility.FEASIBLE) reasons += label + "_FEASIBLE"

        return Rc1CompatTarget(feasibility, path, capacity, reasons)
    }

    private fun buildReasons(
        input: Rc1CompatInput,
        blockingDataReasons: List<String>,
        eligible: Boolean,
        bearishHardBlock: String?,
        resistanceState: ResistanceState,
        target3: Rc1CompatTarget,
        target4: Rc1CompatTarget
    ): List<String> {
        val r = mutableListOf<String>()

        if (!eligible) {
            r += "BLOCKING_" + if (!input.tradabilityKnown) "TRADABILITY_UNAVAILABLE" else "MARKET_NOT_TRADING"
        }
        if (blockingDataReasons.isNotEmpty()) r += "BLOCKING_DATA_REQUIRED_BLOCK"
        if (input.liquidityValid && input.liquidityAgeMs > LIQUIDITY_FRESHNESS_MS) {
            r += "BLOCKING_LIQUIDITY_DATA_STALE"
        } else if (!input.liquidityValid) {
            r += "BLOCKING_LIQUIDITY_DATA_INVALID"
        }
        if (bearishHardBlock != null) r += "BLOCKING_" + bearishHardBlock
        if (input.referencePrice == null) r += "BLOCKING_REFERENCE_PRICE_UNAVAILABLE"

        r += "STRUCTURE_15M_" + input.m15.structure.name
        r += "STRUCTURE_1H_" + input.h1.structure.name

        if (input.m15.bosUp) r += "BOS_15m_UP_CONFIRMED"
        if (input.h1.bosUp) r += "BOS_1h_UP_CONFIRMED"
        if (input.m15.chochUp) r += "CHOCH_15m_UP_CONFIRMED"
        if (input.h1.chochUp) r += "CHOCH_1h_UP_CONFIRMED"

        if (input.m15.breakout != Rc1CompatBreakout.NONE) {
            r += "BREAKOUT_15m_" + input.m15.breakout.name
        }
        if (input.h1.breakout != Rc1CompatBreakout.NONE) {
            r += "BREAKOUT_1h_" + input.h1.breakout.name
        }

        r += "RESISTANCE_" + resistanceState.name
        r += target3.reasonCodes
        r += target4.reasonCodes
        r += "EMA_15M_" + input.m15.emaAlignment
        r += "EMA_1H_" + input.h1.emaAlignment
        if (!input.h1.ema200Available) r += "EMA_1H_200_INSUFFICIENT"
        r += "BTC_CONTEXT_" + input.globalContextState.name
        r += "ECOSYSTEM_CONTEXT_" + input.ecosystemContextState.name
        r += input.relativeStrengthReasonCode
        r += blockingDataReasons.map { "DATA_" + it }

        return r.distinct().sortedWith(compareBy<String> { reasonOrderIndex(it) }.thenBy { it })
    }

    private fun reasonOrderIndex(reason: String): Int {
        val order = listOf(
            "BLOCKING_", "STRUCTURE_", "BOS_", "CHOCH_", "BREAKOUT_", "FAKEOUT_",
            "RESISTANCE_", "TP3_", "TP4_", "VOLUME_", "MOMENTUM_", "EMA_",
            "BTC_CONTEXT_", "ECOSYSTEM_CONTEXT_", "RS_", "DATA_"
        )
        val i = order.indexOfFirst { reason.startsWith(it) }
        return if (i < 0) 999 else i
    }
}
