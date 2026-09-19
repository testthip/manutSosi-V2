package com.manutsosi.v2.market

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.contracts.RecoveryState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketPromotionGateTest {
    private val healthyRuntime = RuntimeGateInput(
        recoveryState = RecoveryState.ACTIVE,
        unresolvedGaps = 0,
        freshness = Freshness.FRESH,
        symbolTradable = true
    )

    private val optionalContext = ContextGateInput(
        required = false,
        available = false,
        hardBlocked = false
    )

    @Test
    fun V09_P2B_001_unverifiedParityBlocksCanonicalAuthoring() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            optionalContext,
            OracleParityState.UNVERIFIED
        )
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertTrue(MarketGateReasonCode.ORACLE_PARITY_UNVERIFIED in decision.reasonCodes)
    }

    @Test
    fun V09_P2B_002_healthyRuntimeMayEvaluateTechnicalEvidenceBeforeParity() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            optionalContext,
            OracleParityState.UNVERIFIED
        )
        assertTrue(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
    }

    @Test
    fun V09_P2B_003_runtimeMustBeActive() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime.copy(recoveryState = RecoveryState.RECONCILING),
            optionalContext,
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(listOf(MarketGateReasonCode.RUNTIME_NOT_ACTIVE), decision.reasonCodes)
    }

    @Test
    fun V09_P2B_004_unresolvedGapsMustBeZero() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime.copy(unresolvedGaps = 1),
            optionalContext,
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(listOf(MarketGateReasonCode.UNRESOLVED_GAPS), decision.reasonCodes)
    }

    @Test
    fun V09_P2B_005_dataMustBeFresh() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime.copy(freshness = Freshness.STALE),
            optionalContext,
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(listOf(MarketGateReasonCode.DATA_NOT_FRESH), decision.reasonCodes)
    }

    @Test
    fun V09_P2B_006_symbolMustBeTradable() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime.copy(symbolTradable = false),
            optionalContext,
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(listOf(MarketGateReasonCode.SYMBOL_NOT_TRADABLE), decision.reasonCodes)
    }

    @Test
    fun V09_P2B_007_requiredContextMissingFailsClosed() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            ContextGateInput(required = true, available = false, hardBlocked = false),
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(
            listOf(MarketGateReasonCode.CONTEXT_REQUIRED_BUT_UNAVAILABLE),
            decision.reasonCodes
        )
    }

    @Test
    fun V09_P2B_008_contextHardBlockFailsClosed() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            ContextGateInput(required = true, available = true, hardBlocked = true),
            OracleParityState.VERIFIED
        )
        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertEquals(listOf(MarketGateReasonCode.CONTEXT_HARD_BLOCK), decision.reasonCodes)
    }

    @Test
    fun V09_P2B_009_verifiedParityAndHealthyGatesPermitCanonicalPromotion() {
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            optionalContext,
            OracleParityState.VERIFIED
        )
        assertTrue(decision.mayEvaluateTechnicalEvidence)
        assertTrue(decision.mayAuthorCanonicalSnapshot)
        assertTrue(decision.reasonCodes.isEmpty())
    }

    @Test
    fun V09_P2B_010_p2bContainsNoCanonicalStatusScoringPolicy() {
        // P2B exposes only promotion eligibility. READY/WATCH/NO_SETUP/BLOCKED scoring
        // remains absent until exact frozen RC1 oracle parity is supplied in P2C.
        val decision = Rc1MarketPromotionGate.evaluate(
            healthyRuntime,
            optionalContext,
            OracleParityState.UNVERIFIED
        )
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertEquals(
            listOf(MarketGateReasonCode.ORACLE_PARITY_UNVERIFIED),
            decision.reasonCodes
        )
    }
}
