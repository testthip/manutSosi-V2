package com.manutsosi.v2.local

import com.manutsosi.v2.model.Timeframe
import org.junit.Assert.*
import org.junit.Test

class PersistencePolicyTest {
    @Test fun DB_001_schema_starts_at_version_one() {
        assertEquals(1, DatabaseVersionPolicy.CURRENT_SCHEMA_VERSION)
    }

    @Test fun DB_002_destructive_migration_is_forbidden() {
        assertFalse(DatabaseVersionPolicy.ALLOW_DESTRUCTIVE_MIGRATION)
    }

    @Test fun DB_003_bootstrap_plan_is_bounded() {
        val p = RecoveryFetchPlanner.plan(null, 10_000_000L, Timeframe.M15)
        assertTrue(p.bootstrap)
        assertTrue(p.requiredBars <= RecoveryFetchPlanner.DEFAULT_BOOTSTRAP_BARS)
        assertTrue(p.canCompleteWithinBound)
    }

    @Test fun DB_004_incremental_recovery_starts_after_last_known() {
        val step = Timeframe.M15.millis
        val server = step * 100
        val last = step * 95
        val p = RecoveryFetchPlanner.plan(last, server, Timeframe.M15)
        assertEquals(last + step, p.startTimeMs)
        assertEquals(4L, p.requiredBars)
    }

    @Test fun DB_005_over_bound_recovery_fails_closed() {
        val step = Timeframe.M15.millis
        val expectedBars = RecoveryFetchPlanner.PAGE_SIZE * RecoveryFetchPlanner.MAX_PAGES_PER_RUN + 10L
        val last = step * 10
        val server = last + (expectedBars + 1L) * step
        val p = RecoveryFetchPlanner.plan(last, server, Timeframe.M15)
        assertFalse(p.canCompleteWithinBound)
    }

    @Test fun DB_006_misaligned_checkpoint_fails_closed() {
        val p = RecoveryFetchPlanner.plan(123L, 20_000_000L, Timeframe.M15)
        assertFalse(p.aligned)
        assertFalse(p.canCompleteWithinBound)
    }

    @Test fun DB_007_current_interval_is_not_counted_as_closed() {
        val step = Timeframe.H1.millis
        val server = step * 50 + step / 2
        assertEquals(step * 49, RecoveryFetchPlanner.expectedLastClosedOpenTimeMs(server, Timeframe.H1))
    }

    @Test fun DB_008_persisted_smoke_is_never_current_health() {
        assertFalse(StoredEvidencePolicy.mayPresentAsCurrent(System.currentTimeMillis()))
    }

    @Test fun DB_009_retention_is_bounded_and_has_minimum() {
        assertEquals(64, PersistenceRetentionPolicy.keepCount(1))
        assertEquals(PersistenceRetentionPolicy.MAX_DIAGNOSTIC_BARS_PER_SYMBOL_TIMEFRAME, PersistenceRetentionPolicy.keepCount(Int.MAX_VALUE))
    }

    @Test fun DB_010_zero_gap_plan_is_complete_without_fetch() {
        val step = Timeframe.M15.millis
        val server = step * 20 + 1
        val expected = RecoveryFetchPlanner.expectedLastClosedOpenTimeMs(server, Timeframe.M15)
        val p = RecoveryFetchPlanner.plan(expected, server, Timeframe.M15)
        assertEquals(0L, p.requiredBars)
        assertNull(p.startTimeMs)
        assertTrue(p.canCompleteWithinBound)
    }
    @Test fun DB_011_checkpoint_advances_only_after_gap_free_verification() {
        assertFalse(RecoveryCheckpointPolicy.mayAdvance(true, 1, 10L, 10L))
        assertFalse(RecoveryCheckpointPolicy.mayAdvance(true, 0, 9L, 10L))
        assertFalse(RecoveryCheckpointPolicy.mayAdvance(false, 0, 10L, 10L))
        assertTrue(RecoveryCheckpointPolicy.mayAdvance(true, 0, 10L, 10L))
    }
}
