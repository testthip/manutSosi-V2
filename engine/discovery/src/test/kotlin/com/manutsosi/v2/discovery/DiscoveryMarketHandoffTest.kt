package com.manutsosi.v2.discovery

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class DiscoveryMarketHandoffTest {

    @Test
    fun HANDOFF_001_freshEligibleCandidateProducesStatusFreeHandoff() {
        val quality = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.FRESH,
            closedThroughMs = 900L,
            requiredBars = 60,
            availableBars = 100
        )
        val envelope = DiscoveryCandidateEnvelope(
            symbol = "PEPEUSDT",
            timeframe = Timeframe.M15,
            evidence = DiscoverySignal.CANDIDATE,
            quality = quality,
            discoveredAtMs = 1_000L
        )
        val handoff = assertNotNull(envelope.toMarketHandoffOrNull())
        assertEquals("PEPEUSDT", handoff.symbol)
        assertEquals(Freshness.FRESH, handoff.freshness)
        assertEquals(900L, handoff.evidenceThroughMs)
    }

    @Test
    fun HANDOFF_002_staleCandidateCannotProduceMarketHandoff() {
        val quality = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.STALE,
            closedThroughMs = 900L,
            requiredBars = 60,
            availableBars = 100
        )
        val envelope = DiscoveryCandidateEnvelope(
            symbol = "PEPEUSDT",
            timeframe = Timeframe.M15,
            evidence = DiscoverySignal.CANDIDATE,
            quality = quality,
            discoveredAtMs = 1_000L
        )
        assertNull(envelope.toMarketHandoffOrNull())
    }
}
