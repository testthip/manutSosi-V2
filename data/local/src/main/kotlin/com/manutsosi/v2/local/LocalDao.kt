package com.manutsosi.v2.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface LocalDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertClosedCandles(rows: List<ClosedCandleEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertCheckpoint(checkpoint: CandleCheckpointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveTransportEvidence(evidence: TransportSmokeEvidenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveRecoveryJournal(journal: RecoveryJournalEntity)

    @Query("SELECT last_closed_open_time_ms FROM candle_checkpoints WHERE symbol = :symbol AND timeframe = :timeframe")
    fun checkpointOpenTimeMs(symbol: String, timeframe: String): Long?

    @Query("SELECT MAX(open_time_ms) FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe")
    fun maxCandleOpenTimeMs(symbol: String, timeframe: String): Long?

    @Query("SELECT open_time_ms FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe AND open_time_ms > :afterOpenMs AND open_time_ms <= :throughOpenMs ORDER BY open_time_ms ASC")
    fun closedOpenTimes(symbol: String, timeframe: String, afterOpenMs: Long, throughOpenMs: Long): List<Long>

    @Query("SELECT COUNT(*) FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe")
    fun candleCount(symbol: String, timeframe: String): Int

    @Query("SELECT * FROM transport_smoke_evidence WHERE id = 1")
    fun latestTransportEvidence(): TransportSmokeEvidenceEntity?

    @Query("SELECT * FROM recovery_journal WHERE id = 1")
    fun latestRecoveryJournal(): RecoveryJournalEntity?

    @Query("DELETE FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe AND open_time_ms > :afterOpenMs")
    fun deleteAfter(symbol: String, timeframe: String, afterOpenMs: Long): Int

    @Query("DELETE FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe")
    fun deleteAllForSeries(symbol: String, timeframe: String): Int

    @Query("DELETE FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe AND open_time_ms NOT IN (SELECT open_time_ms FROM closed_candles WHERE symbol = :symbol AND timeframe = :timeframe ORDER BY open_time_ms DESC LIMIT :keepCount)")
    fun pruneToNewest(symbol: String, timeframe: String, keepCount: Int): Int
}
