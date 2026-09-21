package com.manutsosi.v2.execution

import com.manutsosi.v2.portfolio.PortfolioDecision
import com.manutsosi.v2.portfolio.PortfolioRiskReason
import com.manutsosi.v2.portfolio.RiskPermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaperExecutionSimulatorV1Test {

    private val plan = PaperTradePlan(
        symbol = "PEPEUSDT",
        units = 1000.0,
        intendedEntryPrice = 1.0,
        stopPrice = 0.95,
        tp1Price = 1.10,
        tp1Fraction = 0.5,
        tp2Price = 1.20,
        tp2Fraction = 0.5
    )

    @Test
    fun P3F_001_entryIncludesSlippageAndFee() {
        val s = PaperExecutionSimulatorV1.simulate(plan)
        assertTrue(s.simulatedEntryPrice > plan.intendedEntryPrice)
        assertTrue(s.entryFee > 0.0)
    }

    @Test
    fun P3F_002_breakEvenIsAboveSimulatedEntry() {
        val s = PaperExecutionSimulatorV1.simulate(plan)
        assertTrue(s.breakEvenExitPrice > s.simulatedEntryPrice)
    }

    @Test
    fun P3F_003_stopLossIncludesTradingCosts() {
        val s = PaperExecutionSimulatorV1.simulate(plan)
        assertTrue(s.stopLossAmount > 50.0)
    }

    @Test
    fun P3F_004_profitTargetsProducePositivePaperPnL() {
        val s = PaperExecutionSimulatorV1.simulate(plan)
        assertTrue(s.tp1GrossProfit > 0.0)
        assertTrue(s.tp2GrossProfit > s.tp1GrossProfit)
    }

    @Test
    fun P3F_005_rewardRiskIsReported() {
        val s = PaperExecutionSimulatorV1.simulate(plan)
        assertTrue(s.rewardRiskTp1 > 0.0)
        assertTrue(s.rewardRiskTp2 > s.rewardRiskTp1)
    }

    @Test
    fun P3F_006_policyIsExplicitlyPaperOnlyVersioned() {
        assertEquals("P3F_PAPER_EXECUTION_V1", PaperExecutionPolicy().version)
    }

    @Test
    fun INT_001_portfolioDeniedCannotSimulate() {
        val denied = PortfolioDecision(
            riskPermission = RiskPermission.DENIED,
            reasonCodes = listOf(PortfolioRiskReason.MARKET_NOT_READY),
            positionSizeUnits = 0.0,
            riskAmount = 0.0,
            stopPrice = null
        )
        val result = PaperExecutionSimulatorV1.simulateAuthorized(denied, plan)
        assertTrue(result is PaperExecutionResult.NotEligible)
        assertEquals(
            ExecutionEligibilityReason.PORTFOLIO_DENIED,
            (result as PaperExecutionResult.NotEligible).reason
        )
    }

    @Test
    fun INT_002_portfolioAllowedMatchingPlanCanSimulate() {
        val allowed = PortfolioDecision(
            riskPermission = RiskPermission.ALLOWED,
            reasonCodes = listOf(PortfolioRiskReason.ALLOWED_BASE_ENTRY),
            positionSizeUnits = plan.units,
            riskAmount = 50.0,
            stopPrice = plan.stopPrice
        )
        val result = PaperExecutionSimulatorV1.simulateAuthorized(allowed, plan)
        assertTrue(result is PaperExecutionResult.Simulated)
    }

    @Test
    fun INT_003_mismatchedPortfolioSizeCannotSimulate() {
        val allowed = PortfolioDecision(
            riskPermission = RiskPermission.ALLOWED,
            reasonCodes = listOf(PortfolioRiskReason.ALLOWED_BASE_ENTRY),
            positionSizeUnits = plan.units + 1.0,
            riskAmount = 50.0,
            stopPrice = plan.stopPrice
        )
        val result = PaperExecutionSimulatorV1.simulateAuthorized(allowed, plan)
        assertEquals(
            ExecutionEligibilityReason.SIZE_MISMATCH,
            (result as PaperExecutionResult.NotEligible).reason
        )
    }
}
