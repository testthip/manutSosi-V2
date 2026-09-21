package com.manutsosi.v2.contracts

enum class EvidenceAvailability { AVAILABLE, INSUFFICIENT, UNAVAILABLE }

data class EvidenceSourceMetadata(
    val sourceId: String,
    val observedAtMs: Long?,
    val fetchedAtMs: Long,
    val freshness: Freshness,
    val availability: EvidenceAvailability,
    val limitations: List<String> = emptyList()
) {
    init {
        require(sourceId.isNotBlank())
        require(observedAtMs == null || observedAtMs >= 0L)
        require(fetchedAtMs >= 0L)
        require(observedAtMs == null || fetchedAtMs >= observedAtMs)
        require(limitations.none { it.isBlank() })
    }

    val usableAsCurrentEvidence: Boolean
        get() = availability == EvidenceAvailability.AVAILABLE &&
            freshness == Freshness.FRESH &&
            observedAtMs != null
}
