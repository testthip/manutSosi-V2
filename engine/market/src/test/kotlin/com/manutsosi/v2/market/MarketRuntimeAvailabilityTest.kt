package com.manutsosi.v2.market

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.contracts.RecoveryState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketRuntimeAvailabilityTest {
    private fun input(
        recovery: RecoveryState = RecoveryState.ACTIVE,
        gaps: Int = 0,
        freshness: Freshness = Freshness.FRESH,
        tradable: Boolean = true,
        contextAvailable: Boolean = true,
        contextHardBlocked: Boolean = false
    ) = MarketAvailabilityInput(
        recoveryState = recovery,
        unresolvedGaps = gaps,
        freshness = freshness,
        symbolTradable = tradable,
        contextRequired = true,
        contextAvailable = contextAvailable,
        contextHardBlocked = contextHardBlocked,
        evaluatedAtMs = 1_000L
    )

    @Test
    fun MRT_001_unverifiedParityNeverExposesCanonicalSnapshot() {
        val r = MarketRuntimeAvailability.evaluate(input())
        assertTrue(r.mayEvaluateTechnicalEvidence)
        assertFalse(r.canonicalSnapshotAvailable)
        assertTrue("ORACLE_PARITY_UNVERIFIED" in r.reasonCodes)
    }

    @Test
    fun MRT_002_staleDataBlocksEvaluation() {
        val r = MarketRuntimeAvailability.evaluate(input(freshness = Freshness.STALE))
        assertFalse(r.mayEvaluateTechnicalEvidence)
        assertFalse(r.canonicalSnapshotAvailable)
        assertTrue("DATA_NOT_FRESH" in r.reasonCodes)
    }

    @Test
    fun MRT_003_unresolvedGapsBlockEvaluation() {
        val r = MarketRuntimeAvailability.evaluate(input(gaps = 1))
        assertFalse(r.mayEvaluateTechnicalEvidence)
        assertTrue("UNRESOLVED_GAPS" in r.reasonCodes)
    }

    @Test
    fun MRT_004_missingContextBlocksEvaluation() {
        val r = MarketRuntimeAvailability.evaluate(input(contextAvailable = false))
        assertFalse(r.mayEvaluateTechnicalEvidence)
        assertTrue("CONTEXT_REQUIRED_BUT_UNAVAILABLE" in r.reasonCodes)
    }

    @Test
    fun MRT_005_runtimeNotActiveBlocksEvaluation() {
        val r = MarketRuntimeAvailability.evaluate(input(recovery = RecoveryState.DEGRADED))
        assertFalse(r.mayEvaluateTechnicalEvidence)
        assertTrue("RUNTIME_NOT_ACTIVE" in r.reasonCodes)
    }
}
