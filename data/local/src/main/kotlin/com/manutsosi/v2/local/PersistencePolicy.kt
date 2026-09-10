package com.manutsosi.v2.local

import com.manutsosi.v2.model.Timeframe
import kotlin.math.ceil

object DatabaseVersionPolicy {
    const val CURRENT_SCHEMA_VERSION: Int = 1
    const val ALLOW_DESTRUCTIVE_MIGRATION: Boolean = false
}

object PersistenceRetentionPolicy {
    // Infrastructure bound only; this is NOT a Market Engine warm-up/calibration window.
    const val MAX_DIAGNOSTIC_BARS_PER_SYMBOL_TIMEFRAME: Int = 2048
    fun keepCount(requested: Int = MAX_DIAGNOSTIC_BARS_PER_SYMBOL_TIMEFRAME): Int =
        requested.coerceIn(64, MAX_DIAGNOSTIC_BARS_PER_SYMBOL_TIMEFRAME)
}

data class RecoveryFetchPlan(
    val expectedLastClosedOpenTimeMs: Long,
    val startTimeMs: Long?,
    val requiredBars: Long,
    val requiredPages: Int,
    val bootstrap: Boolean,
    val aligned: Boolean,
    val canCompleteWithinBound: Boolean
)

object RecoveryFetchPlanner {
    const val DEFAULT_BOOTSTRAP_BARS = 64
    const val PAGE_SIZE = 1000
    const val MAX_PAGES_PER_RUN = 8

    fun expectedLastClosedOpenTimeMs(serverTimeMs: Long, timeframe: Timeframe): Long {
        require(serverTimeMs >= 0)
        val currentOpen = (serverTimeMs / timeframe.millis) * timeframe.millis
        return currentOpen - timeframe.millis
    }

    fun plan(
        lastKnownClosedOpenTimeMs: Long?,
        serverTimeMs: Long,
        timeframe: Timeframe,
        bootstrapBars: Int = DEFAULT_BOOTSTRAP_BARS,
        pageSize: Int = PAGE_SIZE,
        maxPages: Int = MAX_PAGES_PER_RUN
    ): RecoveryFetchPlan {
        require(bootstrapBars > 0)
        require(pageSize in 1..1000)
        require(maxPages > 0)
        val step = timeframe.millis
        val expected = expectedLastClosedOpenTimeMs(serverTimeMs, timeframe)
        if (expected < 0) {
            return RecoveryFetchPlan(expected, null, 0, 0, false, true, false)
        }
        if (lastKnownClosedOpenTimeMs == null) {
            val bars = bootstrapBars.coerceAtMost(pageSize * maxPages)
            val start = (expected - (bars - 1L) * step).coerceAtLeast(0L)
            val required = ((expected - start) / step) + 1L
            val pages = ceil(required.toDouble() / pageSize).toInt()
            return RecoveryFetchPlan(expected, start, required, pages, true, true, pages <= maxPages)
        }
        val aligned = lastKnownClosedOpenTimeMs % step == 0L
        if (!aligned) {
            return RecoveryFetchPlan(expected, null, 0, 0, false, false, false)
        }
        if (lastKnownClosedOpenTimeMs >= expected) {
            return RecoveryFetchPlan(expected, null, 0, 0, false, true, true)
        }
        val required = (expected - lastKnownClosedOpenTimeMs) / step
        val pages = ceil(required.toDouble() / pageSize).toInt()
        return RecoveryFetchPlan(
            expectedLastClosedOpenTimeMs = expected,
            startTimeMs = lastKnownClosedOpenTimeMs + step,
            requiredBars = required,
            requiredPages = pages,
            bootstrap = false,
            aligned = true,
            canCompleteWithinBound = pages <= maxPages
        )
    }
}

object RecoveryCheckpointPolicy {
    fun mayAdvance(aligned: Boolean, unresolvedGaps: Int, highestPersistedOpenTimeMs: Long?, expectedLastClosedOpenTimeMs: Long): Boolean =
        aligned && unresolvedGaps == 0 && highestPersistedOpenTimeMs != null && highestPersistedOpenTimeMs >= expectedLastClosedOpenTimeMs
}

object StoredEvidencePolicy {
    // Persisted transport evidence is historical evidence only, never proof of current market health.
    fun mayPresentAsCurrent(@Suppress("UNUSED_PARAMETER") capturedAtMs: Long): Boolean = false
}
