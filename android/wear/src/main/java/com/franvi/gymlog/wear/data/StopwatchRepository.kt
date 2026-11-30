package com.franvi.gymlog.wear.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.LiveData
import androidx.room.Room
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.lifecycle.compose.toLiveData

class StopwatchRepository(
    private val database: StopwatchDatabase,
    private val dataStore: androidx.datastore.preferences.DataStore<Preferences>
) {
    private val dao = database.stopwatchDao()

    val latestSession: LiveData<StopwatchEntity?> = dao.getLatestSession()
        .distinctUntilChanged()
        .toLiveData()

    val allSessions: LiveData<List<StopwatchEntity>> = dao.getAllSessions()
        .map { it ?: emptyList() }
        .toLiveData()

    suspend fun startSession() {
        val entity = StopwatchEntity(startTime = System.currentTimeMillis(), isRunning = true)
        dao.insert(entity)
    }

    suspend fun pauseSession(entity: StopwatchEntity) {
        val updated = entity.copy(
            isRunning = false,
            elapsedMillis = entity.elapsedMillis + (System.currentTimeMillis() - entity.startTime)
        )
        dao.update(updated)
    }

    suspend fun resumeSession(entity: StopwatchEntity) {
        val updated = entity.copy(
            isRunning = true,
            startTime = System.currentTimeMillis()
        )
        dao.update(updated)
    }

    suspend fun addLap(entity: StopwatchEntity, lapTime: Long) {
        val laps = entity.laps.trim { it in "[] " }.split(",").filter { it.isNotBlank() }.map { it.toLong() }.toMutableList()
        laps.add(lapTime)
        val updated = entity.copy(laps = laps.joinToString(",", "[", "]"))
        dao.update(updated)
    }

    suspend fun stopSession(entity: StopwatchEntity) {
        val finalElapsed = entity.elapsedMillis + (if (entity.isRunning) System.currentTimeMillis() - entity.startTime else 0L)
        val updated = entity.copy(
            endTime = System.currentTimeMillis(),
            elapsedMillis = finalElapsed,
            isRunning = false
        )
        dao.update(updated)
    }

    suspend fun deleteSession(id: Long) = dao.delete(id)

    suspend fun clearAll() = dao.clearAll()
}

object StopwatchRepository {
    private const val KEY_AUTO_START = "auto_start"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_THEME = "theme_mode"

    val autoStartKey = preferencesKey<Boolean>(KEY_AUTO_START)
    val hapticsKey = preferencesKey<Boolean>(KEY_HAPTICS)
    val themeKey = preferencesKey<Int>(KEY_THEME)

    fun getDataStore(context: Context): androidx.datastore.preferences.DataStore<Preferences> =
        preferencesDataStore(context, "gymlog_wear_prefs")

    fun create(context: Context): StopwatchRepository {
        val dataStore = getDataStore(context)
        val database = StopwatchDatabase.getDatabase(context)
        return StopwatchRepository(database, dataStore)
    }
}