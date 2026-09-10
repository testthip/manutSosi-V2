package com.manutsosi.v2.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClosedCandleEntity::class,
        CandleCheckpointEntity::class,
        TransportSmokeEvidenceEntity::class,
        RecoveryJournalEntity::class
    ],
    version = DatabaseVersionPolicy.CURRENT_SCHEMA_VERSION,
    exportSchema = true
)
abstract class ManutSosiDatabase : RoomDatabase() {
    abstract fun localDao(): LocalDao

    companion object {
        @Volatile private var INSTANCE: ManutSosiDatabase? = null

        fun get(context: Context): ManutSosiDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                ManutSosiDatabase::class.java,
                "manutsosi-v2.db"
            ).build().also { INSTANCE = it }
        }
    }
}
