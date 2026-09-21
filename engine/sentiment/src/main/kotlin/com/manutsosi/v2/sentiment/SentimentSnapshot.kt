package com.manutsosi.v2.sentiment

enum class SentimentState { POSITIVE, NEUTRAL, NEGATIVE, MIXED, UNKNOWN }
enum class EventRisk { NONE, LOW, MEDIUM, HIGH, UNKNOWN }

data class SentimentSnapshot(
    val assetId: String,
    val state: SentimentState,
    val confidence: Double,
    val sourceCount: Int,
    val eventRisk: EventRisk,
    val reasonCodes: List<String>,
    val observedThroughMs: Long
) {
    init {
        require(assetId.isNotBlank())
        require(confidence in 0.0..1.0)
        require(sourceCount >= 0)
        require(reasonCodes.none { it.isBlank() })
        require(observedThroughMs >= 0)
    }
}
