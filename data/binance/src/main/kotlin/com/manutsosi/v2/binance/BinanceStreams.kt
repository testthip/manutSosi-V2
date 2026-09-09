package com.manutsosi.v2.binance

import com.manutsosi.v2.model.Timeframe
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.atomic.AtomicBoolean


interface BinanceStreamObserver {
    fun onOpen() {}
    fun onKline(event: BinanceKlineEvent) {}
    fun onServerShutdown() {}
    fun onFailure(message: String) {}
    fun onClosed() {}
}

/** One bounded combined-stream connection with watchdog + capped reconnect. */
class ManagedBinanceStream(
    private val batch: BinanceStreamBatch,
    private val observer: BinanceStreamObserver,
    private val client: OkHttpClient = OkHttpClient.Builder().build(),
    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor(),
    private val connectWatchdogMs: Long = 10_000L,
    private val jitterProvider: () -> Long = { ThreadLocalRandom.current().nextLong(0L, 1_001L) }
) : AutoCloseable {
    init { require(connectWatchdogMs in 1_000L..60_000L) }
    private val desired = AtomicBoolean(false)
    private val machine = ReconnectStateMachine()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var reconnectScheduledFor: Long? = null

    fun start() {
        if (!desired.compareAndSet(false, true)) return
        val s = machine.start()
        connect(s.generation)
    }

    fun stop() {
        desired.set(false)
        reconnectScheduledFor = null
        machine.stop()
        socket?.close(1000, "stopped")
        socket = null
    }

    private fun connect(generation: Long) {
        if (!desired.get() || machine.snapshot().generation != generation) return
        val request = Request.Builder().url(batch.url).build()
        val opened = AtomicBoolean(false)
        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!desired.get() || machine.snapshot().generation != generation) {
                    webSocket.close(1000, "stale generation")
                    return
                }
                opened.set(true)
                machine.onOpen(generation)
                observer.onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                when (val decoded = BinanceJsonCodec.parseStreamMessage(text)) {
                    is BinanceStreamMessage.Kline -> observer.onKline(decoded.event)
                    is BinanceStreamMessage.ServerShutdown -> {
                        observer.onServerShutdown()
                        webSocket.close(1012, "server shutdown")
                    }
                    is BinanceStreamMessage.Malformed -> observer.onFailure("malformed stream: ${decoded.reason}")
                    is BinanceStreamMessage.Ignored -> Unit
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!desired.get() || machine.snapshot().generation != generation) return
                observer.onFailure(t.message ?: "websocket failure")
                scheduleReconnect(generation)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                observer.onClosed()
                if (desired.get() && machine.snapshot().generation == generation) scheduleReconnect(generation)
            }
        })
        scheduler.schedule({
            if (desired.get() && machine.snapshot().generation == generation && !opened.get()) {
                socket?.cancel()
                observer.onFailure("connect watchdog timeout")
                scheduleReconnect(generation)
            }
        }, connectWatchdogMs, TimeUnit.MILLISECONDS)
    }

    @Synchronized private fun scheduleReconnect(failedGeneration: Long) {
        if (!desired.get() || machine.snapshot().generation != failedGeneration) return
        if (reconnectScheduledFor == failedGeneration) return
        val failed = machine.onFailure(failedGeneration)
        if (failed.phase != ReconnectPhase.BACKING_OFF) return
        reconnectScheduledFor = failedGeneration
        val delay = WebSocketReconnectPolicy.next(
            (failed.attempt - 1).coerceAtLeast(0),
            jitterProvider().coerceIn(0L, 1_000L)
        ).delayMs
        scheduler.schedule({
            val next = synchronized(this) {
                if (!desired.get() || reconnectScheduledFor != failedGeneration) return@synchronized null
                reconnectScheduledFor = null
                machine.retry(failedGeneration).takeIf { it.phase == ReconnectPhase.CONNECTING }
            }
            if (next != null) connect(next.generation)
        }, delay, TimeUnit.MILLISECONDS)
    }

    override fun close() {
        stop()
        scheduler.shutdownNow()
    }
}

/** Manual phone-smoke helper; not the production monitoring lifecycle. */
class BinanceWebSocketProbe(private val client: OkHttpClient = OkHttpClient.Builder().build()) {
    fun awaitFirstKline(symbol: String, timeframe: Timeframe, timeoutMs: Long = 12_000L): Result<BinanceKlineEvent> {
        val batch = BinanceStreamPlanner.plan(listOf(symbol), listOf(timeframe), 8).single()
        val latch = CountDownLatch(1)
        var result: Result<BinanceKlineEvent>? = null
        val ws = client.newWebSocket(Request.Builder().url(batch.url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val decoded = BinanceJsonCodec.parseStreamMessage(text)
                if (decoded is BinanceStreamMessage.Kline) {
                    result = Result.success(decoded.event)
                    latch.countDown()
                    webSocket.close(1000, "probe complete")
                }
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                result = Result.failure(t)
                latch.countDown()
            }
        })
        val completed = latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        if (!completed) {
            ws.cancel()
            return Result.failure(IllegalStateException("websocket probe timeout"))
        }
        return result ?: Result.failure(IllegalStateException("websocket probe ended without kline"))
    }
}
