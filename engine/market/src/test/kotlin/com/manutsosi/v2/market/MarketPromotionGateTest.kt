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
    fun exactOracleParityIsRequiredForCanonicalAuthoring() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = healthyRuntime,
            context = optionalContext,
            oracleParity = OracleParityState.UNVERIFIED
        )

        assertTrue(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertEquals(
            listOf(MarketGateReasonCode.ORACLE_PARITY_UNVERIFIED),
            decision.reasonCodes
        )
    }

    @Test
    fun verifiedParityAllowsPromotionWhenAllOtherGatesAreHealthy() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = healthyRuntime,
            context = optionalContext,
            oracleParity = OracleParityState.VERIFIED
        )

        assertTrue(decision.mayEvaluateTechnicalEvidence)
        assertTrue(decision.mayAuthorCanonicalSnapshot)
        assertTrue(decision.reasonCodes.isEmpty())
    }

    @Test
    fun staleOrRecoveringDataFailsClosed() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = RuntimeGateInput(
                recoveryState = RecoveryState.RECONCILING,
                unresolvedGaps = 2,
                freshness = Freshness.STALE,
                symbolTradable = true
            ),
            context = optionalContext,
            oracleParity = OracleParityState.VERIFIED
        )

        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertTrue(MarketGateReasonCode.RUNTIME_NOT_ACTIVE in decision.reasonCodes)
        assertTrue(MarketGateReasonCode.UNRESOLVED_GAPS in decision.reasonCodes)
        assertTrue(MarketGateReasonCode.DATA_NOT_FRESH in decision.reasonCodes)
    }

    @Test
    fun missingRequiredContextFailsClosed() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = healthyRuntime,
            context = ContextGateInput(
                required = true,
                available = false,
                hardBlocked = false
            ),
            oracleParity = OracleParityState.VERIFIED
        )

        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertEquals(
            listOf(MarketGateReasonCode.CONTEXT_REQUIRED_BUT_UNAVAILABLE),
            decision.reasonCodes
        )
    }

    @Test
    fun hardContextBlockCannotBeOverriddenByParity() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = healthyRuntime,
            context = ContextGateInput(
                required = true,
                available = true,
                hardBlocked = true
            ),
            oracleParity = OracleParityState.VERIFIED
        )

        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertEquals(
            listOf(MarketGateReasonCode.CONTEXT_HARD_BLOCK),
            decision.reasonCodes
        )
    }

    @Test
    fun nonTradableSymbolFailsClosed() {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = healthyRuntime.copy(symbolTradable = false),
            context = optionalContext,
            oracleParity = OracleParityState.VERIFIED
        )

        assertFalse(decision.mayEvaluateTechnicalEvidence)
        assertFalse(decision.mayAuthorCanonicalSnapshot)
        assertEquals(
            listOf(MarketGateReasonCode.SYMBOL_NOT_TRADABLE),
            decision.reasonCodes
        )
    }
}
