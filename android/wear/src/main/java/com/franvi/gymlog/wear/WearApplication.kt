package com.franvi.gymlog.wear

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.franvi.gymlog.wear.data.StopwatchRepository

class WearApplication : Application() {
    lateinit var stopwatchRepository: StopwatchRepository

    override fun onCreate() {
        super.onCreate()
        stopwatchRepository = StopwatchRepository.create(this)
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppLifecycleObserver())
    }
}

class AppLifecycleObserver : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) = Unit
    override fun onStop(owner: LifecycleOwner) = Unit
}
