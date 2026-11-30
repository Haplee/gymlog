package com.franvi.gymlog.wear.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StopwatchDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: StopwatchEntity): Long

    @Update
    suspend fun update(session: StopwatchEntity): Int

    @Query("SELECT * FROM stopwatch_sessions ORDER BY startTime DESC LIMIT 1")
    fun getLatestSession(): Flow<StopwatchEntity?>

    @Query("SELECT * FROM stopwatch_sessions ORDER BY startTime DESC")
    fun getAllSessions(): Flow<List<StopwatchEntity>>

    @Query("DELETE FROM stopwatch_sessions WHERE id = :id")
    suspend fun delete(id: Long): Int

    @Query("DELETE FROM stopwatch_sessions")
    suspend fun clearAll(): Int
}