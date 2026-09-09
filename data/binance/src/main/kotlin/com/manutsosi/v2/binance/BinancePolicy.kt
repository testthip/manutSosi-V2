package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe
import java.util.Locale

object BinanceIntervalCodec {
    fun encode(timeframe: Timeframe): String = when (timeframe) {
        Timeframe.M15 -> "15m"
        Timeframe.H1 -> "1h"
    }

    fun decode(value: String): Timeframe? = when (value) {
        "15m" -> Timeframe.M15
        "1h" -> Timeframe.H1
        else -> null
    }
}

object BinanceHttpOutcomePolicy {
    fun retryAfterMs(code: Int, headerValue: String?): Long? {
        if (code != 418 && code != 429) return null
        val seconds = headerValue?.trim()?.toLongOrNull() ?: return null
        if (seconds < 0L) return null
        return seconds.coerceAtMost(86_400L) * 1_000L
    }

    fun isRateLimited(code: Int): Boolean = code == 418 || code == 429
}

data class BinanceStreamBatch(val streams: List<String>) {
    init { require(streams.isNotEmpty()); require(streams.size <= 1024) }
    val url: String get() = BinanceEndpoints.WS_BASE + "/stream?streams=" + streams.joinToString("/")
}

object BinanceStreamPlanner {
    const val DEFAULT_MAX_STREAMS_PER_CONNECTION = 512

    fun plan(
        symbols: Collection<String>,
        timeframes: List<Timeframe> = listOf(Timeframe.M15, Timeframe.H1),
        maxStreamsPerConnection: Int = DEFAULT_MAX_STREAMS_PER_CONNECTION
    ): List<BinanceStreamBatch> {
        require(maxStreamsPerConnection in 1..1024)
        require(timeframes.isNotEmpty())
        val normalizedSymbols = symbols.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toList()
        if (normalizedSymbols.isEmpty()) return emptyList()
        val streams = normalizedSymbols.flatMap { symbol ->
            require(symbol.none { it == '/' || it == '?' || it == '&' || it == '@' || it.isWhitespace() }) { "unsafe symbol" }
            timeframes.distinct().map { tf ->
                symbol.lowercase(Locale.ROOT) + "@kline_" + BinanceIntervalCodec.encode(tf)
            }
        }.distinct()
        return streams.chunked(maxStreamsPerConnection).map(::BinanceStreamBatch)
    }
}

object CanonicalClosedCandleGate {
    fun accepts(event: BinanceKlineEvent): Boolean = event.closed
}

data class ReconnectDelay(val attempt: Int, val delayMs: Long)

object WebSocketReconnectPolicy {
    fun next(attemptBeforeFailure: Int, jitterMs: Long = 0L): ReconnectDelay {
        require(attemptBeforeFailure >= 0)
        require(jitterMs in 0L..1_000L)
        val nextAttempt = attemptBeforeFailure + 1
        val exponent = (nextAttempt - 1).coerceAtMost(5)
        val base = (1_000L shl exponent).coerceAtMost(60_000L)
        return ReconnectDelay(nextAttempt, (base + jitterMs).coerceAtMost(61_000L))
    }
}

enum class ReconnectPhase { STOPPED, CONNECTING, OPEN, BACKING_OFF }
data class ReconnectSnapshot(val generation: Long, val attempt: Int, val phase: ReconnectPhase)

class ReconnectStateMachine {
    private var state = ReconnectSnapshot(0, 0, ReconnectPhase.STOPPED)
    @Synchronized fun start(): ReconnectSnapshot {
        state = ReconnectSnapshot(state.generation + 1, 0, ReconnectPhase.CONNECTING)
        return state
    }
    @Synchronized fun onOpen(generation: Long): ReconnectSnapshot {
        if (generation != state.generation || state.phase == ReconnectPhase.STOPPED) return state
        state = state.copy(attempt = 0, phase = ReconnectPhase.OPEN)
        return state
    }
    @Synchronized fun onFailure(generation: Long): ReconnectSnapshot {
        if (generation != state.generation || state.phase == ReconnectPhase.STOPPED || state.phase == ReconnectPhase.BACKING_OFF) return state
        state = state.copy(attempt = state.attempt + 1, phase = ReconnectPhase.BACKING_OFF)
        return state
    }
    @Synchronized fun retry(generation: Long): ReconnectSnapshot {
        if (generation != state.generation || state.phase != ReconnectPhase.BACKING_OFF) return state
        state = ReconnectSnapshot(state.generation + 1, state.attempt, ReconnectPhase.CONNECTING)
        return state
    }
    @Synchronized fun stop(): ReconnectSnapshot {
        state = ReconnectSnapshot(state.generation + 1, 0, ReconnectPhase.STOPPED)
        return state
    }
    @Synchronized fun snapshot(): ReconnectSnapshot = state
}
