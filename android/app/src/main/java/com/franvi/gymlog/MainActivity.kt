package com.franvi.gymlog

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.franvi.gymlog.data.health.HealthConnectManager
import com.franvi.gymlog.data.local.GymLogDatabase
import com.franvi.gymlog.data.local.PreferencesStore
import com.franvi.gymlog.data.repository.GymLogRepository
import com.franvi.gymlog.ui.GymLogApp
import com.franvi.gymlog.ui.viewmodel.GymLogViewModel

class MainActivity : ComponentActivity() {
    private var viewModelRef: GymLogViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val db = GymLogDatabase.getInstance(applicationContext)
        val prefs = PreferencesStore(applicationContext)
        val healthConnect = HealthConnectManager(applicationContext)
        val repository = GymLogRepository(db, prefs, healthConnect, applicationContext)
        val viewModel = ViewModelProvider(this, GymLogViewModel.Factory(repository))[GymLogViewModel::class.java]
        viewModelRef = viewModel

        handleAuthIntent(intent)

        val action = intent?.action
        val isHealthRationale = action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            action == "android.intent.action.VIEW_PERMISSION_USAGE"

        setContent {
            GymLogApp(
                viewModel = viewModel,
                showHealthRationaleInitially = isHealthRationale
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "gymlog" || data.host != "auth" || data.path != "/callback") return
        val vm = viewModelRef ?: return
        val error = data.getQueryParameter("error") ?: data.getQueryParameter("error_description")
        if (!error.isNullOrBlank()) {
            vm.onGoogleAuthError(error)
            return
        }
        val code = data.getQueryParameter("code")
        if (!code.isNullOrBlank()) {
            vm.onGoogleAuthCodeReceived(code)
        } else {
            vm.onGoogleAuthError("cancelled")
        }
    }
}

