package com.manutsosi.v2.alert

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.market.CanonicalDecisionSnapshot
import com.manutsosi.v2.market.EvidenceSummary
import com.manutsosi.v2.market.MarketDirection
import com.manutsosi.v2.market.ResistanceAssessment
import com.manutsosi.v2.market.ResistanceState
import com.manutsosi.v2.market.TargetAssessment
import com.manutsosi.v2.market.TimeframeEvidence
import com.manutsosi.v2.model.SetupStatus
import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanonicalAlertIntegrationTest {

    private fun snapshot(status: SetupStatus, id: String = "snap"): CanonicalDecisionSnapshot {
        val tf15 = TimeframeEvidence(Timeframe.M15, 900L, "BULL", "UP", null, 1.0, null, null, null, null)
        val tf1h = TimeframeEvidence(Timeframe.H1, 900L, "BULL", null, null, 1.0, null, null, null, null)
        val target3 = TargetAssessment("TP3", 103.0, true, listOf("TP3_FEASIBLE"))
        val target4 = TargetAssessment("TP4", 104.0, true, listOf("TP4_FEASIBLE"))
        val resistance = ResistanceAssessment(ResistanceState.OPEN, null)
        val evidence = EvidenceSummary(tf15, tf1h, false, "FRESH")

        val ctor = CanonicalDecisionSnapshot::class.java.declaredConstructors.single()
        ctor.isAccessible = true
        return ctor.newInstance(
            id,
            "PEPEUSDT",
            status,
            if (status == SetupStatus.READY || status == SetupStatus.WATCH) MarketDirection.LONG else MarketDirection.NONE,
            0,
            target3,
            target4,
            resistance,
            evidence,
            listOf("TEST_CANONICAL"),
            1_000L,
            900L,
            "TEST_ENGINE",
            "TEST_POLICY",
            "TEST_REGISTRY",
            "TEST_CALIBRATION",
            0L,
            1L
        ) as CanonicalDecisionSnapshot
    }

    @Test
    fun ALT_CAN_001_staleCanonicalSnapshotIsSuppressed() {
        val decision = AlertTransitionEngineV2.evaluateCanonical(
            previous = AlertTransitionEngineV2.initial(),
            current = snapshot(SetupStatus.READY),
            freshness = Freshness.STALE,
            nowMs = 1_100L
        )
        assertFalse(decision.emit)
        assertEquals("STALE_CANONICAL_SNAPSHOT", decision.reasonCode)
        assertEquals(null, decision.nextMemory.lastStatus)
    }

    @Test
    fun ALT_CAN_002_freshCanonicalReadyCanEmit() {
        val decision = AlertTransitionEngineV2.evaluateCanonical(
            previous = AlertMemory(SetupStatus.WATCH, "old", null, null),
            current = snapshot(SetupStatus.READY),
            freshness = Freshness.FRESH,
            nowMs = 1_100L
        )
        assertTrue(decision.emit)
        assertEquals(AlertKind.READY, decision.kind)
    }

    @Test
    fun ALT_CAN_003_missingRestartMemoryPrimesFirstReadyWithoutEmit() {
        val restore = AlertMemoryPersistencePolicy.restore(null, nowMs = 1_100L)
        val first = AlertTransitionEngineV2.evaluateAfterRestore(
            restore = restore,
            current = snapshot(SetupStatus.READY, "restart-ready"),
            freshness = Freshness.FRESH,
            nowMs = 1_100L
        )
        assertFalse(first.emit)
        assertEquals("STARTUP_PRIME_NO_ALERT", first.reasonCode)
        assertEquals(SetupStatus.READY, first.nextMemory.lastStatus)
    }

    @Test
    fun ALT_CAN_004_staleRestartSnapshotDoesNotPrimeAsCurrent() {
        val restore = AlertMemoryPersistencePolicy.restore(null, nowMs = 1_100L)
        val first = AlertTransitionEngineV2.evaluateAfterRestore(
            restore = restore,
            current = snapshot(SetupStatus.READY, "stale-restart"),
            freshness = Freshness.STALE,
            nowMs = 1_100L
        )
        assertFalse(first.emit)
        assertEquals("STALE_CANONICAL_SNAPSHOT", first.reasonCode)
        assertEquals(null, first.nextMemory.lastStatus)
    }
}
