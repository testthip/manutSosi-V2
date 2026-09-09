package com.manutsosi.v2.alert

import com.manutsosi.v2.market.MarketDecision
import com.manutsosi.v2.model.SetupStatus

enum class AlertRecoveryMode { NORMAL, RECOVERY_SUPPRESSED }

/** State is not caller-authored; only the orchestrator may create a fresh instance. */
data class RecoveryAlertState private constructor(
    val lastAlertedStatusBeforeRecovery: SetupStatus?,
    val mode: AlertRecoveryMode
) {
    companion object {
        internal fun create(last: SetupStatus?, mode: AlertRecoveryMode) = RecoveryAlertState(last, mode)
    }
}

data class RecoveryAlertOutcome(
    val nextState: RecoveryAlertState,
    val emitReady: Boolean,
    val emitInvalidation: Boolean
)

/** Recovery alert decisions require a canonical MarketDecision, never a raw authored SetupStatus. */
object RecoveryAlertOrchestrator {
    fun initial(): RecoveryAlertState = RecoveryAlertState.create(null, AlertRecoveryMode.NORMAL)

    /** Enter recovery without losing the status that was last alert-reconciled before suppression. */
    fun enterRecovery(state: RecoveryAlertState): RecoveryAlertState =
        RecoveryAlertState.create(state.lastAlertedStatusBeforeRecovery, AlertRecoveryMode.RECOVERY_SUPPRESSED)

    fun reconcile(state: RecoveryAlertState, reconciledDecision: MarketDecision): RecoveryAlertOutcome {
        val reconciledStatus = reconciledDecision.setupStatus
        val prior = state.lastAlertedStatusBeforeRecovery
        val emitReady = state.mode == AlertRecoveryMode.RECOVERY_SUPPRESSED && prior != SetupStatus.READY && reconciledStatus == SetupStatus.READY
        val emitInvalidation = state.mode == AlertRecoveryMode.RECOVERY_SUPPRESSED && prior == SetupStatus.READY && reconciledStatus != SetupStatus.READY
        return RecoveryAlertOutcome(
            RecoveryAlertState.create(reconciledStatus, AlertRecoveryMode.NORMAL),
            emitReady,
            emitInvalidation
        )
    }
}
