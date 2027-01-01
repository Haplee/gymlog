package com.franvi.gymlog.wear.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import kotlinx.coroutines.delay

@Composable
fun RestTimerScreen(onNavigateBack: () -> Unit) {
    var selectedSeconds by remember { mutableIntStateOf(90) }
    var remainingSeconds by remember { mutableLongStateOf(90L) }
    var isRunning by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }
    val presetTimes = listOf(30, 60, 90, 120, 180)

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        var lastTick = SystemClock.uptimeMillis()
        while (isRunning && remainingSeconds > 0L) {
            delay(100L)
            val now = SystemClock.uptimeMillis()
            val elapsed = (now - lastTick) / 1000L
            if (elapsed > 0L) {
                remainingSeconds = (remainingSeconds - elapsed).coerceAtLeast(0L)
                lastTick = now
                if (remainingSeconds == 0L) {
                    isRunning = false
                    isFinished = true
                }
            }
        }
    }

    val progress = if (selectedSeconds > 0) 1f - (remainingSeconds.toFloat() / selectedSeconds) else 0f

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            autoCentering = AutoCenteringParams(itemIndex = 0),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(
                    modifier = Modifier.size(120.dp).padding(top = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { progress },
                        strokeWidth = 8.dp,
                        color = Color(0xFFFACC15),
                        trackColor = Color(0xFF1E1E1E),
                        modifier = Modifier.size(110.dp)
                    )
                    Text(
                        text = "${remainingSeconds}s",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    Chip(
                        onClick = {
                            if (isFinished) {
                                remainingSeconds = selectedSeconds.toLong()
                                isFinished = false
                            }
                            isRunning = !isRunning
                        },
                        label = { Text(if (isRunning) "Pausa" else "Iniciar", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = Color(0xFFFACC15),
                            contentColor = Color(0xFF0A0A0A)
                        )
                    )
                    Chip(
                        onClick = onNavigateBack,
                        label = { Text("Volver", fontSize = 12.sp) },
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = Color(0xFF1E1E1E),
                            contentColor = Color.White
                        )
                    )
                }
            }

            items(presetTimes) { seconds ->
                val selected = seconds == selectedSeconds
                Chip(
                    onClick = {
                        selectedSeconds = seconds
                        remainingSeconds = seconds.toLong()
                        isRunning = false
                        isFinished = false
                    },
                    label = { Text("${seconds}s", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(
                        backgroundColor = if (selected) Color(0xFFFACC15) else Color(0xFF1E1E1E),
                        contentColor = if (selected) Color(0xFF0A0A0A) else Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 2.dp)
                )
            }
        }
    }
}
