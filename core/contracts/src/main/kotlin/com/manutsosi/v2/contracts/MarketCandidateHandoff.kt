package com.manutsosi.v2.contracts

/**
 * Non-authoritative Discovery -> Market handoff.
 *
 * Deliberately contains no setup status, score, target, risk permission, or action.
 * Market remains the only module that can author canonical setup state.
 */
data class MarketCandidateHandoff(
    val symbol: String,
    val discoveredAtMs: Long,
    val evidenceThroughMs: Long,
    val freshness: Freshness,
    val sourceId: String,
    val reasonCodes: List<String>
) {
    init {
        require(symbol.isNotBlank())
        require(discoveredAtMs >= 0L)
        require(evidenceThroughMs >= 0L)
        require(discoveredAtMs >= evidenceThroughMs)
        require(sourceId.isNotBlank())
        require(reasonCodes.none { it.isBlank() })
        require(freshness == Freshness.FRESH) {
            "Only fresh Discovery evidence may be handed to Market"
        }
    }
}
