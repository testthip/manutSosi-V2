package com.manutsosi.v2.fundamental

import com.manutsosi.v2.contracts.EvidenceSourceMetadata

enum class FundamentalDomain { EQUITY, CRYPTO, OTHER, UNKNOWN }
enum class FundamentalQuality { STRONG, NEUTRAL, WEAK, UNKNOWN }

data class FundamentalMetric(
    val key: String,
    val value: Double?,
    val unit: String?,
    val observedAtMs: Long
) {
    init {
        require(key.isNotBlank())
        require(observedAtMs >= 0)
    }
}

data class FundamentalSnapshot(
    val assetId: String,
    val domain: FundamentalDomain,
    val quality: FundamentalQuality,
    val metrics: List<FundamentalMetric>,
    val reasonCodes: List<String>,
    val evaluatedAtMs: Long,
    val source: EvidenceSourceMetadata
) {
    init {
        require(assetId.isNotBlank())
        require(reasonCodes.none { it.isBlank() })
        require(evaluatedAtMs >= 0)
        require(evaluatedAtMs >= source.fetchedAtMs)
        if (!source.usableAsCurrentEvidence) {
            require(quality == FundamentalQuality.UNKNOWN) {
                "non-current fundamental evidence must be UNKNOWN"
            }
        }
    }
}
