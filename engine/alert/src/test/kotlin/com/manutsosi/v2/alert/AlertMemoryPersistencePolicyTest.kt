package com.manutsosi.v2.alert

import com.manutsosi.v2.model.SetupStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlertMemoryPersistencePolicyTest {

    @Test
    fun ALT_RST_001_trustedRoundTripPreservesDedupeMemory() {
        val memory = AlertMemory(
            lastStatus = SetupStatus.READY,
            lastSnapshotId = "snap-1",
            lastReadyEmittedAtMs = 900L,
            lastWatchEmittedAtMs = 500L
        )
        val persisted = AlertMemoryPersistencePolicy.snapshot(memory, savedAtMs = 1_000L)
        val restored = AlertMemoryPersistencePolicy.restore(persisted, nowMs = 1_100L)
        assertEquals(AlertMemoryTrust.TRUSTED, restored.trust)
        assertFalse(restored.suppressFirstCanonicalEvaluation)
        assertEquals(memory, restored.memory)
    }

    @Test
    fun ALT_RST_002_expiredMemoryIsNotTrusted() {
        val persisted = AlertMemoryPersistencePolicy.snapshot(
            AlertMemory(SetupStatus.READY, "snap-1", 900L, null),
            savedAtMs = 1_000L
        )
        val restored = AlertMemoryPersistencePolicy.restore(
            persisted,
            nowMs = 2_001L,
            maxAgeMs = 1_000L
        )
        assertEquals(AlertMemoryTrust.EXPIRED, restored.trust)
        assertTrue(restored.suppressFirstCanonicalEvaluation)
    }

    @Test
    fun ALT_RST_003_missingMemorySuppressesFirstEvaluation() {
        val restored = AlertMemoryPersistencePolicy.restore(null, nowMs = 1_000L)
        assertEquals(AlertMemoryTrust.MISSING, restored.trust)
        assertTrue(restored.suppressFirstCanonicalEvaluation)
    }

    @Test
    fun ALT_RST_004_invalidStatusFailsClosed() {
        val bad = PersistedAlertMemory(
            version = 1,
            lastStatus = "NOT_A_STATUS",
            lastSnapshotId = "x",
            lastReadyEmittedAtMs = null,
            lastWatchEmittedAtMs = null,
            savedAtMs = 1_000L
        )
        val restored = AlertMemoryPersistencePolicy.restore(bad, nowMs = 1_100L)
        assertEquals(AlertMemoryTrust.INVALID, restored.trust)
        assertTrue(restored.suppressFirstCanonicalEvaluation)
    }

    @Test
    fun ALT_RST_005_untrustedRestartPrimesReadyWithoutDuplicateAlert() {
        val restored = AlertMemoryPersistencePolicy.restore(null, nowMs = 1_000L)
        val primed = AlertStartupPolicy.primeWithoutEmit(
            restored,
            AlertMarketView(
                symbol = "PEPEUSDT",
                snapshotId = "ready-after-restart",
                setupStatus = SetupStatus.READY,
                evaluatedAtMs = 1_000L
            )
        )
        assertFalse(primed.emit)
        assertEquals(SetupStatus.READY, primed.nextMemory.lastStatus)
        assertEquals("STARTUP_PRIME_NO_ALERT", primed.reasonCode)
    }
}
