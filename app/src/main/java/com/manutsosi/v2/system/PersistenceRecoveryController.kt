package com.manutsosi.v2.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.manutsosi.v2.binance.BinanceKline
import com.manutsosi.v2.binance.BinancePublicRestClient
import com.manutsosi.v2.binance.BinanceRestResult
import com.manutsosi.v2.contracts.CandleGapPolicy
import com.manutsosi.v2.contracts.RecoveryState
import com.manutsosi.v2.contracts.RecoveryTransitionPolicy
import com.manutsosi.v2.local.DatabaseVersionPolicy
import com.manutsosi.v2.local.LocalMarketStore
import com.manutsosi.v2.local.PersistedClosedCandle
import com.manutsosi.v2.local.RecoveryCheckpointPolicy
import com.manutsosi.v2.local.RecoveryFetchPlanner
import com.manutsosi.v2.local.StoredEvidencePolicy
import com.manutsosi.v2.local.StoredRecoveryJournal
import com.manutsosi.v2.model.Timeframe
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

data class PersistenceUiState(
    val running: Boolean = false,
    val database: String = "ROOM SQLITE",
    val schema: String = "v${DatabaseVersionPolicy.CURRENT_SCHEMA_VERSION}",
    val storedSmoke: String = "LOADING",
    val recovery: String = "NOT RUN",
    val candleRows: String = "15m=— · 1h=—",
    val unresolvedGaps: String = "—",
    val lastError: String = "—"
)

private data class TimeframeRecoveryResult(
    val ok: Boolean,
    val rows: Int,
    val gaps: Int,
    val error: String?
)

class PersistenceRecoveryController(
    context: Context,
    private val rest: BinancePublicRestClient = BinancePublicRestClient(),
    private val store: LocalMarketStore = LocalMarketStore(context.applicationContext)
) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)

    fun load(onState: (PersistenceUiState) -> Unit) {
        executor.execute {
            val state = try { snapshot() } catch (t: Throwable) {
                PersistenceUiState(storedSmoke = "DB READ FAIL", lastError = t.message ?: t::class.java.simpleName)
            }
            main.post { onState(state) }
        }
    }

    fun runRecoverySmoke(symbol: String = "BTCUSDT", onState: (PersistenceUiState) -> Unit) {
        if (!running.compareAndSet(false, true)) return
        onState(PersistenceUiState(running = true, storedSmoke = "LOADING", recovery = "RECONCILING", lastError = "—"))
        executor.execute {
            try {
                val now = System.currentTimeMillis()
                val serverTime = rest.serverTime()
                if (serverTime !is BinanceRestResult.Success) {
                    val error = "serverTime: ${describeFailure(serverTime)}"
                    store.saveRecoveryJournal(StoredRecoveryJournal(now, symbol, RecoveryState.DEGRADED.name, 1, store.candleCount(symbol, Timeframe.M15), store.candleCount(symbol, Timeframe.H1), error))
                    val state = snapshot().copy(recovery = RecoveryState.DEGRADED.name, lastError = error)
                    main.post { running.set(false); onState(state) }
                    return@execute
                }

                val started = RecoveryTransitionPolicy.beginReconcile(RecoveryState.RECOVERY_REQUIRED)
                val r15 = recover(symbol, Timeframe.M15, serverTime.value)
                val r1h = recover(symbol, Timeframe.H1, serverTime.value)
                val gaps = r15.gaps + r1h.gaps
                val networkOk = r15.error == null && r1h.error == null
                val final = RecoveryTransitionPolicy.onReconcileResult(started, gapsResolved = gaps == 0 && r15.ok && r1h.ok, networkOk = networkOk)
                val error = listOfNotNull(r15.error, r1h.error).joinToString(" | ").ifBlank { null }
                store.saveRecoveryJournal(StoredRecoveryJournal(now, symbol, final.name, gaps, r15.rows, r1h.rows, error))
                val state = snapshot().copy(recovery = final.name, unresolvedGaps = gaps.toString(), lastError = error ?: "—")
                main.post { running.set(false); onState(state) }
            } catch (t: Throwable) {
                val error = "PERSISTENCE RECOVERY: ${t.message ?: t::class.java.simpleName}"
                main.post {
                    running.set(false)
                    onState(PersistenceUiState(recovery = RecoveryState.DEGRADED.name, storedSmoke = "DB/RECOVERY ERROR", unresolvedGaps = "?", lastError = error))
                }
            }
        }
    }

    private fun recover(symbol: String, timeframe: Timeframe, serverTimeMs: Long): TimeframeRecoveryResult {
        val originalLast = store.checkpointOpenTimeMs(symbol, timeframe)
        val plan = RecoveryFetchPlanner.plan(originalLast, serverTimeMs, timeframe)
        if (!plan.aligned) return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: MISALIGNED CHECKPOINT")
        if (!plan.canCompleteWithinBound) return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: RECOVERY WINDOW EXCEEDS BOUND")

        var cursor = plan.startTimeMs
        var pages = 0
        while (cursor != null && cursor <= plan.expectedLastClosedOpenTimeMs) {
            if (pages >= RecoveryFetchPlanner.MAX_PAGES_PER_RUN) {
                store.rollbackRecovery(symbol, timeframe, originalLast)
                return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: PAGE BOUND")
            }
            val remaining = ((plan.expectedLastClosedOpenTimeMs - cursor) / timeframe.millis + 1L).coerceAtLeast(1L)
            val limit = min(RecoveryFetchPlanner.PAGE_SIZE.toLong(), remaining).toInt()
            val response = rest.klines(
                symbol = symbol,
                timeframe = timeframe,
                limit = limit,
                startTimeMs = cursor,
                endTimeMs = plan.expectedLastClosedOpenTimeMs + timeframe.millis - 1L
            )
            if (response !is BinanceRestResult.Success) {
                store.rollbackRecovery(symbol, timeframe, originalLast)
                return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: ${describeFailure(response)}")
            }
            val closed = response.value
                .filter { it.isClosedAt(serverTimeMs) && it.openTimeMs in cursor..plan.expectedLastClosedOpenTimeMs }
                .sortedBy { it.openTimeMs }
            if (closed.isEmpty()) {
                store.rollbackRecovery(symbol, timeframe, originalLast)
                return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: EMPTY AUTHORITATIVE PAGE")
            }
            store.saveClosedCandles(closed.map(::persisted), System.currentTimeMillis())
            val next = closed.last().openTimeMs + timeframe.millis
            if (next <= cursor) {
                store.rollbackRecovery(symbol, timeframe, originalLast)
                return TimeframeRecoveryResult(false, store.candleCount(symbol, timeframe), 1, "${timeframe.name}: NON-ADVANCING PAGE")
            }
            cursor = if (next > plan.expectedLastClosedOpenTimeMs) null else next
            pages++
        }

        val verificationBase = originalLast ?: ((plan.startTimeMs ?: plan.expectedLastClosedOpenTimeMs) - timeframe.millis)
        val authoritative = store.closedOpenTimes(symbol, timeframe, verificationBase, plan.expectedLastClosedOpenTimeMs)
        val gaps = CandleGapPolicy.detect(symbol, timeframe, verificationBase, plan.expectedLastClosedOpenTimeMs, authoritative).sumOf { it.count }
        val complete = RecoveryCheckpointPolicy.mayAdvance(
            aligned = plan.aligned,
            unresolvedGaps = gaps,
            highestPersistedOpenTimeMs = store.maxCandleOpenTimeMs(symbol, timeframe),
            expectedLastClosedOpenTimeMs = plan.expectedLastClosedOpenTimeMs
        )
        if (complete) {
            store.commitRecoveryCheckpoint(symbol, timeframe, plan.expectedLastClosedOpenTimeMs, System.currentTimeMillis())
        } else {
            store.rollbackRecovery(symbol, timeframe, originalLast)
        }
        return TimeframeRecoveryResult(complete, store.candleCount(symbol, timeframe), gaps, if (complete) null else "${timeframe.name}: UNRESOLVED GAP")
    }

    private fun persisted(k: BinanceKline) = PersistedClosedCandle(
        symbol = k.symbol,
        timeframe = k.timeframe,
        openTimeMs = k.openTimeMs,
        closeTimeMs = k.closeTimeMs,
        open = k.open,
        high = k.high,
        low = k.low,
        close = k.close,
        volume = k.volume,
        quoteVolume = k.quoteVolume,
        tradeCount = k.tradeCount,
        takerBuyBaseVolume = k.takerBuyBaseVolume,
        takerBuyQuoteVolume = k.takerBuyQuoteVolume
    )

    private fun snapshot(): PersistenceUiState {
        val evidence = store.latestTransportEvidence()
        val journal = store.latestRecoveryJournal()
        val stored = when {
            evidence == null -> "NONE"
            StoredEvidencePolicy.mayPresentAsCurrent(evidence.capturedAtMs) -> "CURRENT" // policy is fail-closed; retained for explicitness
            else -> "${evidence.summary} · STORED / NOT CURRENT"
        }
        return PersistenceUiState(
            database = "ROOM SQLITE OK",
            schema = "v${DatabaseVersionPolicy.CURRENT_SCHEMA_VERSION}",
            storedSmoke = stored,
            recovery = journal?.state ?: "NOT RUN",
            candleRows = "15m=${store.candleCount("BTCUSDT", Timeframe.M15)} · 1h=${store.candleCount("BTCUSDT", Timeframe.H1)}",
            unresolvedGaps = journal?.unresolvedGaps?.toString() ?: "—",
            lastError = journal?.lastError ?: "—"
        )
    }


    private fun describeFailure(result: BinanceRestResult<*>): String = when (result) {
        is BinanceRestResult.RateLimited -> "RATE LIMITED ${result.responseCode}"
        is BinanceRestResult.HttpFailure -> "HTTP ${result.responseCode}"
        is BinanceRestResult.NetworkFailure -> result.message
        is BinanceRestResult.Success -> "UNEXPECTED"
    }

    override fun close() { executor.shutdownNow() }
}
