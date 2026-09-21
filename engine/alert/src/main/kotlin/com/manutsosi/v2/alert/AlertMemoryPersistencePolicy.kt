package com.manutsosi.v2.alert

import com.manutsosi.v2.model.SetupStatus

enum class AlertMemoryTrust { TRUSTED, MISSING, EXPIRED, INVALID }

data class PersistedAlertMemory(
    val version: Int,
    val lastStatus: String?,
    val lastSnapshotId: String?,
    val lastReadyEmittedAtMs: Long?,
    val lastWatchEmittedAtMs: Long?,
    val savedAtMs: Long
) {
    init {
        require(version >= 1)
        require(savedAtMs >= 0L)
        require(lastReadyEmittedAtMs == null || lastReadyEmittedAtMs >= 0L)
        require(lastWatchEmittedAtMs == null || lastWatchEmittedAtMs >= 0L)
    }
}

data class AlertMemoryRestore(
    val memory: AlertMemory,
    val trust: AlertMemoryTrust,
    val suppressFirstCanonicalEvaluation: Boolean
)

object AlertMemoryPersistencePolicy {
    const val VERSION = 1
    const val DEFAULT_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    fun snapshot(memory: AlertMemory, savedAtMs: Long): PersistedAlertMemory {
        require(savedAtMs >= 0L)
        return PersistedAlertMemory(
            version = VERSION,
            lastStatus = memory.lastStatus?.name,
            lastSnapshotId = memory.lastSnapshotId,
            lastReadyEmittedAtMs = memory.lastReadyEmittedAtMs,
            lastWatchEmittedAtMs = memory.lastWatchEmittedAtMs,
            savedAtMs = savedAtMs
        )
    }

    fun restore(
        persisted: PersistedAlertMemory?,
        nowMs: Long,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS
    ): AlertMemoryRestore {
        require(nowMs >= 0L)
        require(maxAgeMs >= 0L)

        if (persisted == null) {
            return untrusted(AlertMemoryTrust.MISSING)
        }
        if (persisted.version != VERSION || persisted.savedAtMs > nowMs) {
            return untrusted(AlertMemoryTrust.INVALID)
        }
        if (nowMs - persisted.savedAtMs > maxAgeMs) {
            return untrusted(AlertMemoryTrust.EXPIRED)
        }

        val status = persisted.lastStatus?.let {
            runCatching { SetupStatus.valueOf(it) }.getOrNull()
                ?: return untrusted(AlertMemoryTrust.INVALID)
        }

        return AlertMemoryRestore(
            memory = AlertMemory(
                lastStatus = status,
                lastSnapshotId = persisted.lastSnapshotId,
                lastReadyEmittedAtMs = persisted.lastReadyEmittedAtMs,
                lastWatchEmittedAtMs = persisted.lastWatchEmittedAtMs
            ),
            trust = AlertMemoryTrust.TRUSTED,
            suppressFirstCanonicalEvaluation = false
        )
    }

    private fun untrusted(trust: AlertMemoryTrust) = AlertMemoryRestore(
        memory = AlertTransitionEngineV2.initial(),
        trust = trust,
        suppressFirstCanonicalEvaluation = true
    )
}

object AlertStartupPolicy {
    internal fun primeWithoutEmit(
        restore: AlertMemoryRestore,
        current: AlertMarketView
    ): AlertDecision {
        require(restore.suppressFirstCanonicalEvaluation)
        return AlertDecision(
            emit = false,
            kind = null,
            dedupeKey = null,
            nextMemory = restore.memory.copy(
                lastStatus = current.setupStatus,
                lastSnapshotId = current.snapshotId
            ),
            reasonCode = "STARTUP_PRIME_NO_ALERT"
        )
    }
}
