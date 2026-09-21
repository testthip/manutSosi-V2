package com.manutsosi.v2.execution

import com.manutsosi.v2.portfolio.PortfolioDecision
import com.manutsosi.v2.portfolio.RiskPermission
import kotlin.math.abs

data class PaperExecutionPolicy(
    val version: String = "P3F_PAPER_EXECUTION_V1",
    val takerFeePct: Double = 0.001,
    val slippagePct: Double = 0.0005
) {
    init {
        require(version.isNotBlank())
        require(takerFeePct >= 0.0)
        require(slippagePct >= 0.0)
    }
}

data class PaperTradePlan(
    val symbol: String,
    val units: Double,
    val intendedEntryPrice: Double,
    val stopPrice: Double,
    val tp1Price: Double,
    val tp1Fraction: Double,
    val tp2Price: Double,
    val tp2Fraction: Double
) {
    init {
        require(symbol.isNotBlank())
        require(units > 0.0)
        require(intendedEntryPrice > 0.0)
        require(stopPrice > 0.0)
        require(tp1Price > 0.0)
        require(tp2Price > 0.0)
        require(tp1Fraction in 0.0..1.0)
        require(tp2Fraction in 0.0..1.0)
        require(tp1Fraction + tp2Fraction <= 1.0 + 1e-9)
    }
}

enum class ExecutionEligibilityReason { PORTFOLIO_DENIED, SIZE_MISMATCH, STOP_MISMATCH }

sealed interface PaperExecutionResult {
    data class Simulated(val snapshot: PaperExecutionSnapshot) : PaperExecutionResult
    data class NotEligible(val reason: ExecutionEligibilityReason) : PaperExecutionResult
}

data class PaperExecutionSnapshot(
    val symbol: String,
    val units: Double,
    val intendedEntryPrice: Double,
    val simulatedEntryPrice: Double,
    val entryNotional: Double,
    val entryFee: Double,
    val stopLossAmount: Double,
    val tp1GrossProfit: Double,
    val tp2GrossProfit: Double,
    val breakEvenExitPrice: Double,
    val rewardRiskTp1: Double,
    val rewardRiskTp2: Double,
    val policyVersion: String
)

object PaperExecutionSimulatorV1 {
    fun simulateAuthorized(
        portfolio: PortfolioDecision,
        plan: PaperTradePlan,
        policy: PaperExecutionPolicy = PaperExecutionPolicy()
    ): PaperExecutionResult {
        if (portfolio.riskPermission != RiskPermission.ALLOWED) {
            return PaperExecutionResult.NotEligible(ExecutionEligibilityReason.PORTFOLIO_DENIED)
        }
        if (kotlin.math.abs(portfolio.positionSizeUnits - plan.units) > 1e-9) {
            return PaperExecutionResult.NotEligible(ExecutionEligibilityReason.SIZE_MISMATCH)
        }
        val portfolioStop = portfolio.stopPrice
        if (portfolioStop == null || kotlin.math.abs(portfolioStop - plan.stopPrice) > 1e-9) {
            return PaperExecutionResult.NotEligible(ExecutionEligibilityReason.STOP_MISMATCH)
        }
        return PaperExecutionResult.Simulated(simulate(plan, policy))
    }

    internal fun simulate(
        plan: PaperTradePlan,
        policy: PaperExecutionPolicy = PaperExecutionPolicy()
    ): PaperExecutionSnapshot {
        val entry = plan.intendedEntryPrice * (1.0 + policy.slippagePct)
        val notional = entry * plan.units
        val entryFee = notional * policy.takerFeePct
        val riskPerUnit = abs(entry - plan.stopPrice)
        require(riskPerUnit > 0.0)

        val stopLossAmount = riskPerUnit * plan.units + entryFee +
            (plan.stopPrice * plan.units * policy.takerFeePct)

        fun grossProfit(target: Double, fraction: Double): Double {
            val targetUnits = plan.units * fraction
            val exitAfterSlippage = target * (1.0 - policy.slippagePct)
            val proceeds = exitAfterSlippage * targetUnits
            val entryCostAllocated = entry * targetUnits
            val exitFee = proceeds * policy.takerFeePct
            val entryFeeAllocated = entryCostAllocated * policy.takerFeePct
            return proceeds - entryCostAllocated - exitFee - entryFeeAllocated
        }

        val tp1 = grossProfit(plan.tp1Price, plan.tp1Fraction)
        val tp2 = grossProfit(plan.tp2Price, plan.tp2Fraction)

        val breakEven = entry * (1.0 + policy.takerFeePct) /
            ((1.0 - policy.slippagePct) * (1.0 - policy.takerFeePct))

        return PaperExecutionSnapshot(
            symbol = plan.symbol,
            units = plan.units,
            intendedEntryPrice = plan.intendedEntryPrice,
            simulatedEntryPrice = entry,
            entryNotional = notional,
            entryFee = entryFee,
            stopLossAmount = stopLossAmount,
            tp1GrossProfit = tp1,
            tp2GrossProfit = tp2,
            breakEvenExitPrice = breakEven,
            rewardRiskTp1 = if (stopLossAmount > 0) tp1 / stopLossAmount else 0.0,
            rewardRiskTp2 = if (stopLossAmount > 0) tp2 / stopLossAmount else 0.0,
            policyVersion = policy.version
        )
    }
}
