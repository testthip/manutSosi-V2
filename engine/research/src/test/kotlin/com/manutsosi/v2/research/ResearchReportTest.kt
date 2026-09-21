package com.manutsosi.v2.research

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ResearchReportTest {
    @Test fun P3A_007_backtestReportIsDescriptiveOnly() {
        val r = ResearchReport(
            experimentId = "rc1-vs-v2",
            policyVersion = "V2_DEV",
            datasetId = "sample",
            metrics = BacktestMetrics(100, 0.55, 1.2, 0.15, 12.0, 0.1),
            notes = listOf("research only"),
            generatedAtMs = 1L
        )
        assertEquals(100, r.metrics.sampleSize)
    }

    @Test fun P3A_008_invalidWinRateRejected() {
        assertFailsWith<IllegalArgumentException> {
            BacktestMetrics(10, 1.2, null, null, null, null)
        }
    }
}
