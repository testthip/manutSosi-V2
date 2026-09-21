package com.manutsosi.v2.valuation

import com.manutsosi.v2.contracts.EvidenceAvailability
import com.manutsosi.v2.contracts.EvidenceSourceMetadata
import com.manutsosi.v2.contracts.Freshness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ValuationSnapshotTest {
    private fun source(freshness: Freshness = Freshness.FRESH) = EvidenceSourceMetadata(
        sourceId = "TEST",
        observedAtMs = 1L,
        fetchedAtMs = 1L,
        freshness = freshness,
        availability = EvidenceAvailability.AVAILABLE
    )

    @Test fun P3A_003_valuationCarriesMethodAndState() {
        val e = ValuationEstimate(
            method = ValuationMethod.FDV,
            fairValue = 1.0,
            marketPrice = 1.2,
            currency = "USD",
            premiumDiscountPct = 20.0,
            state = ValuationState.OVERVALUED,
            reasonCodes = listOf("FDV_PREMIUM")
        )
        val s = ValuationSnapshot("PEPEUSDT", listOf(e), 1L, source())
        assertEquals(ValuationState.OVERVALUED, s.estimates.single().state)
    }

    @Test fun P3A_004_negativeFairValueRejected() {
        assertFailsWith<IllegalArgumentException> {
            ValuationEstimate(
                method = ValuationMethod.CUSTOM,
                fairValue = -1.0,
                marketPrice = 1.0,
                currency = "USD",
                premiumDiscountPct = null,
                state = ValuationState.UNKNOWN,
                reasonCodes = emptyList()
            )
        }
    }

    @Test fun SUP_002_staleValuationMustBeUnknown() {
        val unknown = ValuationEstimate(
            method = ValuationMethod.FDV,
            fairValue = null,
            marketPrice = null,
            currency = "USD",
            premiumDiscountPct = null,
            state = ValuationState.UNKNOWN,
            reasonCodes = listOf("STALE")
        )
        ValuationSnapshot("PEPEUSDT", listOf(unknown), 2L, source(Freshness.STALE))
    }
}
