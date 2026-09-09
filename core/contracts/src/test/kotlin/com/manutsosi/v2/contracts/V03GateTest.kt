package com.manutsosi.v2.contracts

import com.manutsosi.v2.model.*
import kotlin.test.*

class V03GateTest {
    private val tf = Timeframe.M15
    private fun window(used: Int, reserve: Int = 10) = BudgetWindow(100, used, reserve, 10_000)
    private val id1 = DerivedMetricIdentity("rvol", "a1", "w1", "s1")
    private val id2 = DerivedMetricIdentity("rvol", "a1", "w2", "s1")

    @Test fun BUD_001_normal_allows_all_tiers() { NetworkPriority.entries.forEach { assertTrue(BudgetAdmissionPolicy.allowed(window(0), BudgetPressure.NORMAL, it)) } }
    @Test fun BUD_002_pressured_defers_p3() { assertFalse(BudgetAdmissionPolicy.allowed(window(20), BudgetPressure.PRESSURED, NetworkPriority.P3_NONCRITICAL)); assertTrue(BudgetAdmissionPolicy.allowed(window(20), BudgetPressure.PRESSURED, NetworkPriority.P2_DISCOVERY)) }
    @Test fun BUD_003_critical_allows_p0_and_nonreserved_p1_only() { assertTrue(BudgetAdmissionPolicy.allowed(window(50), BudgetPressure.CRITICAL, NetworkPriority.P0_RECOVERY)); assertTrue(BudgetAdmissionPolicy.allowed(window(50), BudgetPressure.CRITICAL, NetworkPriority.P1_CANONICAL)); assertFalse(BudgetAdmissionPolicy.allowed(window(50), BudgetPressure.CRITICAL, NetworkPriority.P2_DISCOVERY)) }
    @Test fun BUD_004_exhausted_blocks_every_request() { NetworkPriority.entries.forEach { assertFalse(BudgetAdmissionPolicy.allowed(window(100,0), BudgetPressure.EXHAUSTED, it)) } }
    @Test fun BUD_005_429_enters_backoff() { val b=BackoffPolicy.on429(1_000,null,5_000); assertEquals(BudgetPressure.BACKING_OFF, BackoffPolicy.pressure(2_000,b)) }
    @Test fun BUD_006_repeated_429_increases_delay_and_supports_bounded_jitter() { val a=BackoffPolicy.on429(0,null,null,100); val b=BackoffPolicy.on429(0,a,null,200); assertTrue(b.retryAtMs > a.retryAtMs); assertFails { BackoffPolicy.on429(0,null,null,1001) } }
    @Test fun BUD_007_p3_cannot_consume_reserved_critical_capacity() { assertFalse(BudgetAdmissionPolicy.allowed(window(89,10), BudgetPressure.NORMAL, NetworkPriority.P3_NONCRITICAL, 2)); assertTrue(BudgetAdmissionPolicy.allowed(window(89,10), BudgetPressure.NORMAL, NetworkPriority.P0_RECOVERY, 2)) }
    @Test fun BUD_008_p1_p2_cannot_consume_p0_recovery_reserve() { assertFalse(BudgetAdmissionPolicy.allowed(window(90,10), BudgetPressure.CRITICAL, NetworkPriority.P1_CANONICAL)); assertFalse(BudgetAdmissionPolicy.allowed(window(90,10), BudgetPressure.PRESSURED, NetworkPriority.P2_DISCOVERY)); assertTrue(BudgetAdmissionPolicy.allowed(window(90,10), BudgetPressure.CRITICAL, NetworkPriority.P0_RECOVERY)) }
    @Test fun BUD_009_reconnect_is_single_flight() { val f=ReconnectSingleFlight(); assertTrue(f.tryBegin(1)); assertFalse(f.tryBegin(2)); assertFalse(f.finish(2)); assertTrue(f.finish(1)); assertTrue(f.tryBegin(2)) }
    @Test fun BUD_010_authoritative_reset_time_releases_backoff() { val b=BackoffState(2,5000); assertEquals(BudgetPressure.BACKING_OFF,BackoffPolicy.pressure(4999,b)); assertEquals(BudgetPressure.NORMAL,BackoffPolicy.pressure(5000,b)) }

    @Test fun RET_001_retention_policy_rejects_too_small_max() { assertFails { CandleRetention(tf, 9, 10) } }
    @Test fun RET_002_protected_reference_blocks_pruning_even_when_old() { val key=CandleKey("PEPE",tf,0); val refs=setOf(RetentionReference(key,RetentionReferenceKind.ACTIVE_POSITION)); assertFalse(RetentionPrunePolicy.mayPrune(key,true,refs)); assertTrue(RetentionPrunePolicy.mayPrune(key,true,emptySet())) }
    @Test fun RET_003_version_change_marks_stale() { assertEquals(DerivedMetricState.STALE_VERSION, MetricVersionPolicy.classify(id1,id2)) }
    @Test fun RET_004_matching_version_can_be_valid() { assertEquals(DerivedMetricState.VALID, MetricVersionPolicy.classify(id1,id1)) }
    @Test fun RET_005_insufficient_history_is_explicit_state() { assertNotEquals(DerivedMetricState.VALID, DerivedMetricState.INSUFFICIENT_HISTORY) }
    @Test fun RET_006_partial_rebuild_not_visible_as_valid() { val v=DerivedMetricValue(id1,"PEPE",tf,100,1.0,DerivedMetricState.VALID); val cp=RebuildCheckpoint("r1",id1,0,200,100,false); assertFalse(RebuildVisibilityPolicy.visibleAsValid(v,cp)) }
    @Test fun RET_007_rebuild_can_activate_only_when_complete_through_end() { val cp=RebuildCheckpoint("r1",id1,0,200,200,true); assertTrue(cp.mayActivate()) }
    @Test fun RET_008_mixed_versions_rejected_for_batch_composition() { val a=DerivedMetricValue(id1,"A",tf,1,1.0,DerivedMetricState.VALID); val b=DerivedMetricValue(id2,"B",tf,1,1.0,DerivedMetricState.VALID); assertFalse(MetricVersionPolicy.batchCompatible(listOf(a,b))) }
    @Test fun RET_009_explicit_migration_is_required_for_success() { assertIs<MigrationResult.Success>(MigrationPolicy.resolve(true,true)); assertIs<MigrationResult.FailedSafe>(MigrationPolicy.resolve(false,false)) }
    @Test fun RET_010_destructive_migration_is_blocked_when_audit_data_exists() { assertIs<MigrationResult.DestructiveBlocked>(MigrationPolicy.resolve(false,true)) }
    @Test fun RET_011_concurrent_rebuild_for_same_identity_is_rejected() { val r=RebuildRegistry(); assertTrue(r.begin(id1,"a")); assertFalse(r.begin(id1,"b")); assertTrue(r.finish(id1,"a")) }

    @Test fun REC_001_incomplete_session_requires_recovery() { assertEquals(RecoveryState.RECOVERY_REQUIRED, RecoveryTransitionPolicy.onAppForeground(true)) }
    @Test fun REC_002_only_reconciling_no_gap_state_can_return_active() { assertEquals(RecoveryState.ACTIVE, RecoveryTransitionPolicy.onReconcileResult(RecoveryState.RECONCILING,true,true)); assertEquals(RecoveryState.DEGRADED, RecoveryTransitionPolicy.onReconcileResult(RecoveryState.NOT_REQUIRED,true,true)) }
    @Test fun REC_003_gap_detector_finds_internal_and_trailing_missing_closed_candles() { val step=tf.millis; val gaps=CandleGapPolicy.detect("PEPE",tf,0,7*step,listOf(step,5*step)); assertEquals(2,gaps.size); assertEquals(3,gaps[0].count); assertEquals(2,gaps[1].count) }
    @Test fun REC_004_recovered_candle_key_is_idempotent() { val s=CandleIdempotencySet(); val k=CandleKey("PEPE",tf,0); assertTrue(s.accept(k)); assertFalse(s.accept(k)) }
    @Test fun REC_005_unresolved_gap_blocks_canonical_evaluation() { assertFalse(CanonicalEvaluationGate.mayEvaluate(RecoveryState.ACTIVE,1,Freshness.FRESH)) }
    @Test fun REC_006_stale_ready_cannot_present_as_current_ready() { assertFalse(RestoredDecisionState(SetupStatus.READY,Freshness.STALE,RecoveryState.ACTIVE).mayPresentAsCurrentReady()) }
    @Test fun REC_010_network_failure_during_recovery_remains_degraded() { assertEquals(RecoveryState.DEGRADED,RecoveryTransitionPolicy.onReconcileResult(RecoveryState.RECONCILING,false,false)) }
    @Test fun REC_011_budget_reset_resumes_reconciliation() { assertEquals(RecoveryState.RECONCILING,RecoveryTransitionPolicy.onBudgetReset(RecoveryState.DEGRADED)) }
    @Test fun REC_012_freshness_boundary_is_centralized_and_fail_closed() { val t=tf.millis; assertEquals(Freshness.FRESH,FreshnessPolicy.classify(t,t,tf)); assertEquals(Freshness.AGING,FreshnessPolicy.classify(2*t,t,tf)); assertEquals(Freshness.STALE,FreshnessPolicy.classify(3*t,t,tf)); assertEquals(Freshness.STALE,FreshnessPolicy.classify(4*t,t,tf)); assertEquals(Freshness.UNKNOWN,FreshnessPolicy.classify(t,t+1,tf)) }
    @Test fun REC_013_clean_session_enters_reconciling_before_active() { val start=RecoveryTransitionPolicy.onAppForeground(false); assertEquals(RecoveryState.NOT_REQUIRED,start); val reconciling=RecoveryTransitionPolicy.beginReconcile(start); assertEquals(RecoveryState.RECONCILING,reconciling); assertEquals(RecoveryState.ACTIVE,RecoveryTransitionPolicy.onReconcileResult(reconciling,true,true)) }
}
