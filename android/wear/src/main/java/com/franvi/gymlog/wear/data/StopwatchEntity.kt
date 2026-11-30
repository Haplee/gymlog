package com.franvi.gymlog.wear.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stopwatch_sessions")
data class StopwatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long? = null,
    val elapsedMillis: Long = 0,
    val isRunning: Boolean = false,
    val laps: String = "[]"
)