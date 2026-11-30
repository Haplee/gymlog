package com.franvi.gymlog.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.ScalingLazyListState
import androidx.wear.compose.material.ScalingLazyListScope
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.franvi.gymlog.wear.ui.StopwatchScreen
import com.franvi.gymlog.wear.ui.RestTimerScreen
import com.franvi.gymlog.wear.ui.SettingsScreen
import com.franvi.gymlog.wear.ui.theme.Theme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Theme { GymLogWearApp(viewModel) } }
    }
}

@Composable
fun GymLogWearApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val currentDestination by viewModel.currentDestination.collectAsStateWithLifecycle("")

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.Top) }
    ) { padding ->
        NavHost(navController, "stopwatch") {
            composable("stopwatch") {
                StopwatchScreen(onNavigateToRestTimer = { navController.navigate("rest_timer") },
                    onNavigateToSettings = { navController.navigate("settings") })
            }
            composable("rest_timer") {
                RestTimerScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(onNavigateBack = { navController.popBackStack() })
            }
        }
    }
}