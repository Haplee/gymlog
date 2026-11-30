package com.franvi.gymlog.wear.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(entities = [StopwatchEntity::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class StopwatchDatabase : RoomDatabase() {
    abstract fun stopwatchDao(): StopwatchDao

    companion object {
        @Volatile private var INSTANCE: StopwatchDatabase? = null

        fun getDatabase(context: Context): StopwatchDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StopwatchDatabase::class.java,
                    "gymlog_wear.db"
                ).setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

class Converters {
    @androidx.room.TypeConverter
    fun fromLapsString(value: String): List<Long> =
        if (value.isBlank()) emptyList()
        else value.trim { it in "[] " }.split(",").map { it.trim().toLong() }

    @androidx.room.TypeConverter
    fun fromLapsList(value: List<Long>): String = value.joinToString(",", "[", "]")
}