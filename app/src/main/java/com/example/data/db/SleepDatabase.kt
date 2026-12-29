package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SleepSessionEntity::class,
        SleepStageEntity::class,
        AudioEventEntity::class,
        WhitelistedContactEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SleepDatabase : RoomDatabase() {
    abstract fun sleepDao(): SleepDao

    companion object {
        @Volatile
        private var INSTANCE: SleepDatabase? = null

        fun getInstance(context: Context): SleepDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SleepDatabase::class.java,
                    "sleep_monitor.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}
