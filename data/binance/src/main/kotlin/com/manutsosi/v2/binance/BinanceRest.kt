package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit


data class BinanceRestMeta(val usedWeight1m: Int?, val responseCode: Int)

sealed interface BinanceRestResult<out T> {
    data class Success<T>(val value: T, val meta: BinanceRestMeta) : BinanceRestResult<T>
    data class RateLimited(val responseCode: Int, val retryAfterMs: Long?, val usedWeight1m: Int?) : BinanceRestResult<Nothing>
    data class HttpFailure(val responseCode: Int, val bodyPreview: String, val usedWeight1m: Int?) : BinanceRestResult<Nothing>
    data class NetworkFailure(val message: String) : BinanceRestResult<Nothing>
}

class BinancePublicRestClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    fun ping(): BinanceRestResult<Unit> = request(BinanceEndpoints.PING_PATH) { Unit }

    fun serverTime(): BinanceRestResult<Long> = request(BinanceEndpoints.TIME_PATH, BinanceJsonCodec::parseServerTime)

    fun exchangeInfo(): BinanceRestResult<BinanceExchangeInfo> =
        request(BinanceEndpoints.EXCHANGE_INFO_PATH, BinanceJsonCodec::parseExchangeInfo)

    fun klines(
        symbol: String,
        timeframe: Timeframe,
        limit: Int = 500,
        startTimeMs: Long? = null,
        endTimeMs: Long? = null
    ): BinanceRestResult<List<BinanceKline>> {
        require(limit in 1..1000)
        val safeSymbol = symbol.trim().uppercase(Locale.ROOT).also { require(it.isNotEmpty()) }
        val url = (BinanceEndpoints.REST_BASE + BinanceEndpoints.KLINES_PATH).toHttpUrl().newBuilder()
            .addQueryParameter("symbol", safeSymbol)
            .addQueryParameter("interval", BinanceIntervalCodec.encode(timeframe))
            .addQueryParameter("limit", limit.toString())
            .apply {
                startTimeMs?.let { addQueryParameter("startTime", it.toString()) }
                endTimeMs?.let { addQueryParameter("endTime", it.toString()) }
            }.build()
        return requestUrl(url.toString()) { BinanceJsonCodec.parseKlines(it, safeSymbol, timeframe) }
    }

    private fun <T> request(path: String, parser: (String) -> T): BinanceRestResult<T> =
        requestUrl(BinanceEndpoints.REST_BASE + path, parser)

    private fun <T> requestUrl(url: String, parser: (String) -> T): BinanceRestResult<T> {
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", "manutSosi-V2-public-market-data/0.6")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val used = response.headers["X-MBX-USED-WEIGHT-1M"]?.toIntOrNull()
                val code = response.code
                if (BinanceHttpOutcomePolicy.isRateLimited(code)) {
                    return BinanceRestResult.RateLimited(code, BinanceHttpOutcomePolicy.retryAfterMs(code, response.headers["Retry-After"]), used)
                }
                val body = response.body.string()
                if (!response.isSuccessful) {
                    return BinanceRestResult.HttpFailure(code, body.take(512), used)
                }
                try {
                    BinanceRestResult.Success(parser(body), BinanceRestMeta(used, code))
                } catch (t: Throwable) {
                    BinanceRestResult.NetworkFailure("decode failure: ${t.message ?: t::class.simpleName}")
                }
            }
        } catch (e: IOException) {
            BinanceRestResult.NetworkFailure(e.message ?: "network failure")
        }
    }
}
