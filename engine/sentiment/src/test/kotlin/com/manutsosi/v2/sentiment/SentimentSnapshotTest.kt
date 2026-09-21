package com.manutsosi.v2.sentiment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SentimentSnapshotTest {
    @Test fun P3A_005_sentimentCarriesConfidenceAndEventRisk() {
        val s = SentimentSnapshot(
            assetId = "PEPEUSDT",
            state = SentimentState.MIXED,
            confidence = 0.7,
            sourceCount = 12,
            eventRisk = EventRisk.MEDIUM,
            reasonCodes = listOf("MIXED_SOURCES"),
            observedThroughMs = 1L
        )
        assertEquals(EventRisk.MEDIUM, s.eventRisk)
    }

    @Test fun P3A_006_confidenceOutsideUnitIntervalRejected() {
        assertFailsWith<IllegalArgumentException> {
            SentimentSnapshot(
                assetId = "PEPEUSDT",
                state = SentimentState.UNKNOWN,
                confidence = 1.1,
                sourceCount = 0,
                eventRisk = EventRisk.UNKNOWN,
                reasonCodes = emptyList(),
                observedThroughMs = 1L
            )
        }
    }
}
