package com.franvi.gymlog.wear.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import com.franvi.gymlog.wear.ui.theme.Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun RestTimerScreen(onNavigateBack: () -> Unit) {
    var selectedSeconds by remember { mutableStateOf(90) }
    var remainingSeconds by remember { mutableStateOf(90L) }
    var isRunning by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }
    var lastTick by remember { mutableStateOf(0L) }

    val presetTimes = listOf(30, 60, 90, 120, 180, 240, 300)

    // Timer logic
    androidx.compose.runtime.LaunchedEffect(isRunning) {
        if (isRunning) {
            lastTick = SystemClock.uptimeMillis()
            while (isRunning && remainingSeconds > 0) {
                delay(100)
                val now = SystemClock.uptimeMillis()
                val elapsed = (now - lastTick) / 1000
                if (elapsed > 0) {
                    remainingSeconds = (remainingSeconds - elapsed).coerceAtLeast(0)
                    lastTick = now
                    if (remainingSeconds == 0) {
                        isRunning = false
                        isFinished = true
                        // Haptic feedback would go here
                    }
                }
            }
        }
    }

    val progress = if (selectedSeconds > 0) 1f - (remainingSeconds.toFloat() / selectedSeconds) else 0f
    val formattedTime = formatTime(remainingSeconds * 1000)

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = 0.0f) }
    ) { padding ->
        ScalingLazyColumn(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            autoCentering = ScalingLazyColumn.AutoCenteringParams(itemIndex = 1)
        ) {
            item {
                Column(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Circular progress
                    Box(
                        modifier = androidx.compose.ui.Modifier.size(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = progress,
                            strokeWidth = 12.dp,
                            color = androidx.compose.ui.graphics.Color(0xFFFACC15),
                            trackColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                            modifier = androidx.compose.ui.Modifier.size(180.dp)
                        )
                        Text(
                            text = formattedTime,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.padding(16.dp))

                    // Preset chips
                    if (!isRunning && !isFinished) {
                        ScalingLazyColumn(
                            modifier = androidx.compose.ui.Modifier.fillMaxWidth().height(80.dp),
                            autoCentering = ScalingLazyColumn.AutoCenteringParams(itemIndex = 2)
                        ) {
                            items(presetTimes) { seconds ->
                                Chip(
                                    onClick = { 
                                        selectedSeconds = seconds
                                        remainingSeconds = seconds.toLong()
                                    },
                                    colors = ChipDefaults.secondaryColors(
                                        containerColor = if (selectedSeconds == seconds) 
                                            androidx.compose.ui.graphics.Color(0xFFFACC15) 
                                            else androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                        contentColor = if (selectedSeconds == seconds) 
                                            androidx.compose.ui.graphics.Color(0xFF0A0A0A) 
                                            else androidx.compose.ui.graphics.Color.White
                                    ),
                                    modifier = androidx.compose.ui.Modifier.padding(4.dp)
                                ) {
                                    Text("${seconds}s", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Action buttons
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (!isRunning && !isFinished) {
                            Chip(
                                onClick = { 
                                    remainingSeconds = selectedSeconds.toLong()
                                    isRunning = true 
                                },
                                colors = ChipDefaults.primaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                                    contentColor = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
                                )
                            ) {
                                Text("INICIAR", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        } else if (isRunning) {
                            Chip(
                                onClick = { isRunning = false },
                                colors = ChipDefaults.primaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFFEF4444),
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                )
                            ) {
                                Text("PAUSAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            Chip(
                                onClick = { 
                                    isRunning = false
                                    remainingSeconds = selectedSeconds.toLong()
                                    isFinished = false
                                },
                                colors = ChipDefaults.secondaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                )
                            ) {
                                Text("REINICIAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        } else {
                            // Finished state
                            Chip(
                                onClick = { 
                                    remainingSeconds = selectedSeconds.toLong()
                                    isFinished = false
                                },
                                colors = ChipDefaults.primaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                                    contentColor = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
                                )
                            ) {
                                Text("REPETIR", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                            Chip(
                                onClick = onNavigateBack,
                                colors = ChipDefaults.secondaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                )
                            ) {
                                Text("VOLVER", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatTime(millis: Long): String {
    val minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(millis)
    val seconds = java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(millis) % 60
    return "%02d:%02d".format(minutes, seconds)
}