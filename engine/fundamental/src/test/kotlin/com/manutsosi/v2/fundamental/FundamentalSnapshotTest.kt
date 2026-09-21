package com.manutsosi.v2.fundamental

import com.manutsosi.v2.contracts.EvidenceAvailability
import com.manutsosi.v2.contracts.EvidenceSourceMetadata
import com.manutsosi.v2.contracts.Freshness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FundamentalSnapshotTest {
    private fun source(freshness: Freshness = Freshness.FRESH) = EvidenceSourceMetadata(
        sourceId = "TEST",
        observedAtMs = 1L,
        fetchedAtMs = 1L,
        freshness = freshness,
        availability = EvidenceAvailability.AVAILABLE
    )

    @Test fun P3A_001_snapshotKeepsEvidenceOnly() {
        val s = FundamentalSnapshot(
            assetId = "PEPEUSDT",
            domain = FundamentalDomain.CRYPTO,
            quality = FundamentalQuality.NEUTRAL,
            metrics = listOf(FundamentalMetric("market_cap", 1.0, "USD", 1L)),
            reasonCodes = listOf("DATA_PRESENT"),
            evaluatedAtMs = 1L,
            source = source()
        )
        assertEquals(FundamentalQuality.NEUTRAL, s.quality)
    }

    @Test fun P3A_002_blankMetricKeyRejected() {
        assertFailsWith<IllegalArgumentException> {
            FundamentalMetric("", 1.0, "USD", 1L)
        }
    }

    @Test fun SUP_001_staleFundamentalCannotClaimQuality() {
        assertFailsWith<IllegalArgumentException> {
            FundamentalSnapshot(
                assetId = "PEPEUSDT",
                domain = FundamentalDomain.CRYPTO,
                quality = FundamentalQuality.STRONG,
                metrics = emptyList(),
                reasonCodes = listOf("STALE"),
                evaluatedAtMs = 2L,
                source = source(Freshness.STALE)
            )
        }
    }
}
