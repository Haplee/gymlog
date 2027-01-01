package com.franvi.gymlog.wear.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import kotlinx.coroutines.flow.distinctUntilChanged

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(name = "gymlog_wear_prefs")

class StopwatchRepository(
    private val database: StopwatchDatabase,
    private val dataStore: DataStore<Preferences>
) {
    private val dao = database.stopwatchDao()

    val latestSession: LiveData<StopwatchEntity?> = dao.getLatestSession()
        .distinctUntilChanged()
        .asLiveData()

    val allSessions: LiveData<List<StopwatchEntity>> = dao.getAllSessions()
        .asLiveData()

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
        val laps = entity.laps.trim { it in "[] " }
            .split(",")
            .filter { it.isNotBlank() }
            .mapNotNull { it.trim().toLongOrNull() }
            .toMutableList()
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

    companion object {
        private const val KEY_AUTO_START = "auto_start"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_THEME = "theme_mode"

        val autoStartKey = booleanPreferencesKey(KEY_AUTO_START)
        val hapticsKey = booleanPreferencesKey(KEY_HAPTICS)
        val themeKey = intPreferencesKey(KEY_THEME)

        fun getDataStore(context: Context): DataStore<Preferences> = context.wearDataStore

        fun create(context: Context): StopwatchRepository {
            val database = StopwatchDatabase.getDatabase(context)
            return StopwatchRepository(database, getDataStore(context))
        }
    }
}
