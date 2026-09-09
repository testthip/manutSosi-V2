package com.manutsosi.v2.alert

import com.manutsosi.v2.market.MarketDecision
import com.manutsosi.v2.model.SetupStatus
import kotlin.test.*

class RecoveryAlertPolicyTest {
    private fun canonicalFixture(status: SetupStatus, snapshotId: String = "fixture"): MarketDecision {
        val ctor = MarketDecision::class.java.getDeclaredConstructor(
            String::class.java, String::class.java, SetupStatus::class.java, Long::class.javaPrimitiveType
        )
        ctor.isAccessible = true
        return ctor.newInstance(snapshotId, "PEPE", status, 0L)
    }

    private fun primed(status: SetupStatus): RecoveryAlertState =
        RecoveryAlertOrchestrator.reconcile(RecoveryAlertOrchestrator.initial(), canonicalFixture(status, "prime")).nextState

    @Test fun REC_007_ready_to_ready_restore_does_not_duplicate_alert() {
        val out = RecoveryAlertOrchestrator.reconcile(
            RecoveryAlertOrchestrator.enterRecovery(primed(SetupStatus.READY)),
            canonicalFixture(SetupStatus.READY)
        )
        assertFalse(out.emitReady)
    }

    @Test fun REC_008_watch_to_ready_during_downtime_emits_exactly_once() {
        val first = RecoveryAlertOrchestrator.reconcile(
            RecoveryAlertOrchestrator.enterRecovery(primed(SetupStatus.WATCH)),
            canonicalFixture(SetupStatus.READY, "r1")
        )
        assertTrue(first.emitReady)
        val again = RecoveryAlertOrchestrator.reconcile(first.nextState, canonicalFixture(SetupStatus.READY, "r2"))
        assertFalse(again.emitReady)
    }

    @Test fun REC_009_ready_invalidated_during_downtime_is_surfaced() {
        val out = RecoveryAlertOrchestrator.reconcile(
            RecoveryAlertOrchestrator.enterRecovery(primed(SetupStatus.READY)),
            canonicalFixture(SetupStatus.BLOCKED)
        )
        assertTrue(out.emitInvalidation)
    }

    @Test fun REC_014_enter_recovery_preserves_prior_alert_status() {
        val before = primed(SetupStatus.WATCH)
        val suppressed = RecoveryAlertOrchestrator.enterRecovery(before)
        assertEquals(SetupStatus.WATCH, suppressed.lastAlertedStatusBeforeRecovery)
        assertEquals(AlertRecoveryMode.RECOVERY_SUPPRESSED, suppressed.mode)
        val out = RecoveryAlertOrchestrator.reconcile(suppressed, canonicalFixture(SetupStatus.READY, "r3"))
        assertTrue(out.emitReady)
    }
}
