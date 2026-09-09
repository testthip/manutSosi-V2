package com.manutsosi.v2.binance

/** Public market-data-only Binance endpoints. No authenticated/user-data host is used in V2 Step 4. */
object BinanceEndpoints {
    const val REST_BASE = "https://data-api.binance.vision"
    const val WS_BASE = "wss://data-stream.binance.vision:443"
    const val PING_PATH = "/api/v3/ping"
    const val TIME_PATH = "/api/v3/time"
    const val EXCHANGE_INFO_PATH = "/api/v3/exchangeInfo"
    const val KLINES_PATH = "/api/v3/klines"
}
