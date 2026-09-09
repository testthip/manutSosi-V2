package com.manutsosi.v2.model

enum class SetupStatus { READY, WATCH, NO_SETUP, BLOCKED }
enum class Timeframe(val millis: Long) { M15(15 * 60_000L), H1(60 * 60_000L) }
data class CandleKey(val symbol: String, val timeframe: Timeframe, val openTimeMs: Long)
data class ClosedCandle(val key: CandleKey, val closeTimeMs: Long)
enum class MonitoringState { STOPPED, STARTING, SYNCING, ACTIVE, RECONNECTING, RECOVERING, DEGRADED }
