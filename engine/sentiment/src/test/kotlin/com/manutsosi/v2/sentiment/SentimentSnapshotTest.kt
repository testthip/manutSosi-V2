package com.manutsosi.v2.sentiment

import com.manutsosi.v2.contracts.EvidenceAvailability
import com.manutsosi.v2.contracts.EvidenceSourceMetadata
import com.manutsosi.v2.contracts.Freshness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SentimentSnapshotTest {
    private fun source(freshness: Freshness = Freshness.FRESH) = EvidenceSourceMetadata(
        sourceId = "TEST",
        observedAtMs = 1L,
        fetchedAtMs = 1L,
        freshness = freshness,
        availability = EvidenceAvailability.AVAILABLE
    )

    @Test fun P3A_005_sentimentCarriesConfidenceAndEventRisk() {
        val s = SentimentSnapshot(
            assetId = "PEPEUSDT",
            state = SentimentState.MIXED,
            confidence = 0.7,
            sourceCount = 12,
            eventRisk = EventRisk.MEDIUM,
            reasonCodes = listOf("MIXED_SOURCES"),
            observedThroughMs = 1L,
            source = source()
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
                observedThroughMs = 1L,
                source = source()
            )
        }
    }

    @Test fun SUP_003_staleSentimentCannotClaimDirectionalState() {
        assertFailsWith<IllegalArgumentException> {
            SentimentSnapshot(
                assetId = "PEPEUSDT",
                state = SentimentState.POSITIVE,
                confidence = 0.8,
                sourceCount = 3,
                eventRisk = EventRisk.LOW,
                reasonCodes = listOf("STALE"),
                observedThroughMs = 1L,
                source = source(Freshness.STALE)
            )
        }
    }
}
