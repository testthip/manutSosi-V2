package com.manutsosi.v2.portfolio

import com.manutsosi.v2.market.CanonicalDecisionSnapshot

/**
 * Production Portfolio entry point.
 *
 * Market setup status can enter Portfolio only through the read-only canonical snapshot.
 * Portfolio does not modify or reclassify the Market state.
 */
object PortfolioCanonicalGateway {
    fun evaluateEntry(
        market: CanonicalDecisionSnapshot,
        state: PortfolioState,
        entryPrice: Double,
        stopPrice: Double,
        theme: String? = null,
        policy: PortfolioPolicy = PortfolioPolicy()
    ): PortfolioDecision = PortfolioRiskEngineV1.evaluateEntry(
        state = state,
        request = EntryRequest(
            symbol = market.symbol,
            marketState = market.setupStatus,
            entryPrice = entryPrice,
            stopPrice = stopPrice,
            theme = theme
        ),
        policy = policy
    )

    fun evaluateAdd(
        market: CanonicalDecisionSnapshot,
        state: PortfolioState,
        entryPrice: Double,
        stopPrice: Double,
        confirmationImproved: Boolean,
        policy: PortfolioPolicy = PortfolioPolicy()
    ): PortfolioDecision = PortfolioRiskEngineV1.evaluateAdd(
        state = state,
        request = AddRequest(
            symbol = market.symbol,
            marketState = market.setupStatus,
            entryPrice = entryPrice,
            stopPrice = stopPrice,
            confirmationImproved = confirmationImproved
        ),
        policy = policy
    )
}
