package com.franvi.gymlog.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import com.franvi.gymlog.wear.ui.RestTimerScreen
import com.franvi.gymlog.wear.ui.SettingsScreen
import com.franvi.gymlog.wear.ui.StopwatchScreen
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

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
    ) {
        NavHost(navController = navController, startDestination = "stopwatch") {
            composable("stopwatch") {
                StopwatchScreen(
                    onNavigateToRestTimer = {
                        viewModel.navigateTo("rest_timer")
                        navController.navigate("rest_timer")
                    },
                    onNavigateToSettings = {
                        viewModel.navigateTo("settings")
                        navController.navigate("settings")
                    }
                )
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
