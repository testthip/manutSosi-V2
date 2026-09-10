package com.manutsosi.v2.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "closed_candles",
    primaryKeys = ["symbol", "timeframe", "open_time_ms"],
    indices = [Index(value = ["symbol", "timeframe", "open_time_ms"])]
)
data class ClosedCandleEntity(
    val symbol: String,
    val timeframe: String,
    @ColumnInfo(name = "open_time_ms") val openTimeMs: Long,
    @ColumnInfo(name = "close_time_ms") val closeTimeMs: Long,
    val open: String,
    val high: String,
    val low: String,
    val close: String,
    val volume: String,
    @ColumnInfo(name = "quote_volume") val quoteVolume: String,
    @ColumnInfo(name = "trade_count") val tradeCount: Long,
    @ColumnInfo(name = "taker_buy_base_volume") val takerBuyBaseVolume: String,
    @ColumnInfo(name = "taker_buy_quote_volume") val takerBuyQuoteVolume: String,
    @ColumnInfo(name = "ingested_at_ms") val ingestedAtMs: Long
)

@Entity(tableName = "candle_checkpoints", primaryKeys = ["symbol", "timeframe"])
data class CandleCheckpointEntity(
    val symbol: String,
    val timeframe: String,
    @ColumnInfo(name = "last_closed_open_time_ms") val lastClosedOpenTimeMs: Long,
    @ColumnInfo(name = "updated_at_ms") val updatedAtMs: Long
)

@Entity(tableName = "transport_smoke_evidence")
data class TransportSmokeEvidenceEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "captured_at_ms") val capturedAtMs: Long,
    val summary: String,
    @ColumnInfo(name = "rest_ok") val restOk: Boolean,
    @ColumnInfo(name = "websocket_ok") val webSocketOk: Boolean,
    @ColumnInfo(name = "trading_spot_usdt_count") val tradingSpotUsdtCount: Int?,
    @ColumnInfo(name = "m15_closed_bars") val m15ClosedBars: Int,
    @ColumnInfo(name = "h1_closed_bars") val h1ClosedBars: Int,
    @ColumnInfo(name = "used_weight_1m") val usedWeight1m: Int?,
    @ColumnInfo(name = "last_error") val lastError: String?
)

@Entity(tableName = "recovery_journal")
data class RecoveryJournalEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "ran_at_ms") val ranAtMs: Long,
    val symbol: String,
    val state: String,
    @ColumnInfo(name = "unresolved_gaps") val unresolvedGaps: Int,
    @ColumnInfo(name = "m15_rows") val m15Rows: Int,
    @ColumnInfo(name = "h1_rows") val h1Rows: Int,
    @ColumnInfo(name = "last_error") val lastError: String?
)
