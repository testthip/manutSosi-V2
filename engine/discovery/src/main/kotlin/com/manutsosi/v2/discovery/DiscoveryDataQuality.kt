package com.manutsosi.v2.discovery

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.model.Timeframe

enum class DiscoveryDataAvailability { AVAILABLE, INSUFFICIENT, UNAVAILABLE }

data class DiscoveryDataQuality(
    val availability: DiscoveryDataAvailability,
    val freshness: Freshness,
    val closedThroughMs: Long?,
    val requiredBars: Int,
    val availableBars: Int,
    val sourceId: String,
    val reasonCodes: List<String>
) {
    init {
        require(closedThroughMs == null || closedThroughMs >= 0L)
        require(requiredBars >= 0)
        require(availableBars >= 0)
        require(sourceId.isNotBlank())
        require(reasonCodes.none { it.isBlank() })
    }

    val eligibleForMarket: Boolean
        get() = availability == DiscoveryDataAvailability.AVAILABLE &&
            freshness == Freshness.FRESH &&
            closedThroughMs != null &&
            availableBars >= requiredBars
}

data class DiscoveryCandidateEnvelope<T>(
    val symbol: String,
    val timeframe: Timeframe?,
    val evidence: T,
    val quality: DiscoveryDataQuality,
    val discoveredAtMs: Long
) {
    init {
        require(symbol.isNotBlank())
        require(discoveredAtMs >= 0L)
        require(quality.closedThroughMs == null || discoveredAtMs >= quality.closedThroughMs)
    }

    val mayForwardToMarket: Boolean
        get() = quality.eligibleForMarket
}

object DiscoveryDataQualityPolicy {
    fun classify(
        sourceId: String,
        freshness: Freshness,
        closedThroughMs: Long?,
        requiredBars: Int,
        availableBars: Int
    ): DiscoveryDataQuality {
        require(sourceId.isNotBlank())
        require(requiredBars >= 0)
        require(availableBars >= 0)

        val availability = when {
            closedThroughMs == null -> DiscoveryDataAvailability.UNAVAILABLE
            availableBars < requiredBars -> DiscoveryDataAvailability.INSUFFICIENT
            else -> DiscoveryDataAvailability.AVAILABLE
        }
        val reasons = buildList {
            if (closedThroughMs == null) add("NO_CLOSED_DATA")
            if (availableBars < requiredBars) add("INSUFFICIENT_HISTORY")
            if (freshness != Freshness.FRESH) add("DATA_" + freshness.name)
            if (availability == DiscoveryDataAvailability.AVAILABLE && freshness == Freshness.FRESH) {
                add("DATA_QUALITY_OK")
            }
        }
        return DiscoveryDataQuality(
            availability = availability,
            freshness = freshness,
            closedThroughMs = closedThroughMs,
            requiredBars = requiredBars,
            availableBars = availableBars,
            sourceId = sourceId,
            reasonCodes = reasons
        )
    }
}
