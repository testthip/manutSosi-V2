package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import java.util.Locale

object BinanceJsonCodec {
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    fun parseServerTime(text: String): Long =
        json.parseToJsonElement(text).jsonObject.requiredLong("serverTime")

    fun parseExchangeInfo(text: String): BinanceExchangeInfo {
        val root = json.parseToJsonElement(text).jsonObject
        val limits = root["rateLimits"]?.jsonArray?.map { item ->
            val o = item.jsonObject
            BinanceRateLimit(
                rateLimitType = o.requiredString("rateLimitType"),
                interval = o.requiredString("interval"),
                intervalNum = o.requiredInt("intervalNum"),
                limit = o.requiredInt("limit")
            )
        }.orEmpty()
        val symbols = root["symbols"]?.jsonArray?.map { item ->
            val o = item.jsonObject
            BinanceSymbolInfo(
                symbol = o.requiredString("symbol"),
                baseAsset = o.requiredString("baseAsset"),
                quoteAsset = o.requiredString("quoteAsset"),
                status = o.requiredString("status"),
                spotTradingAllowed = o["isSpotTradingAllowed"]?.jsonPrimitive?.boolean ?: false
            )
        }.orEmpty()
        return BinanceExchangeInfo(
            serverTimeMs = root["serverTime"]?.jsonPrimitive?.longOrNull,
            rateLimits = limits,
            symbols = symbols
        )
    }

    fun parseKlines(text: String, symbol: String, timeframe: Timeframe): List<BinanceKline> {
        val rows = json.parseToJsonElement(text).jsonArray
        return rows.mapIndexed { index, row -> parseKlineRow(row, symbol, timeframe, index) }
    }

    private fun parseKlineRow(row: JsonElement, symbol: String, timeframe: Timeframe, index: Int): BinanceKline {
        val a = row as? JsonArray ?: error("kline[$index] is not an array")
        require(a.size >= 11) { "kline[$index] missing required fields" }
        val openTime = a[0].jsonPrimitive.long
        val closeTime = a[6].jsonPrimitive.long
        require(openTime >= 0L && closeTime >= openTime) { "kline[$index] invalid time range" }
        require(openTime % timeframe.millis == 0L) { "kline[$index] open time is not aligned to ${timeframe.name}" }
        return BinanceKline(
            symbol = symbol.uppercase(Locale.ROOT),
            timeframe = timeframe,
            openTimeMs = openTime,
            closeTimeMs = closeTime,
            open = a[1].jsonPrimitive.content,
            high = a[2].jsonPrimitive.content,
            low = a[3].jsonPrimitive.content,
            close = a[4].jsonPrimitive.content,
            volume = a[5].jsonPrimitive.content,
            quoteVolume = a[7].jsonPrimitive.content,
            tradeCount = a[8].jsonPrimitive.long,
            takerBuyBaseVolume = a[9].jsonPrimitive.content,
            takerBuyQuoteVolume = a[10].jsonPrimitive.content
        )
    }

    fun parseStreamMessage(text: String): BinanceStreamMessage = try {
        val root = json.parseToJsonElement(text).jsonObject
        val payload = root["data"]?.let { it as? JsonObject } ?: root
        when (val eventType = payload["e"]?.jsonPrimitive?.contentOrNull) {
            "serverShutdown" -> BinanceStreamMessage.ServerShutdown(payload["E"]?.jsonPrimitive?.longOrNull)
            "kline" -> parseKlineEvent(payload)
            else -> BinanceStreamMessage.Ignored(eventType)
        }
    } catch (t: Throwable) {
        BinanceStreamMessage.Malformed(t.message ?: t::class.simpleName.orEmpty())
    }

    private fun parseKlineEvent(payload: JsonObject): BinanceStreamMessage {
        val k = payload["k"]?.jsonObject ?: return BinanceStreamMessage.Malformed("missing kline payload")
        val tf = BinanceIntervalCodec.decode(k.requiredString("i"))
            ?: return BinanceStreamMessage.Ignored("unsupported-kline-interval")
        val event = BinanceKlineEvent(
            eventTimeMs = payload.requiredLong("E"),
            symbol = k.requiredString("s").uppercase(Locale.ROOT),
            timeframe = tf,
            openTimeMs = k.requiredLong("t"),
            closeTimeMs = k.requiredLong("T"),
            open = k.requiredString("o"),
            high = k.requiredString("h"),
            low = k.requiredString("l"),
            close = k.requiredString("c"),
            volume = k.requiredString("v"),
            quoteVolume = k.requiredString("q"),
            tradeCount = k.requiredLong("n"),
            closed = k["x"]?.jsonPrimitive?.boolean ?: false
        )
        if (event.closeTimeMs < event.openTimeMs || event.openTimeMs % tf.millis != 0L) {
            return BinanceStreamMessage.Malformed("invalid kline time range/alignment")
        }
        return BinanceStreamMessage.Kline(event)
    }

    private fun JsonObject.requiredString(name: String): String =
        this[name]?.jsonPrimitive?.contentOrNull ?: error("missing $name")
    private fun JsonObject.requiredLong(name: String): Long =
        this[name]?.jsonPrimitive?.longOrNull ?: error("missing/invalid $name")
    private fun JsonObject.requiredInt(name: String): Int =
        this[name]?.jsonPrimitive?.int ?: error("missing/invalid $name")
}
