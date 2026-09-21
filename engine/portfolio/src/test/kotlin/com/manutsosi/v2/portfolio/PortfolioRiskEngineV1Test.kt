package com.manutsosi.v2.portfolio

import com.manutsosi.v2.model.SetupStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PortfolioRiskEngineV1Test {

    private fun emptyState(
        equity: Double = 10_000.0,
        cash: Double = 10_000.0,
        openRisk: Double = 0.0
    ) = PortfolioState(equity, cash, openRisk, emptyList())

    @Test
    fun P3E_001_marketMustBeReadyForEntry() {
        val d = PortfolioRiskEngineV1.evaluateEntry(
            emptyState(),
            EntryRequest("PEPEUSDT", SetupStatus.WATCH, 10.0, 9.0)
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.MARKET_NOT_READY, d.reasonCodes.single())
    }

    @Test
    fun P3E_002_baseEntryUsesRiskDistanceSizing() {
        val d = PortfolioRiskEngineV1.evaluateEntry(
            emptyState(),
            EntryRequest("PEPEUSDT", SetupStatus.READY, 10.0, 9.0)
        )
        assertEquals(RiskPermission.ALLOWED, d.riskPermission)
        assertEquals(100.0, d.riskAmount)
        assertEquals(100.0, d.positionSizeUnits)
    }

    @Test
    fun P3E_003_portfolioRiskCapBlocksEntry() {
        val d = PortfolioRiskEngineV1.evaluateEntry(
            emptyState(openRisk = 350.0),
            EntryRequest("PEPEUSDT", SetupStatus.READY, 10.0, 9.0)
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.PORTFOLIO_RISK_LIMIT, d.reasonCodes.single())
    }

    @Test
    fun P3E_004_existingSymbolBlocksSecondBaseEntry() {
        val state = PortfolioState(
            equity = 10_000.0,
            availableCash = 9_000.0,
            openRiskAmount = 100.0,
            positions = listOf(PositionView("PEPEUSDT", 1_000.0, 100.0, 1.0, 0, "MEME"))
        )
        val d = PortfolioRiskEngineV1.evaluateEntry(
            state,
            EntryRequest("PEPEUSDT", SetupStatus.READY, 10.0, 9.0, "MEME")
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.EXISTING_POSITION, d.reasonCodes.single())
    }

    @Test
    fun P3E_005_addRequiresWinner() {
        val state = PortfolioState(
            equity = 10_000.0,
            availableCash = 9_000.0,
            openRiskAmount = 100.0,
            positions = listOf(PositionView("PEPEUSDT", 1_000.0, 100.0, -0.2, 0, "MEME"))
        )
        val d = PortfolioRiskEngineV1.evaluateAdd(
            state,
            AddRequest("PEPEUSDT", SetupStatus.READY, 11.0, 10.0, confirmationImproved = true)
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.ADD_REQUIRES_PROFIT, d.reasonCodes.single())
    }

    @Test
    fun P3E_006_addRequiresFreshConfirmation() {
        val state = PortfolioState(
            equity = 10_000.0,
            availableCash = 9_000.0,
            openRiskAmount = 100.0,
            positions = listOf(PositionView("PEPEUSDT", 1_000.0, 100.0, 1.2, 0, "MEME"))
        )
        val d = PortfolioRiskEngineV1.evaluateAdd(
            state,
            AddRequest("PEPEUSDT", SetupStatus.READY, 11.0, 10.0, confirmationImproved = false)
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.ADD_REQUIRES_CONFIRMATION, d.reasonCodes.single())
    }

    @Test
    fun P3E_007_addToWinnerUsesReducedRiskBudget() {
        val state = PortfolioState(
            equity = 10_000.0,
            availableCash = 9_000.0,
            openRiskAmount = 100.0,
            positions = listOf(PositionView("PEPEUSDT", 1_000.0, 100.0, 1.2, 0, "MEME"))
        )
        val d = PortfolioRiskEngineV1.evaluateAdd(
            state,
            AddRequest("PEPEUSDT", SetupStatus.READY, 11.0, 10.0, confirmationImproved = true)
        )
        assertEquals(RiskPermission.ALLOWED, d.riskPermission)
        assertEquals(50.0, d.riskAmount)
        assertEquals(50.0, d.positionSizeUnits)
        assertTrue(PortfolioRiskReason.ALLOWED_ADD_TO_WINNER in d.reasonCodes)
    }

    @Test
    fun P3E_008_themeConcentrationCanBlockEntry() {
        val state = PortfolioState(
            equity = 10_000.0,
            availableCash = 6_000.0,
            openRiskAmount = 100.0,
            positions = listOf(
                PositionView("BONKUSDT", 4_500.0, 100.0, 0.5, 0, "MEME")
            )
        )
        val d = PortfolioRiskEngineV1.evaluateEntry(
            state,
            EntryRequest("PEPEUSDT", SetupStatus.READY, 10.0, 9.0, "MEME")
        )
        assertEquals(RiskPermission.DENIED, d.riskPermission)
        assertEquals(PortfolioRiskReason.CONCENTRATION_LIMIT, d.reasonCodes.single())
    }

    @Test
    fun P3E_009_policyIsVersioned() {
        assertEquals("P3E_PORTFOLIO_V1", PortfolioPolicy().version)
    }
}
