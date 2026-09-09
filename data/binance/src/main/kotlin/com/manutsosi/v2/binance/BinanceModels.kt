package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe

data class BinanceRateLimit(
    val rateLimitType: String,
    val interval: String,
    val intervalNum: Int,
    val limit: Int
)

data class BinanceSymbolInfo(
    val symbol: String,
    val baseAsset: String,
    val quoteAsset: String,
    val status: String,
    val spotTradingAllowed: Boolean
) {
    val isTradingSpotUsdt: Boolean
        get() = quoteAsset == "USDT" && status == "TRADING" && spotTradingAllowed
}

data class BinanceExchangeInfo(
    val serverTimeMs: Long?,
    val rateLimits: List<BinanceRateLimit>,
    val symbols: List<BinanceSymbolInfo>
) {
    val tradingSpotUsdtSymbols: List<String>
        get() = symbols.asSequence().filter { it.isTradingSpotUsdt }.map { it.symbol }.distinct().sorted().toList()
}

data class BinanceKline(
    val symbol: String,
    val timeframe: Timeframe,
    val openTimeMs: Long,
    val closeTimeMs: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    val quoteVolume: String,
    val tradeCount: Long,
    val takerBuyBaseVolume: String,
    val takerBuyQuoteVolume: String
) {
    fun isClosedAt(serverTimeMs: Long): Boolean = closeTimeMs < serverTimeMs
}

data class BinanceKlineEvent(
    val eventTimeMs: Long,
    val symbol: String,
    val timeframe: Timeframe,
    val openTimeMs: Long,
    val closeTimeMs: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    val quoteVolume: String,
    val tradeCount: Long,
    val closed: Boolean
)

sealed interface BinanceStreamMessage {
    data class Kline(val event: BinanceKlineEvent) : BinanceStreamMessage
    data class ServerShutdown(val eventTimeMs: Long?) : BinanceStreamMessage
    data class Ignored(val eventType: String?) : BinanceStreamMessage
    data class Malformed(val reason: String) : BinanceStreamMessage
}
