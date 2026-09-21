package com.manutsosi.v2.market

import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals

class RecoveredRc1BehavioralPolicyTest {
    private fun tf(
        timeframe: Timeframe,
        structure: Rc1CompatStructure = Rc1CompatStructure.NEUTRAL,
        breakout: Rc1CompatBreakout = Rc1CompatBreakout.NONE,
        bosUp: Boolean = false,
        chochUp: Boolean = false,
        transition: Rc1CompatTransition = Rc1CompatTransition.NONE,
        candleCount: Int = 100,
        ageMs: Long = 0L,
        duplicate: Boolean = false,
        atr: Double? = 0.02
    ) = Rc1CompatTimeframeEvidence(
        timeframe = timeframe,
        structure = structure,
        breakout = breakout,
        bosUp = bosUp,
        chochUp = chochUp,
        transition = transition,
        candleCount = candleCount,
        ageMs = ageMs,
        duplicateCandleIssue = duplicate,
        atrNormalizedPct = atr
    )

    private fun base() = Rc1CompatInput(m15 = tf(Timeframe.M15), h1 = tf(Timeframe.H1))

    private fun assertProjection(
        input: Rc1CompatInput,
        status: SetupStatus,
        direction: MarketDirection,
        t3: Rc1CompatFeasibility,
        resistance: ResistanceState
    ) {
        val d = RecoveredRc1BehavioralPolicy.evaluate(input)
        assertEquals(status, d.setupStatus)
        assertEquals(direction, d.direction)
        assertEquals(0, d.score)
        assertEquals(t3, d.target3.feasibility)
        assertEquals(resistance, d.resistanceState)
    }

    @Test fun P4A_G001_readyBullStructure() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH)),
        SetupStatus.READY, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G002_watchAtrInsufficient() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, atr = 0.005)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.NOT_FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G003_watchResistanceBlocked() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH), resistanceSwingHighs = listOf(90.0,95.0,102.0)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.NOT_FEASIBLE, ResistanceState.KNOWN
    )
    @Test fun P4A_G004_noSetupNeutral() = assertProjection(
        base(), SetupStatus.NO_SETUP, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G005_blockedNotTrading() = assertProjection(
        base().copy(trading = false),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G006_blockedContextMissing() = assertProjection(
        base().copy(globalContextFreshness = Rc1CompatContextFreshness.UNAVAILABLE, globalContextState = Rc1CompatContextState.UNKNOWN),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G007_blockedLiquidityStale() = assertProjection(
        base().copy(liquidityAgeMs = 300_000L),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G008_blocked1hBearish() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH), h1 = tf(Timeframe.H1, Rc1CompatStructure.BEARISH)),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G009_watchBullishLiveBreakout() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, breakout = Rc1CompatBreakout.BULLISH_LIVE)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G010_readyBosUp() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, bosUp = true)),
        SetupStatus.READY, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G011_readyChochCompleted() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, chochUp = true, transition = Rc1CompatTransition.COMPLETED)),
        SetupStatus.READY, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G012_watchChochPending() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, chochUp = true, transition = Rc1CompatTransition.CHOCH_UP_PENDING)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G013_blockedCoreHistory() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, candleCount = 59)),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G014_blockedStale15m() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, ageMs = 36L*60_000L)),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G015_watchResistanceUnknown() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH), resistanceSwingHighs = listOf(110.0,115.0)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.UNKNOWN, ResistanceState.UNKNOWN
    )
    @Test fun P4A_G016_readyAtrExact3pct() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, atr = 0.01)),
        SetupStatus.READY, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G017_watchAtrJustBelow3pct() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, atr = 0.009999)),
        SetupStatus.WATCH, MarketDirection.LONG, Rc1CompatFeasibility.NOT_FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G018_ready15mBearishWithBosUp() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BEARISH, bosUp = true)),
        SetupStatus.READY, MarketDirection.LONG, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G019_blocked1hBearishBreakout() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH), h1 = tf(Timeframe.H1, breakout = Rc1CompatBreakout.BEARISH_CONFIRMED)),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )
    @Test fun P4A_G020_blockedDuplicateCandle() = assertProjection(
        base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH, duplicate = true)),
        SetupStatus.BLOCKED, MarketDirection.NONE, Rc1CompatFeasibility.FEASIBLE, ResistanceState.OPEN
    )

    @Test fun P4A_021_reasonOrderingMatchesRecoveredOracleExample() {
        val d = RecoveredRc1BehavioralPolicy.evaluate(base().copy(m15 = tf(Timeframe.M15, Rc1CompatStructure.BULLISH)))
        assertEquals(
            listOf(
                "STRUCTURE_15M_BULLISH","STRUCTURE_1H_NEUTRAL","RESISTANCE_OPEN",
                "TP3_FEASIBLE","TP4_FEASIBLE","EMA_15M_MIXED","EMA_1H_MIXED",
                "BTC_CONTEXT_SUPPORT","ECOSYSTEM_CONTEXT_SUPPORT","RS_UNKNOWN"
            ),
            d.reasonCodes
        )
    }

    @Test fun P4A_022_identityConstantsMatchRecoveredBundle() {
        assertEquals("RC1_FC1_ENGINE", RecoveredRc1BehavioralPolicy.ENGINE_VERSION)
        assertEquals("RC1_V0_6_BASELINE", RecoveredRc1BehavioralPolicy.POLICY_VERSION)
        assertEquals("FC1_EMPIRICAL_REST90D_ATR3_H16_S16", RecoveredRc1BehavioralPolicy.CALIBRATION_VERSION)
        assertEquals("CALIBRATED_BASELINE", RecoveredRc1BehavioralPolicy.MODE)
    }
}
