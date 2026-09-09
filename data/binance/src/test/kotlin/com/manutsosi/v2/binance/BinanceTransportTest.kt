package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe
import kotlin.test.*

class BinanceTransportTest {
    private val exchangeInfo = """{
      "serverTime": 1770000000000,
      "rateLimits":[{"rateLimitType":"REQUEST_WEIGHT","interval":"MINUTE","intervalNum":1,"limit":6000}],
      "symbols":[
        {"symbol":"PEPEUSDT","baseAsset":"PEPE","quoteAsset":"USDT","status":"TRADING","isSpotTradingAllowed":true},
        {"symbol":"OLDUSDT","baseAsset":"OLD","quoteAsset":"USDT","status":"BREAK","isSpotTradingAllowed":true},
        {"symbol":"ETHBTC","baseAsset":"ETH","quoteAsset":"BTC","status":"TRADING","isSpotTradingAllowed":true},
        {"symbol":"NOSPOTUSDT","baseAsset":"NOSPOT","quoteAsset":"USDT","status":"TRADING","isSpotTradingAllowed":false}
      ]
    }"""

    private fun row(open: Long) = """[$open,"1.0","2.0","0.5","1.5","100",${open + Timeframe.M15.millis - 1},"150",42,"60","90","0"]"""

    @Test fun NET_001_uses_market_data_only_hosts() {
        assertEquals("https://data-api.binance.vision", BinanceEndpoints.REST_BASE)
        assertEquals("wss://data-stream.binance.vision:443", BinanceEndpoints.WS_BASE)
    }

    @Test fun NET_002_public_transport_has_no_auth_material_contract() {
        val joined = listOf(BinanceEndpoints.EXCHANGE_INFO_PATH, BinanceEndpoints.KLINES_PATH, BinanceEndpoints.TIME_PATH).joinToString(" ")
        assertFalse(joined.contains("order", true)); assertFalse(joined.contains("listenKey", true))
    }

    @Test fun NET_003_exchange_info_filters_dynamic_trading_spot_usdt() {
        val parsed = BinanceJsonCodec.parseExchangeInfo(exchangeInfo)
        assertEquals(listOf("PEPEUSDT"), parsed.tradingSpotUsdtSymbols)
    }

    @Test fun NET_004_exchange_info_parses_request_weight_limit() {
        val parsed = BinanceJsonCodec.parseExchangeInfo(exchangeInfo)
        assertEquals(6000, parsed.rateLimits.single().limit)
    }

    @Test fun NET_005_rest_kline_parser_preserves_exact_strings() {
        val parsed = BinanceJsonCodec.parseKlines("[${row(0)}]", "PEPEUSDT", Timeframe.M15).single()
        assertEquals("1.0", parsed.open); assertEquals("1.5", parsed.close); assertEquals(42, parsed.tradeCount)
    }

    @Test fun NET_006_closed_rest_kline_uses_server_time_not_list_position() {
        val k = BinanceJsonCodec.parseKlines("[${row(0)}]", "PEPEUSDT", Timeframe.M15).single()
        assertFalse(k.isClosedAt(k.closeTimeMs)); assertTrue(k.isClosedAt(k.closeTimeMs + 1))
    }

    @Test fun NET_007_malformed_or_misaligned_rest_kline_fails_closed() {
        assertFails { BinanceJsonCodec.parseKlines("[[1,\"1\",\"2\",\"0\",\"1\",\"1\",2,\"1\",1,\"1\",\"1\"]]", "X", Timeframe.M15) }
    }

    @Test fun NET_008_only_canonical_15m_and_1h_intervals_are_mapped() {
        assertEquals(Timeframe.M15, BinanceIntervalCodec.decode("15m")); assertEquals(Timeframe.H1, BinanceIntervalCodec.decode("1h")); assertNull(BinanceIntervalCodec.decode("1m"))
    }

    @Test fun NET_009_stream_names_are_lowercase_deduped_and_two_timeframes() {
        val streams = BinanceStreamPlanner.plan(listOf("BTCUSDT", "BTCUSDT")).single().streams
        assertEquals(listOf("btcusdt@kline_15m", "btcusdt@kline_1h"), streams)
    }

    @Test fun NET_010_stream_planner_batches_bounded_below_official_max() {
        val symbols = (1..600).map { "S${it}USDT" }
        val batches = BinanceStreamPlanner.plan(symbols, maxStreamsPerConnection = 512)
        assertTrue(batches.size > 1); assertTrue(batches.all { it.streams.size <= 512 && it.streams.size <= 1024 })
    }

    @Test fun NET_011_combined_stream_url_is_market_data_only() {
        val url = BinanceStreamPlanner.plan(listOf("BTCUSDT")).single().url
        assertTrue(url.startsWith("wss://data-stream.binance.vision:443/stream?streams=")); assertFalse(url.contains("listenKey", true))
    }

    @Test fun NET_012_live_websocket_kline_cannot_enter_closed_candle_path() {
        val e = wsEvent(closed = false); assertFalse(CanonicalClosedCandleGate.accepts(e))
    }

    @Test fun NET_013_closed_websocket_kline_can_enter_closed_candle_path() {
        val e = wsEvent(closed = true); assertTrue(CanonicalClosedCandleGate.accepts(e))
    }

    @Test fun NET_014_combined_websocket_payload_parses_kline() {
        val msg = BinanceJsonCodec.parseStreamMessage(wsJson(closed = true))
        assertIs<BinanceStreamMessage.Kline>(msg); assertEquals("BTCUSDT", msg.event.symbol); assertTrue(msg.event.closed)
    }

    @Test fun NET_015_server_shutdown_is_explicit_reconnect_signal() {
        val msg = BinanceJsonCodec.parseStreamMessage("{\"stream\":\"!serverShutdown\",\"data\":{\"e\":\"serverShutdown\",\"E\":1770123456789}}")
        assertIs<BinanceStreamMessage.ServerShutdown>(msg); assertEquals(1770123456789, msg.eventTimeMs)
    }

    @Test fun NET_016_429_retry_after_seconds_are_bounded_and_converted() {
        assertEquals(5_000, BinanceHttpOutcomePolicy.retryAfterMs(429,"5")); assertEquals(86_400_000, BinanceHttpOutcomePolicy.retryAfterMs(429,"999999"))
    }

    @Test fun NET_017_418_is_rate_limited_and_honors_retry_after() {
        assertTrue(BinanceHttpOutcomePolicy.isRateLimited(418)); assertEquals(2_000, BinanceHttpOutcomePolicy.retryAfterMs(418,"2"))
    }

    @Test fun NET_018_non_rate_limit_http_status_never_fabricates_retry_after() {
        assertFalse(BinanceHttpOutcomePolicy.isRateLimited(500)); assertNull(BinanceHttpOutcomePolicy.retryAfterMs(500,"5"))
    }

    @Test fun NET_019_websocket_reconnect_backoff_is_capped_and_jitter_bounded() {
        var attempt=0; var last=0L
        repeat(20) { val d=WebSocketReconnectPolicy.next(attempt,1000); attempt=d.attempt; last=d.delayMs }
        assertTrue(last <= 61_000); assertFails { WebSocketReconnectPolicy.next(0,1001) }
    }

    @Test fun NET_020_stale_websocket_generation_cannot_mutate_new_connection() {
        val m=ReconnectStateMachine(); val first=m.start(); val second=m.stop(); assertEquals(ReconnectPhase.STOPPED,second.phase)
        m.onOpen(first.generation); assertEquals(ReconnectPhase.STOPPED,m.snapshot().phase)
        val fresh=m.start(); m.onFailure(first.generation); assertEquals(fresh,m.snapshot())
    }

    @Test fun NET_021_duplicate_failure_for_same_generation_is_single_backoff_transition() {
        val m=ReconnectStateMachine(); val g=m.start().generation
        val first=m.onFailure(g); val duplicate=m.onFailure(g)
        assertEquals(ReconnectPhase.BACKING_OFF, first.phase)
        assertEquals(first, duplicate)
        assertEquals(1, duplicate.attempt)
    }

    private fun wsEvent(closed:Boolean)=BinanceKlineEvent(1,"BTCUSDT",Timeframe.M15,0,Timeframe.M15.millis-1,"1","2","0.5","1.5","10","15",3,closed)
    private fun wsJson(closed:Boolean)="""{"stream":"btcusdt@kline_15m","data":{"e":"kline","E":1,"s":"BTCUSDT","k":{"t":0,"T":${Timeframe.M15.millis-1},"s":"BTCUSDT","i":"15m","o":"1","c":"1.5","h":"2","l":"0.5","v":"10","q":"15","n":3,"x":$closed}}}"""
}
