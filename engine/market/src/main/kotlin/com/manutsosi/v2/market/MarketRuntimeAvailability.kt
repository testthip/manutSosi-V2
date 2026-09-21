package com.manutsosi.v2.market

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.contracts.MarketCandidateHandoff
import com.manutsosi.v2.contracts.RecoveryState

/**
 * Public read-only availability view for callers when canonical Market evaluation
 * cannot run or cannot be promoted. This is NOT a SetupStatus and cannot be used
 * as READY/WATCH/NO_SETUP/BLOCKED.
 */
enum class MarketAvailabilityState { AVAILABLE_FOR_EVALUATION, UNAVAILABLE }

data class MarketAvailabilityView internal constructor(
    val state: MarketAvailabilityState,
    val mayEvaluateTechnicalEvidence: Boolean,
    val canonicalSnapshotAvailable: Boolean,
    val reasonCodes: List<String>,
    val evaluatedAtMs: Long
) {
    init {
        require(reasonCodes.none { it.isBlank() })
        require(evaluatedAtMs >= 0L)
        if (canonicalSnapshotAvailable) {
            require(state == MarketAvailabilityState.AVAILABLE_FOR_EVALUATION)
        }
    }
}

data class MarketAvailabilityInput(
    val recoveryState: RecoveryState,
    val unresolvedGaps: Int,
    val freshness: Freshness,
    val symbolTradable: Boolean,
    val contextRequired: Boolean,
    val contextAvailable: Boolean,
    val contextHardBlocked: Boolean,
    val evaluatedAtMs: Long
) {
    init {
        require(unresolvedGaps >= 0)
        require(evaluatedAtMs >= 0L)
    }
}

/**
 * Current runtime availability is deliberately fail-closed because no authoritative
 * OracleParityEvidence is installed in the runtime wiring yet.
 *
 * The parity state is fixed internally to UNVERIFIED; callers cannot override it.
 */
object MarketRuntimeAvailability {
    fun evaluateCandidate(
        candidate: MarketCandidateHandoff,
        recoveryState: RecoveryState,
        unresolvedGaps: Int,
        symbolTradable: Boolean,
        contextRequired: Boolean,
        contextAvailable: Boolean,
        contextHardBlocked: Boolean,
        evaluatedAtMs: Long
    ): MarketAvailabilityView = evaluate(
        MarketAvailabilityInput(
            recoveryState = recoveryState,
            unresolvedGaps = unresolvedGaps,
            freshness = candidate.freshness,
            symbolTradable = symbolTradable,
            contextRequired = contextRequired,
            contextAvailable = contextAvailable,
            contextHardBlocked = contextHardBlocked,
            evaluatedAtMs = evaluatedAtMs
        )
    )

    fun evaluate(input: MarketAvailabilityInput): MarketAvailabilityView {
        val decision = Rc1MarketPromotionGate.evaluate(
            runtime = RuntimeGateInput(
                recoveryState = input.recoveryState,
                unresolvedGaps = input.unresolvedGaps,
                freshness = input.freshness,
                symbolTradable = input.symbolTradable
            ),
            context = ContextGateInput(
                required = input.contextRequired,
                available = input.contextAvailable,
                hardBlocked = input.contextHardBlocked
            ),
            oracleParity = OracleParityState.UNVERIFIED
        )

        val reasons = decision.reasonCodes.map { it.name }
        return MarketAvailabilityView(
            state = if (decision.mayEvaluateTechnicalEvidence) {
                MarketAvailabilityState.AVAILABLE_FOR_EVALUATION
            } else {
                MarketAvailabilityState.UNAVAILABLE
            },
            mayEvaluateTechnicalEvidence = decision.mayEvaluateTechnicalEvidence,
            canonicalSnapshotAvailable = decision.mayAuthorCanonicalSnapshot,
            reasonCodes = reasons,
            evaluatedAtMs = input.evaluatedAtMs
        )
    }
}
