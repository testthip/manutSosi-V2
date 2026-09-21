package com.manutsosi.v2.discovery

import com.manutsosi.v2.contracts.Freshness
import com.manutsosi.v2.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiscoveryDataQualityTest {

    @Test
    fun DQ_001_freshCompleteClosedDataMayForwardToMarket() {
        val q = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.FRESH,
            closedThroughMs = 1_000L,
            requiredBars = 60,
            availableBars = 100
        )
        val e = DiscoveryCandidateEnvelope(
            symbol = "PEPEUSDT",
            timeframe = Timeframe.M15,
            evidence = DiscoverySignal.CANDIDATE,
            quality = q,
            discoveredAtMs = 1_100L
        )
        assertTrue(e.mayForwardToMarket)
    }

    @Test
    fun DQ_002_staleDataCannotForwardToMarket() {
        val q = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.STALE,
            closedThroughMs = 1_000L,
            requiredBars = 60,
            availableBars = 100
        )
        assertFalse(
            DiscoveryCandidateEnvelope(
                "PEPEUSDT", Timeframe.M15, DiscoverySignal.CANDIDATE, q, 2_000L
            ).mayForwardToMarket
        )
    }

    @Test
    fun DQ_003_missingClosedDataCannotForwardToMarket() {
        val q = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.UNKNOWN,
            closedThroughMs = null,
            requiredBars = 60,
            availableBars = 0
        )
        assertFalse(
            DiscoveryCandidateEnvelope(
                "PEPEUSDT", Timeframe.M15, DiscoverySignal.CANDIDATE, q, 2_000L
            ).mayForwardToMarket
        )
    }

    @Test
    fun DQ_004_insufficientHistoryCannotForwardToMarket() {
        val q = DiscoveryDataQualityPolicy.classify(
            sourceId = "BINANCE_PUBLIC",
            freshness = Freshness.FRESH,
            closedThroughMs = 1_000L,
            requiredBars = 60,
            availableBars = 59
        )
        assertFalse(
            DiscoveryCandidateEnvelope(
                "PEPEUSDT", Timeframe.M15, DiscoverySignal.CANDIDATE, q, 2_000L
            ).mayForwardToMarket
        )
    }
}
