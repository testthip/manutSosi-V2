package com.manutsosi.v2.portfolio

import com.manutsosi.v2.model.SetupStatus
import kotlin.math.abs

enum class RiskPermission { ALLOWED, DENIED }

enum class PortfolioRiskReason {
    MARKET_NOT_READY,
    INVALID_PRICE_INPUT,
    CAPITAL_FLOOR,
    EXISTING_POSITION,
    SYMBOL_RISK_LIMIT,
    PORTFOLIO_RISK_LIMIT,
    CONCENTRATION_LIMIT,
    ADD_REQUIRES_PROFIT,
    ADD_REQUIRES_CONFIRMATION,
    MAX_ADD_COUNT,
    ALLOWED_BASE_ENTRY,
    ALLOWED_ADD_TO_WINNER
}

data class PortfolioPolicy(
    val version: String = "P3E_PORTFOLIO_V1",
    val maxRiskPerTradePct: Double = 0.01,
    val maxPortfolioRiskPct: Double = 0.04,
    val capitalFloorPct: Double = 0.20,
    val maxSymbolExposurePct: Double = 0.25,
    val maxThemeExposurePct: Double = 0.50,
    val maxAddCount: Int = 2,
    val addRiskFractionOfBase: Double = 0.50
) {
    init {
        require(version.isNotBlank())
        require(maxRiskPerTradePct in 0.0..1.0)
        require(maxPortfolioRiskPct in 0.0..1.0)
        require(capitalFloorPct in 0.0..1.0)
        require(maxSymbolExposurePct in 0.0..1.0)
        require(maxThemeExposurePct in 0.0..1.0)
        require(maxAddCount >= 0)
        require(addRiskFractionOfBase in 0.0..1.0)
    }
}

data class PositionView(
    val symbol: String,
    val marketValue: Double,
    val riskAmount: Double,
    val unrealizedR: Double,
    val addCount: Int,
    val theme: String?
) {
    init {
        require(symbol.isNotBlank())
        require(marketValue >= 0.0)
        require(riskAmount >= 0.0)
        require(addCount >= 0)
        require(theme == null || theme.isNotBlank())
    }
}

data class PortfolioState(
    val equity: Double,
    val availableCash: Double,
    val openRiskAmount: Double,
    val positions: List<PositionView>
) {
    init {
        require(equity > 0.0)
        require(availableCash >= 0.0)
        require(openRiskAmount >= 0.0)
    }
}

internal data class EntryRequest(
    val symbol: String,
    val marketState: SetupStatus,
    val entryPrice: Double,
    val stopPrice: Double,
    val theme: String? = null
) {
    init {
        require(symbol.isNotBlank())
        require(theme == null || theme.isNotBlank())
    }
}

internal data class AddRequest(
    val symbol: String,
    val marketState: SetupStatus,
    val entryPrice: Double,
    val stopPrice: Double,
    val confirmationImproved: Boolean
) {
    init { require(symbol.isNotBlank()) }
}

data class PortfolioDecision(
    val riskPermission: RiskPermission,
    val reasonCodes: List<PortfolioRiskReason>,
    val positionSizeUnits: Double,
    val riskAmount: Double,
    val stopPrice: Double?
) {
    init {
        require(positionSizeUnits >= 0.0)
        require(riskAmount >= 0.0)
        require(reasonCodes.isNotEmpty())
    }
}

internal object PortfolioRiskEngineV1 {

    fun evaluateEntry(
        state: PortfolioState,
        request: EntryRequest,
        policy: PortfolioPolicy = PortfolioPolicy()
    ): PortfolioDecision {
        if (request.marketState != SetupStatus.READY) {
            return denied(PortfolioRiskReason.MARKET_NOT_READY)
        }
        if (!validPricePair(request.entryPrice, request.stopPrice)) {
            return denied(PortfolioRiskReason.INVALID_PRICE_INPUT)
        }
        if (state.positions.any { it.symbol == request.symbol }) {
            return denied(PortfolioRiskReason.EXISTING_POSITION)
        }

        val minCash = state.equity * policy.capitalFloorPct
        if (state.availableCash <= minCash) {
            return denied(PortfolioRiskReason.CAPITAL_FLOOR)
        }

        val baseRisk = state.equity * policy.maxRiskPerTradePct
        if (state.openRiskAmount + baseRisk > state.equity * policy.maxPortfolioRiskPct) {
            return denied(PortfolioRiskReason.PORTFOLIO_RISK_LIMIT)
        }

        val riskPerUnit = abs(request.entryPrice - request.stopPrice)
        val units = baseRisk / riskPerUnit
        val marketValue = units * request.entryPrice

        if (marketValue > state.equity * policy.maxSymbolExposurePct) {
            return denied(PortfolioRiskReason.SYMBOL_RISK_LIMIT)
        }

        request.theme?.let { theme ->
            val currentThemeValue = state.positions
                .filter { it.theme == theme }
                .sumOf { it.marketValue }
            if (currentThemeValue + marketValue > state.equity * policy.maxThemeExposurePct) {
                return denied(PortfolioRiskReason.CONCENTRATION_LIMIT)
            }
        }

        if (state.availableCash - marketValue < minCash) {
            return denied(PortfolioRiskReason.CAPITAL_FLOOR)
        }

        return PortfolioDecision(
            riskPermission = RiskPermission.ALLOWED,
            reasonCodes = listOf(PortfolioRiskReason.ALLOWED_BASE_ENTRY),
            positionSizeUnits = units,
            riskAmount = baseRisk,
            stopPrice = request.stopPrice
        )
    }

    fun evaluateAdd(
        state: PortfolioState,
        request: AddRequest,
        policy: PortfolioPolicy = PortfolioPolicy()
    ): PortfolioDecision {
        val position = state.positions.firstOrNull { it.symbol == request.symbol }
            ?: return denied(PortfolioRiskReason.EXISTING_POSITION)

        if (request.marketState != SetupStatus.READY) {
            return denied(PortfolioRiskReason.MARKET_NOT_READY)
        }
        if (!validPricePair(request.entryPrice, request.stopPrice)) {
            return denied(PortfolioRiskReason.INVALID_PRICE_INPUT)
        }
        if (position.unrealizedR <= 0.0) {
            return denied(PortfolioRiskReason.ADD_REQUIRES_PROFIT)
        }
        if (!request.confirmationImproved) {
            return denied(PortfolioRiskReason.ADD_REQUIRES_CONFIRMATION)
        }
        if (position.addCount >= policy.maxAddCount) {
            return denied(PortfolioRiskReason.MAX_ADD_COUNT)
        }

        val addRisk = state.equity * policy.maxRiskPerTradePct * policy.addRiskFractionOfBase
        if (state.openRiskAmount + addRisk > state.equity * policy.maxPortfolioRiskPct) {
            return denied(PortfolioRiskReason.PORTFOLIO_RISK_LIMIT)
        }

        val riskPerUnit = abs(request.entryPrice - request.stopPrice)
        val units = addRisk / riskPerUnit
        val addMarketValue = units * request.entryPrice

        if (position.marketValue + addMarketValue > state.equity * policy.maxSymbolExposurePct) {
            return denied(PortfolioRiskReason.SYMBOL_RISK_LIMIT)
        }

        if (state.availableCash - addMarketValue < state.equity * policy.capitalFloorPct) {
            return denied(PortfolioRiskReason.CAPITAL_FLOOR)
        }

        return PortfolioDecision(
            riskPermission = RiskPermission.ALLOWED,
            reasonCodes = listOf(PortfolioRiskReason.ALLOWED_ADD_TO_WINNER),
            positionSizeUnits = units,
            riskAmount = addRisk,
            stopPrice = request.stopPrice
        )
    }

    private fun validPricePair(entry: Double, stop: Double): Boolean =
        entry > 0.0 && stop > 0.0 && entry != stop

    private fun denied(reason: PortfolioRiskReason) = PortfolioDecision(
        riskPermission = RiskPermission.DENIED,
        reasonCodes = listOf(reason),
        positionSizeUnits = 0.0,
        riskAmount = 0.0,
        stopPrice = null
    )
}
