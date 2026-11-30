package com.franvi.gymlog.wear

import android.app.Application
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.datastore.preferences.preferencesDataStore
import com.franvi.gymlog.wear.data.StopwatchRepository

class WearApplication : Application() {
    val dataStore = preferencesDataStore(name = "gymlog_wear_prefs")
    lateinit var stopwatchRepository: StopwatchRepository

    override fun onCreate() {
        super.onCreate()
        stopwatchRepository = StopwatchRepository.create(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppLifecycleObserver())
    }
}

class AppLifecycleObserver : androidx.lifecycle.DefaultLifecycleObserver {
    override fun onStart(owner: androidx.lifecycle.LifecycleOwner) { }
    override fun onStop(owner: androidx.lifecycle.LifecycleOwner) { }
}