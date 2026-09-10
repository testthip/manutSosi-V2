package com.manutsosi.v2.local

import android.content.Context
import com.manutsosi.v2.model.Timeframe

data class PersistedClosedCandle(
    val symbol: String,
    val timeframe: Timeframe,
    val openTimeMs: Long,
    val closeTimeMs: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    val quoteVolume: String,
    val tradeCount: Long,
    val takerBuyBaseVolume: String,
    val takerBuyQuoteVolume: String
)

data class StoredTransportEvidence(
    val capturedAtMs: Long,
    val summary: String,
    val restOk: Boolean,
    val webSocketOk: Boolean,
    val tradingSpotUsdtCount: Int?,
    val m15ClosedBars: Int,
    val h1ClosedBars: Int,
    val usedWeight1m: Int?,
    val lastError: String?
)

data class StoredRecoveryJournal(
    val ranAtMs: Long,
    val symbol: String,
    val state: String,
    val unresolvedGaps: Int,
    val m15Rows: Int,
    val h1Rows: Int,
    val lastError: String?
)

class LocalMarketStore(context: Context) {
    private val db = ManutSosiDatabase.get(context)
    private val dao = db.localDao()

    fun saveClosedCandles(rows: List<PersistedClosedCandle>, nowMs: Long): Int {
        if (rows.isEmpty()) return 0
        val symbol = rows.first().symbol
        val timeframe = rows.first().timeframe
        require(rows.all { it.symbol == symbol && it.timeframe == timeframe })
        val entities = rows.map {
            ClosedCandleEntity(
                symbol = it.symbol,
                timeframe = it.timeframe.name,
                openTimeMs = it.openTimeMs,
                closeTimeMs = it.closeTimeMs,
                open = it.open,
                high = it.high,
                low = it.low,
                close = it.close,
                volume = it.volume,
                quoteVolume = it.quoteVolume,
                tradeCount = it.tradeCount,
                takerBuyBaseVolume = it.takerBuyBaseVolume,
                takerBuyQuoteVolume = it.takerBuyQuoteVolume,
                ingestedAtMs = nowMs
            )
        }
        return dao.insertClosedCandles(entities).count { it != -1L }
    }

    fun checkpointOpenTimeMs(symbol: String, timeframe: Timeframe): Long? =
        dao.checkpointOpenTimeMs(symbol, timeframe.name)

    fun maxCandleOpenTimeMs(symbol: String, timeframe: Timeframe): Long? =
        dao.maxCandleOpenTimeMs(symbol, timeframe.name)

    fun commitRecoveryCheckpoint(symbol: String, timeframe: Timeframe, throughOpenTimeMs: Long, nowMs: Long) {
        db.runInTransaction {
            dao.upsertCheckpoint(CandleCheckpointEntity(symbol, timeframe.name, throughOpenTimeMs, nowMs))
            dao.pruneToNewest(symbol, timeframe.name, PersistenceRetentionPolicy.keepCount())
        }
    }

    fun rollbackRecovery(symbol: String, timeframe: Timeframe, originalCheckpointOpenTimeMs: Long?) {
        db.runInTransaction {
            if (originalCheckpointOpenTimeMs == null) dao.deleteAllForSeries(symbol, timeframe.name)
            else dao.deleteAfter(symbol, timeframe.name, originalCheckpointOpenTimeMs)
        }
    }

    fun closedOpenTimes(symbol: String, timeframe: Timeframe, afterOpenMs: Long, throughOpenMs: Long): List<Long> =
        dao.closedOpenTimes(symbol, timeframe.name, afterOpenMs, throughOpenMs)

    fun candleCount(symbol: String, timeframe: Timeframe): Int = dao.candleCount(symbol, timeframe.name)

    fun saveTransportEvidence(value: StoredTransportEvidence) = dao.saveTransportEvidence(
        TransportSmokeEvidenceEntity(
            capturedAtMs = value.capturedAtMs,
            summary = value.summary,
            restOk = value.restOk,
            webSocketOk = value.webSocketOk,
            tradingSpotUsdtCount = value.tradingSpotUsdtCount,
            m15ClosedBars = value.m15ClosedBars,
            h1ClosedBars = value.h1ClosedBars,
            usedWeight1m = value.usedWeight1m,
            lastError = value.lastError
        )
    )

    fun latestTransportEvidence(): StoredTransportEvidence? = dao.latestTransportEvidence()?.let {
        StoredTransportEvidence(it.capturedAtMs, it.summary, it.restOk, it.webSocketOk, it.tradingSpotUsdtCount, it.m15ClosedBars, it.h1ClosedBars, it.usedWeight1m, it.lastError)
    }

    fun saveRecoveryJournal(value: StoredRecoveryJournal) = dao.saveRecoveryJournal(
        RecoveryJournalEntity(1, value.ranAtMs, value.symbol, value.state, value.unresolvedGaps, value.m15Rows, value.h1Rows, value.lastError)
    )

    fun latestRecoveryJournal(): StoredRecoveryJournal? = dao.latestRecoveryJournal()?.let {
        StoredRecoveryJournal(it.ranAtMs, it.symbol, it.state, it.unresolvedGaps, it.m15Rows, it.h1Rows, it.lastError)
    }
}
