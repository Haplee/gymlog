package com.franvi.gymlog.wear.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconDefaults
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
import androidx.wear.compose.material.CurvedText
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.ScalingLazyListScope
import androidx.wear.compose.material.ScalingLazyListState
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import com.franvi.gymlog.wear.ui.theme.Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun StopwatchScreen(
    onNavigateToRestTimer: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var elapsedMillis by remember { mutableStateOf(0L) }
    var isRunning by remember { mutableStateOf(false) }
    var laps by remember { mutableStateOf<MutableList<Long>>(mutableListOf()) }
    var lastLapTime by remember { mutableStateOf(0L) }
    val scalingLazyListState = rememberScalingLazyListState()

    // Timer logic
    androidx.compose.runtime.LaunchedEffect(isRunning) {
        if (isRunning) {
            while (isRunning) {
                delay(50)
                elapsedMillis = SystemClock.uptimeMillis() - lastLapTime + laps.sum()
            }
        }
    }

    val formattedTime = formatTime(elapsedMillis)

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = 0.0f) },
        positionIndicator = { }
    ) { padding ->
        ScalingLazyColumn(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            autoCentering = ScalingLazyColumn.AutoCenteringParams(itemIndex = 1),
            state = scalingLazyListState
        ) {
            item {
                Column(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = formattedTime,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color(0xFFFACC15),
                        textAlign = TextAlign.Center
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.padding(16.dp))
                    
                    // Action buttons row
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly
                    ) {
                        if (!isRunning && laps.isEmpty()) {
                            // Start button
                            Chip(
                                onClick = { 
                                    lastLapTime = SystemClock.uptimeMillis()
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
                            // Lap button
                            Chip(
                                onClick = { 
                                    val now = SystemClock.uptimeMillis()
                                    val lapTime = now - lastLapTime
                                    laps.add(lapTime)
                                    lastLapTime = now
                                },
                                colors = ChipDefaults.secondaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                    contentColor = androidx.compose.ui.graphics.Color(0xFFFACC15)
                                )
                            ) {
                                Text("VUELTA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            
                            // Pause button
                            Chip(
                                onClick = { isRunning = false },
                                colors = ChipDefaults.primaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFFEF4444),
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                )
                            ) {
                                Text("PAUSAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        } else {
                            // Resume button
                            Chip(
                                onClick = { 
                                    lastLapTime = SystemClock.uptimeMillis()
                                    isRunning = true 
                                },
                                colors = ChipDefaults.primaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                                    contentColor = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
                                )
                            ) {
                                Text("REANUDAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            
                            // Reset button
                            Chip(
                                onClick = { 
                                    isRunning = false
                                    elapsedMillis = 0
                                    laps.clear()
                                    lastLapTime = 0
                                },
                                colors = ChipDefaults.secondaryColors(
                                    containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                )
                            ) {
                                Text("REINICIAR", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            
            // Laps list
            if (laps.isNotEmpty()) {
                item {
                    Text(
                        text = "VUELTAS",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color(0xFFFACC15),
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }
                laps.forEachIndexed { index, lapTime ->
                    item {
                        androidx.compose.foundation.layout.Row(
                            modifier = androidx.compose.ui.Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Vuelta ${index + 1}",
                                fontSize = 14.sp,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                            Text(
                                text = formatTime(lapTime),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = androidx.compose.ui.graphics.Color(0xFFFACC15)
                            )
                        }
                    }
                }
            }
            
            // Navigation chips at bottom
            item {
                androidx.compose.foundation.layout.Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly
                ) {
                    Chip(
                        onClick = onNavigateToRestTimer,
                        colors = ChipDefaults.secondaryColors(
                            containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    ) {
                        Text("DESCANSO", fontSize = 12.sp)
                    }
                    Chip(
                        onClick = onNavigateToSettings,
                        colors = ChipDefaults.secondaryColors(
                            containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    ) {
                        Text("AJUSTES", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

fun formatTime(millis: Long): String {
    val hours = java.util.concurrent.TimeUnit.MILLISECONDS.toHours(millis)
    val minutes = java.util.concurrent.TimeUnit.MILLISECONDS.toMinutes(millis) % 60
    val seconds = java.util.concurrent.TimeUnit.MILLISECONDS.toSeconds(millis) % 60
    val centis = (millis % 1000) / 10
    return if (hours > 0) {
        "%02d:%02d:%02d.%02d".format(hours, minutes, seconds, centis)
    } else {
        "%02d:%02d.%02d".format(minutes, seconds, centis)
    }
}