package com.manutsosi.v2.contracts

import com.manutsosi.v2.model.*
import kotlin.math.min

enum class NetworkPriority { P0_RECOVERY, P1_CANONICAL, P2_DISCOVERY, P3_NONCRITICAL }
enum class BudgetPressure { NORMAL, PRESSURED, CRITICAL, EXHAUSTED, BACKING_OFF }

data class BudgetWindow(
    val limit: Int,
    val used: Int,
    /** Capacity reserved exclusively for P0 recovery so P1/P2/P3 cannot starve recovery. */
    val reservedForRecovery: Int,
    val resetAtMs: Long
) {
    init { require(limit > 0); require(used in 0..limit); require(reservedForRecovery in 0..limit) }
    val remaining: Int get() = limit - used
    val nonRecoveryCapacity: Int get() = (remaining - reservedForRecovery).coerceAtLeast(0)
}

object BudgetAdmissionPolicy {
    fun allowed(window: BudgetWindow, pressure: BudgetPressure, priority: NetworkPriority, cost: Int = 1): Boolean {
        require(cost > 0)
        if (pressure == BudgetPressure.EXHAUSTED || pressure == BudgetPressure.BACKING_OFF) return false
        if (cost > window.remaining) return false
        return when (priority) {
            NetworkPriority.P0_RECOVERY -> true
            NetworkPriority.P1_CANONICAL -> cost <= window.nonRecoveryCapacity
            NetworkPriority.P2_DISCOVERY -> pressure != BudgetPressure.CRITICAL && cost <= window.nonRecoveryCapacity
            NetworkPriority.P3_NONCRITICAL -> pressure == BudgetPressure.NORMAL && cost <= window.nonRecoveryCapacity
        }
    }
}

data class BackoffState(val attempt: Int, val retryAtMs: Long) {
    init { require(attempt >= 0) }
}

object BackoffPolicy {
    fun on429(nowMs: Long, previous: BackoffState?, retryAfterMs: Long?, jitterMs: Long = 0L): BackoffState {
        require(jitterMs in 0L..1_000L)
        val attempt = (previous?.attempt ?: 0) + 1
        val exponential = min(60_000L, 1_000L * (1L shl min(attempt - 1, 5)))
        val delay = maxOf(retryAfterMs ?: 0L, exponential) + jitterMs
        return BackoffState(attempt, nowMs + delay)
    }
    fun pressure(nowMs: Long, state: BackoffState?): BudgetPressure =
        if (state != null && nowMs < state.retryAtMs) BudgetPressure.BACKING_OFF else BudgetPressure.NORMAL
}


class ReconnectSingleFlight {
    private var activeGeneration: Long? = null
    @Synchronized fun tryBegin(generation: Long): Boolean {
        if (activeGeneration != null) return false
        activeGeneration = generation
        return true
    }
    @Synchronized fun finish(generation: Long): Boolean {
        if (activeGeneration != generation) return false
        activeGeneration = null
        return true
    }
    @Synchronized fun isActive(): Boolean = activeGeneration != null
}

enum class DerivedMetricState { VALID, REBUILD_REQUIRED, REBUILDING, INSUFFICIENT_HISTORY, STALE_VERSION, INVALID_SOURCE }
data class DerivedMetricIdentity(val metricId: String, val algorithmVersion: String, val windowVersion: String, val sourceDataVersion: String)
data class DerivedMetricValue(val identity: DerivedMetricIdentity, val symbol: String, val timeframe: Timeframe, val computedThroughMs: Long, val value: Double?, val state: DerivedMetricState)

object MetricVersionPolicy {
    fun classify(stored: DerivedMetricIdentity, required: DerivedMetricIdentity) = if (stored == required) DerivedMetricState.VALID else DerivedMetricState.STALE_VERSION
    fun batchCompatible(values: List<DerivedMetricValue>): Boolean = values.isEmpty() || values.map { it.identity }.distinct().size == 1
}

data class RebuildCheckpoint(val rebuildId: String, val targetIdentity: DerivedMetricIdentity, val expectedStartMs: Long, val expectedEndMs: Long, val completedThroughMs: Long?, val complete: Boolean) {
    fun mayActivate(): Boolean = complete && completedThroughMs != null && completedThroughMs >= expectedEndMs
}

object RebuildVisibilityPolicy {
    fun visibleAsValid(value: DerivedMetricValue, checkpoint: RebuildCheckpoint?): Boolean =
        value.state == DerivedMetricState.VALID && (checkpoint == null || (checkpoint.targetIdentity != value.identity) || checkpoint.mayActivate())
}

class RebuildRegistry {
    private val active = mutableMapOf<DerivedMetricIdentity, String>()
    @Synchronized fun begin(identity: DerivedMetricIdentity, rebuildId: String): Boolean = if (active.containsKey(identity)) false else { active[identity] = rebuildId; true }
    @Synchronized fun finish(identity: DerivedMetricIdentity, rebuildId: String): Boolean = if (active[identity] == rebuildId) { active.remove(identity); true } else false
}

data class CandleRetention(val timeframe: Timeframe, val maxBarsPerSymbol: Int, val minimumRequiredBars: Int) { init { require(minimumRequiredBars > 0); require(maxBarsPerSymbol >= minimumRequiredBars) } }
data class RetentionPolicy(val policyVersion: String, val candlePolicies: Map<Timeframe, CandleRetention>)

enum class RetentionReferenceKind { ACTIVE_POSITION, AUDIT_ACCOUNTING, RECOVERY_CHECKPOINT, ALERT_DEDUPE }
data class RetentionReference(val key: CandleKey, val kind: RetentionReferenceKind)
object RetentionPrunePolicy {
    fun mayPrune(key: CandleKey, ageExpired: Boolean, protectedReferences: Set<RetentionReference>): Boolean =
        ageExpired && protectedReferences.none { it.key == key }
}

sealed interface MigrationResult { data object Success: MigrationResult; data class FailedSafe(val reason: String): MigrationResult; data object DestructiveBlocked: MigrationResult }
object MigrationPolicy {
    fun resolve(explicitMigrationAvailable: Boolean, auditSensitiveDataPresent: Boolean): MigrationResult = when {
        explicitMigrationAvailable -> MigrationResult.Success
        auditSensitiveDataPresent -> MigrationResult.DestructiveBlocked
        else -> MigrationResult.FailedSafe("explicit migration required")
    }
}

enum class Freshness { FRESH, AGING, STALE, UNKNOWN }
data class FreshnessThreshold(val agingAfterIntervals: Int = 1, val staleAfterIntervals: Int = 2) { init { require(agingAfterIntervals >= 0); require(staleAfterIntervals > agingAfterIntervals) } }
object FreshnessPolicy {
    fun classify(nowMs: Long, computedThroughMs: Long?, timeframe: Timeframe, threshold: FreshnessThreshold = FreshnessThreshold()): Freshness {
        if (computedThroughMs == null || computedThroughMs > nowMs) return Freshness.UNKNOWN
        val age = nowMs - computedThroughMs
        return when {
            age < timeframe.millis * threshold.agingAfterIntervals -> Freshness.FRESH
            age < timeframe.millis * threshold.staleAfterIntervals -> Freshness.AGING
            else -> Freshness.STALE
        }
    }
}

enum class RecoveryState { NOT_REQUIRED, RECOVERY_REQUIRED, RECONCILING, DEGRADED, ACTIVE }
data class MissingCandleWindow(val symbol: String, val timeframe: Timeframe, val firstOpenTimeMs: Long, val lastOpenTimeMs: Long, val count: Int)

object CandleGapPolicy {
    fun detect(
        symbol: String,
        timeframe: Timeframe,
        lastKnownOpenTimeMs: Long,
        expectedLastClosedOpenTimeMs: Long,
        authoritativeClosedOpenTimes: List<Long>
    ): List<MissingCandleWindow> {
        val step = timeframe.millis
        require(expectedLastClosedOpenTimeMs >= lastKnownOpenTimeMs)
        val ordered = authoritativeClosedOpenTimes.distinct().sorted()
            .filter { it > lastKnownOpenTimeMs && it <= expectedLastClosedOpenTimeMs }
        val gaps = mutableListOf<MissingCandleWindow>()
        var expected = lastKnownOpenTimeMs + step
        for (actual in ordered) {
            if (actual > expected) {
                val count = ((actual - expected) / step).toInt()
                gaps += MissingCandleWindow(symbol, timeframe, expected, actual - step, count)
            }
            if (actual >= expected) expected = actual + step
        }
        if (expected <= expectedLastClosedOpenTimeMs) {
            val count = (((expectedLastClosedOpenTimeMs - expected) / step) + 1).toInt()
            gaps += MissingCandleWindow(symbol, timeframe, expected, expectedLastClosedOpenTimeMs, count)
        }
        return gaps
    }
}

class CandleIdempotencySet {
    private val seen = mutableSetOf<CandleKey>()
    @Synchronized fun accept(key: CandleKey): Boolean = seen.add(key)
}

object CanonicalEvaluationGate {
    fun mayEvaluate(recoveryState: RecoveryState, unresolvedGaps: Int, freshness: Freshness): Boolean =
        recoveryState == RecoveryState.ACTIVE && unresolvedGaps == 0 && freshness == Freshness.FRESH
}

object RecoveryTransitionPolicy {
    fun onAppForeground(previousSessionIncomplete: Boolean): RecoveryState = if (previousSessionIncomplete) RecoveryState.RECOVERY_REQUIRED else RecoveryState.NOT_REQUIRED
    fun beginReconcile(current: RecoveryState): RecoveryState = when (current) {
        RecoveryState.NOT_REQUIRED, RecoveryState.RECOVERY_REQUIRED, RecoveryState.DEGRADED -> RecoveryState.RECONCILING
        else -> current
    }
    fun onReconcileResult(current: RecoveryState, gapsResolved: Boolean, networkOk: Boolean): RecoveryState =
        if (current != RecoveryState.RECONCILING) RecoveryState.DEGRADED
        else if (networkOk && gapsResolved) RecoveryState.ACTIVE else RecoveryState.DEGRADED
    fun onBudgetReset(current: RecoveryState): RecoveryState = if (current == RecoveryState.DEGRADED || current == RecoveryState.RECOVERY_REQUIRED) RecoveryState.RECONCILING else current
}

data class RestoredDecisionState(val setupStatus: SetupStatus, val freshness: Freshness, val recoveryState: RecoveryState) {
    fun mayPresentAsCurrentReady() = setupStatus == SetupStatus.READY && freshness == Freshness.FRESH && recoveryState == RecoveryState.ACTIVE
}
