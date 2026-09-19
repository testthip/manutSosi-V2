package com.manutsosi.v2.market

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.contracts.RecoveryState

/**
 * v0.9 P2B promotion gate.
 *
 * This layer deliberately does not invent RC1 scoring. It controls whether the technical
 * evidence path may run and whether any result is eligible to become canonical.
 *
 * Canonical authoring remains fail-closed until the frozen RC1 oracle has been reproduced
 * by exact golden vectors.
 */
internal enum class MarketGateReasonCode {
    RUNTIME_NOT_ACTIVE,
    UNRESOLVED_GAPS,
    DATA_NOT_FRESH,
    SYMBOL_NOT_TRADABLE,
    CONTEXT_REQUIRED_BUT_UNAVAILABLE,
    CONTEXT_HARD_BLOCK,
    ORACLE_PARITY_UNVERIFIED
}

internal enum class OracleParityState { VERIFIED, UNVERIFIED }

internal data class RuntimeGateInput(
    val recoveryState: RecoveryState,
    val unresolvedGaps: Int,
    val freshness: Freshness,
    val symbolTradable: Boolean
) {
    init { require(unresolvedGaps >= 0) }
}

internal data class ContextGateInput(
    val required: Boolean,
    val available: Boolean,
    val hardBlocked: Boolean
)

internal data class MarketPromotionDecision(
    val mayEvaluateTechnicalEvidence: Boolean,
    val mayAuthorCanonicalSnapshot: Boolean,
    val reasonCodes: List<MarketGateReasonCode>
)

internal object Rc1MarketPromotionGate {
    fun evaluate(
        runtime: RuntimeGateInput,
        context: ContextGateInput,
        oracleParity: OracleParityState
    ): MarketPromotionDecision {
        val reasons = buildList {
            if (runtime.recoveryState != RecoveryState.ACTIVE) {
                add(MarketGateReasonCode.RUNTIME_NOT_ACTIVE)
            }
            if (runtime.unresolvedGaps != 0) {
                add(MarketGateReasonCode.UNRESOLVED_GAPS)
            }
            if (runtime.freshness != Freshness.FRESH) {
                add(MarketGateReasonCode.DATA_NOT_FRESH)
            }
            if (!runtime.symbolTradable) {
                add(MarketGateReasonCode.SYMBOL_NOT_TRADABLE)
            }
            if (context.required && !context.available) {
                add(MarketGateReasonCode.CONTEXT_REQUIRED_BUT_UNAVAILABLE)
            }
            if (context.hardBlocked) {
                add(MarketGateReasonCode.CONTEXT_HARD_BLOCK)
            }
            if (oracleParity != OracleParityState.VERIFIED) {
                add(MarketGateReasonCode.ORACLE_PARITY_UNVERIFIED)
            }
        }

        val runtimeAndContextReady = reasons.none {
            it != MarketGateReasonCode.ORACLE_PARITY_UNVERIFIED
        }

        return MarketPromotionDecision(
            mayEvaluateTechnicalEvidence = runtimeAndContextReady,
            mayAuthorCanonicalSnapshot = runtimeAndContextReady &&
                oracleParity == OracleParityState.VERIFIED,
            reasonCodes = reasons
        )
    }
}
