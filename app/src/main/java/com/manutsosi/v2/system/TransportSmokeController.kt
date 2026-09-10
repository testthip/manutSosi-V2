package com.manutsosi.v2.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.manutsosi.v2.binance.BinanceTransportSmokeRunner
import com.manutsosi.v2.local.LocalMarketStore
import com.manutsosi.v2.local.StoredTransportEvidence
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
    val evidenceSave: String = "NOT SAVED",
    val lastError: String = "—"
)

class TransportSmokeController(
    context: Context,
    private val runner: BinanceTransportSmokeRunner = BinanceTransportSmokeRunner(),
    private val store: LocalMarketStore = LocalMarketStore(context.applicationContext)
) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)

    fun run(onState: (TransportSmokeUiState) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        onState(TransportSmokeUiState(running = true, summary = "RUNNING", rest = "CHECKING", webSocket = "WAITING", evidenceSave = "WAITING"))
        executor.execute {
            val result = try {
                runner.run()
            } catch (t: Throwable) {
                main.post {
                    running.set(false)
                    onState(TransportSmokeUiState(summary = "FAIL", evidenceSave = "NOT SAVED", lastError = t.message ?: t::class.java.simpleName))
                }
                return@execute
            }
            val summary = if (result.restOk && result.webSocketOk && result.m15ClosedBars > 0 && result.h1ClosedBars > 0) "PASS" else "PARTIAL / FAIL"
            val evidenceStatus = try {
                store.saveTransportEvidence(
                    StoredTransportEvidence(
                        capturedAtMs = System.currentTimeMillis(),
                        summary = summary,
                        restOk = result.restOk,
                        webSocketOk = result.webSocketOk,
                        tradingSpotUsdtCount = result.tradingSpotUsdtCount,
                        m15ClosedBars = result.m15ClosedBars,
                        h1ClosedBars = result.h1ClosedBars,
                        usedWeight1m = result.usedWeight1m,
                        lastError = result.error
                    )
                )
                "ROOM SAVED"
            } catch (t: Throwable) {
                "SAVE FAIL"
            }
            val state = TransportSmokeUiState(
                running = false,
                summary = summary,
                rest = if (result.restOk) "PUBLIC REST OK" else "REST FAIL",
                webSocket = if (result.webSocketOk) "LIVE KLINE OK" else "WS FAIL",
                spotUsdtCount = result.tradingSpotUsdtCount?.toString() ?: "—",
                closedHistory = "15m=${result.m15ClosedBars} · 1h=${result.h1ClosedBars}",
                usedWeight = result.usedWeight1m?.toString() ?: "—",
                evidenceSave = evidenceStatus,
                lastError = result.error ?: "—"
            )
            main.post { running.set(false); onState(state) }
        }
    }

    override fun close() {
        executor.shutdownNow()
    }
}
