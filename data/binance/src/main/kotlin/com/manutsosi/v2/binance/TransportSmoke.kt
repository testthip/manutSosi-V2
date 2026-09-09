package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe

data class TransportSmokeResult(
    val restOk: Boolean,
    val serverTimeMs: Long?,
    val tradingSpotUsdtCount: Int?,
    val m15ClosedBars: Int,
    val h1ClosedBars: Int,
    val webSocketOk: Boolean,
    val webSocketClosedFlag: Boolean?,
    val usedWeight1m: Int?,
    val error: String?
)

class BinanceTransportSmokeRunner(
    private val rest: BinancePublicRestClient = BinancePublicRestClient(),
    private val wsProbe: BinanceWebSocketProbe = BinanceWebSocketProbe()
) {
    fun run(symbol: String = "BTCUSDT"): TransportSmokeResult {
        val time = rest.serverTime()
        if (time !is BinanceRestResult.Success) return fail("serverTime", time)
        val exchange = rest.exchangeInfo()
        if (exchange !is BinanceRestResult.Success) return fail("exchangeInfo", exchange)
        val m15 = rest.klines(symbol, Timeframe.M15, limit = 3)
        if (m15 !is BinanceRestResult.Success) return fail("m15 klines", m15)
        val h1 = rest.klines(symbol, Timeframe.H1, limit = 3)
        if (h1 !is BinanceRestResult.Success) return fail("h1 klines", h1)
        val serverTime = time.value
        val probe = wsProbe.awaitFirstKline(symbol, Timeframe.M15)
        return TransportSmokeResult(
            restOk = true,
            serverTimeMs = serverTime,
            tradingSpotUsdtCount = exchange.value.tradingSpotUsdtSymbols.size,
            m15ClosedBars = m15.value.count { it.isClosedAt(serverTime) },
            h1ClosedBars = h1.value.count { it.isClosedAt(serverTime) },
            webSocketOk = probe.isSuccess,
            webSocketClosedFlag = probe.getOrNull()?.closed,
            usedWeight1m = listOf(exchange.meta.usedWeight1m, m15.meta.usedWeight1m, h1.meta.usedWeight1m).filterNotNull().maxOrNull(),
            error = probe.exceptionOrNull()?.message
        )
    }

    private fun fail(stage: String, result: BinanceRestResult<*>): TransportSmokeResult = TransportSmokeResult(
        restOk = false,
        serverTimeMs = null,
        tradingSpotUsdtCount = null,
        m15ClosedBars = 0,
        h1ClosedBars = 0,
        webSocketOk = false,
        webSocketClosedFlag = null,
        usedWeight1m = when (result) {
            is BinanceRestResult.RateLimited -> result.usedWeight1m
            is BinanceRestResult.HttpFailure -> result.usedWeight1m
            is BinanceRestResult.Success -> result.meta.usedWeight1m
            else -> null
        },
        error = "$stage: " + when (result) {
            is BinanceRestResult.RateLimited -> "rate limited ${result.responseCode}, retry=${result.retryAfterMs}ms"
            is BinanceRestResult.HttpFailure -> "HTTP ${result.responseCode}"
            is BinanceRestResult.NetworkFailure -> result.message
            is BinanceRestResult.Success -> "unexpected"
        }
    )
}
