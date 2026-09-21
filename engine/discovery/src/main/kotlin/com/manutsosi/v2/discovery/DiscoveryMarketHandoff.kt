package com.manutsosi.v2.discovery

import com.manutsosi.v2.contracts.MarketCandidateHandoff

fun <T> DiscoveryCandidateEnvelope<T>.toMarketHandoffOrNull(): MarketCandidateHandoff? {
    if (!mayForwardToMarket) return null
    val through = quality.closedThroughMs ?: return null
    return MarketCandidateHandoff(
        symbol = symbol,
        discoveredAtMs = discoveredAtMs,
        evidenceThroughMs = through,
        freshness = quality.freshness,
        sourceId = quality.sourceId,
        reasonCodes = quality.reasonCodes
    )
}
