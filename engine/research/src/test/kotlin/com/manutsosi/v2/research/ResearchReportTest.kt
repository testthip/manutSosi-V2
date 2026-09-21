package com.manutsosi.v2.research

import com.manutsosi.v2.contracts.EvidenceAvailability
import com.manutsosi.v2.contracts.EvidenceSourceMetadata
import com.manutsosi.v2.contracts.Freshness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ResearchReportTest {
    private val source = EvidenceSourceMetadata(
        sourceId = "HISTORICAL_DATASET",
        observedAtMs = 100L,
        fetchedAtMs = 100L,
        freshness = Freshness.FRESH,
        availability = EvidenceAvailability.AVAILABLE
    )

    @Test fun P3A_007_backtestReportIsDescriptiveOnly() {
        val r = ResearchReport(
            experimentId = "rc1-vs-v2",
            policyVersion = "V2_DEV",
            datasetId = "sample",
            datasetStartMs = 10L,
            datasetEndMs = 100L,
            metrics = BacktestMetrics(100, 0.55, 1.2, 0.15, 12.0, 0.1),
            notes = listOf("research only"),
            generatedAtMs = 101L,
            source = source,
            lookaheadSafe = true
        )
        assertEquals(100, r.metrics.sampleSize)
    }

    @Test fun P3A_008_invalidWinRateRejected() {
        assertFailsWith<IllegalArgumentException> {
            BacktestMetrics(10, 1.2, null, null, null, null)
        }
    }

    @Test fun SUP_004_reportCannotClaimUnsafeReplay() {
        assertFailsWith<IllegalArgumentException> {
            ResearchReport(
                experimentId = "bad",
                policyVersion = "V1",
                datasetId = "sample",
                datasetStartMs = 10L,
                datasetEndMs = 100L,
                metrics = BacktestMetrics(0, null, null, null, null, null),
                notes = emptyList(),
                generatedAtMs = 101L,
                source = source,
                lookaheadSafe = false
            )
        }
    }
}
