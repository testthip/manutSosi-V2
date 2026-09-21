package com.manutsosi.v2.valuation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ValuationSnapshotTest {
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
        assertEquals(ValuationState.OVERVALUED, e.state)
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
}
