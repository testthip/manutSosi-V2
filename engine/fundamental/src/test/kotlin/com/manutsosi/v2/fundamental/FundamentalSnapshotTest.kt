package com.manutsosi.v2.fundamental

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FundamentalSnapshotTest {
    @Test fun P3A_001_snapshotKeepsEvidenceOnly() {
        val s = FundamentalSnapshot(
            assetId = "PEPEUSDT",
            domain = FundamentalDomain.CRYPTO,
            quality = FundamentalQuality.NEUTRAL,
            metrics = listOf(FundamentalMetric("market_cap", 1.0, "USD", 1L)),
            reasonCodes = listOf("DATA_PRESENT"),
            evaluatedAtMs = 1L
        )
        assertEquals(FundamentalQuality.NEUTRAL, s.quality)
    }

    @Test fun P3A_002_blankMetricKeyRejected() {
        assertFailsWith<IllegalArgumentException> {
            FundamentalMetric("", 1.0, "USD", 1L)
        }
    }
}
