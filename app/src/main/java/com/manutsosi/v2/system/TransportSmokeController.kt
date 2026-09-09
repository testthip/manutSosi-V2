package com.manutsosi.v2.system

import android.os.Handler
import android.os.Looper
import com.manutsosi.v2.binance.BinanceTransportSmokeRunner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class TransportSmokeUiState(
    val running: Boolean = false,
    val summary: String = "NOT RUN",
    val rest: String = "NOT TESTED",
    val webSocket: String = "NOT TESTED",
    val spotUsdtCount: String = "—",
    val closedHistory: String = "—",
    val usedWeight: String = "—",
    val lastError: String = "—"
)

class TransportSmokeController(
    private val runner: BinanceTransportSmokeRunner = BinanceTransportSmokeRunner()
) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)

    fun run(onState: (TransportSmokeUiState) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        onState(TransportSmokeUiState(running = true, summary = "RUNNING", rest = "CHECKING", webSocket = "WAITING"))
        executor.execute {
            val result = try {
                runner.run()
            } catch (t: Throwable) {
                main.post {
                    running.set(false)
                    onState(TransportSmokeUiState(summary = "FAIL", lastError = t.message ?: t::class.java.simpleName))
                }
                return@execute
            }
            val state = TransportSmokeUiState(
                running = false,
                summary = if (result.restOk && result.webSocketOk && result.m15ClosedBars > 0 && result.h1ClosedBars > 0) "PASS" else "PARTIAL / FAIL",
                rest = if (result.restOk) "PUBLIC REST OK" else "REST FAIL",
                webSocket = if (result.webSocketOk) "LIVE KLINE OK" else "WS FAIL",
                spotUsdtCount = result.tradingSpotUsdtCount?.toString() ?: "—",
                closedHistory = "15m=${result.m15ClosedBars} · 1h=${result.h1ClosedBars}",
                usedWeight = result.usedWeight1m?.toString() ?: "—",
                lastError = result.error ?: "—"
            )
            main.post { running.set(false); onState(state) }
        }
    }

    override fun close() {
        executor.shutdownNow()
    }
}
