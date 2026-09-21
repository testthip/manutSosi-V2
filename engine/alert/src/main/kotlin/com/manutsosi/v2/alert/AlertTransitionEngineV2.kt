package com.manutsosi.v2.alert

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.market.CanonicalDecisionSnapshot
import com.manutsosi.v2.model.SetupStatus

enum class AlertKind { READY, INVALIDATED, BLOCKED, WATCH_CHANGE }

data class AlertPolicyV2(
    val version: String = "P3G_ALERT_V2",
    val readyCooldownMs: Long = 15 * 60_000L,
    val watchCooldownMs: Long = 30 * 60_000L
) {
    init {
        require(version.isNotBlank())
        require(readyCooldownMs >= 0L)
        require(watchCooldownMs >= 0L)
    }
}

internal data class AlertMarketView(
    val symbol: String,
    val snapshotId: String,
    val setupStatus: SetupStatus,
    val evaluatedAtMs: Long
) {
    init {
        require(symbol.isNotBlank())
        require(snapshotId.isNotBlank())
        require(evaluatedAtMs >= 0L)
    }
}

data class AlertMemory(
    val lastStatus: SetupStatus?,
    val lastSnapshotId: String?,
    val lastReadyEmittedAtMs: Long?,
    val lastWatchEmittedAtMs: Long?
)

data class AlertDecision(
    val emit: Boolean,
    val kind: AlertKind?,
    val dedupeKey: String?,
    val nextMemory: AlertMemory,
    val reasonCode: String
)

object AlertTransitionEngineV2 {

    fun initial() = AlertMemory(null, null, null, null)

    fun evaluateCanonical(
        previous: AlertMemory,
        current: CanonicalDecisionSnapshot,
        freshness: Freshness,
        nowMs: Long,
        policy: AlertPolicyV2 = AlertPolicyV2()
    ): AlertDecision {
        val view = current.toAlertView()
        if (freshness != Freshness.FRESH) {
            return AlertDecision(
                emit = false,
                kind = null,
                dedupeKey = null,
                nextMemory = previous,
                reasonCode = "STALE_CANONICAL_SNAPSHOT"
            )
        }
        return evaluate(previous, view, nowMs, policy)
    }

    fun evaluateAfterRestore(
        restore: AlertMemoryRestore,
        current: CanonicalDecisionSnapshot,
        freshness: Freshness,
        nowMs: Long,
        policy: AlertPolicyV2 = AlertPolicyV2()
    ): AlertDecision {
        if (freshness != Freshness.FRESH) {
            return AlertDecision(
                emit = false,
                kind = null,
                dedupeKey = null,
                nextMemory = restore.memory,
                reasonCode = "STALE_CANONICAL_SNAPSHOT"
            )
        }
        val view = current.toAlertView()
        return if (restore.suppressFirstCanonicalEvaluation) {
            AlertStartupPolicy.primeWithoutEmit(restore, view)
        } else {
            evaluate(restore.memory, view, nowMs, policy)
        }
    }

    private fun CanonicalDecisionSnapshot.toAlertView() = AlertMarketView(
        symbol = symbol,
        snapshotId = snapshotId,
        setupStatus = setupStatus,
        evaluatedAtMs = evaluatedAtMs
    )

    internal fun evaluate(
        previous: AlertMemory,
        current: AlertMarketView,
        nowMs: Long,
        policy: AlertPolicyV2 = AlertPolicyV2()
    ): AlertDecision {
        require(nowMs >= current.evaluatedAtMs)

        val sameSnapshot = previous.lastSnapshotId == current.snapshotId
        if (sameSnapshot && previous.lastStatus == current.setupStatus) {
            return noEmit(previous, current, "DUPLICATE_SNAPSHOT")
        }

        val prior = previous.lastStatus
        val nextBase = previous.copy(
            lastStatus = current.setupStatus,
            lastSnapshotId = current.snapshotId
        )

        if (current.setupStatus == SetupStatus.READY && prior != SetupStatus.READY) {
            val last = previous.lastReadyEmittedAtMs
            val cooled = last == null || nowMs - last >= policy.readyCooldownMs
            if (cooled) {
                return AlertDecision(
                    emit = true,
                    kind = AlertKind.READY,
                    dedupeKey = "${current.symbol}|READY|${current.snapshotId}",
                    nextMemory = nextBase.copy(lastReadyEmittedAtMs = nowMs),
                    reasonCode = "ENTERED_READY"
                )
            }
            return AlertDecision(false, null, null, nextBase, "READY_COOLDOWN")
        }

        if (prior == SetupStatus.READY && current.setupStatus != SetupStatus.READY) {
            return AlertDecision(
                emit = true,
                kind = AlertKind.INVALIDATED,
                dedupeKey = "${current.symbol}|INVALIDATED|${current.snapshotId}",
                nextMemory = nextBase,
                reasonCode = "LEFT_READY"
            )
        }

        if (current.setupStatus == SetupStatus.BLOCKED && prior != SetupStatus.BLOCKED) {
            return AlertDecision(
                emit = true,
                kind = AlertKind.BLOCKED,
                dedupeKey = "${current.symbol}|BLOCKED|${current.snapshotId}",
                nextMemory = nextBase,
                reasonCode = "ENTERED_BLOCKED"
            )
        }

        if (current.setupStatus == SetupStatus.WATCH && prior != SetupStatus.WATCH) {
            val last = previous.lastWatchEmittedAtMs
            val cooled = last == null || nowMs - last >= policy.watchCooldownMs
            if (cooled) {
                return AlertDecision(
                    emit = true,
                    kind = AlertKind.WATCH_CHANGE,
                    dedupeKey = "${current.symbol}|WATCH|${current.snapshotId}",
                    nextMemory = nextBase.copy(lastWatchEmittedAtMs = nowMs),
                    reasonCode = "ENTERED_WATCH"
                )
            }
            return AlertDecision(false, null, null, nextBase, "WATCH_COOLDOWN")
        }

        return AlertDecision(false, null, null, nextBase, "NO_ALERT_TRANSITION")
    }

    private fun noEmit(
        previous: AlertMemory,
        current: AlertMarketView,
        reason: String
    ) = AlertDecision(
        emit = false,
        kind = null,
        dedupeKey = null,
        nextMemory = previous.copy(
            lastStatus = current.setupStatus,
            lastSnapshotId = current.snapshotId
        ),
        reasonCode = reason
    )
}
