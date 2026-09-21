package com.manutsosi.v2.valuation

import com.manutsosi.v2.contracts.EvidenceSourceMetadata

enum class ValuationMethod {
    PE_MULTIPLE,
    DCF,
    MARKET_CAP,
    FDV,
    MARKET_CAP_TO_REVENUE,
    CUSTOM
}

enum class ValuationState { UNDERVALUED, FAIR, OVERVALUED, UNKNOWN }

data class ValuationEstimate(
    val method: ValuationMethod,
    val fairValue: Double?,
    val marketPrice: Double?,
    val currency: String?,
    val premiumDiscountPct: Double?,
    val state: ValuationState,
    val reasonCodes: List<String>
) {
    init {
        require(fairValue == null || fairValue > 0.0)
        require(marketPrice == null || marketPrice > 0.0)
        require(currency == null || currency.isNotBlank())
        require(reasonCodes.none { it.isBlank() })
    }
}

data class ValuationSnapshot(
    val assetId: String,
    val estimates: List<ValuationEstimate>,
    val evaluatedAtMs: Long,
    val source: EvidenceSourceMetadata
) {
    init {
        require(assetId.isNotBlank())
        require(evaluatedAtMs >= 0)
        require(evaluatedAtMs >= source.fetchedAtMs)
        if (!source.usableAsCurrentEvidence) {
            require(estimates.all { it.state == ValuationState.UNKNOWN }) {
                "non-current valuation evidence must be UNKNOWN"
            }
        }
    }
}
