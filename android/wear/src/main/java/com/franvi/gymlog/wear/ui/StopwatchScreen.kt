package com.franvi.gymlog.wear.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import kotlinx.coroutines.delay
import java.util.Locale

private val WearAccent = Color(0xFFFACC15)
private val WearSurface = Color(0xFF1E1E1E)
private val WearDarkInk = Color(0xFF0A0A0A)

internal fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = ((millis % 1000L) / 100L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
}

@Composable
fun StopwatchScreen(
    onNavigateToRestTimer: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    var elapsedMillis by remember { mutableLongStateOf(0L) }
    var isRunning by remember { mutableStateOf(false) }
    val laps = remember { mutableStateListOf<Long>() }
    var lastLapTime by remember { mutableLongStateOf(0L) }
    val listState = rememberScalingLazyListState()

    LaunchedEffect(isRunning) {
        while (isRunning) {
            delay(50L)
            elapsedMillis = (SystemClock.uptimeMillis() - lastLapTime) + laps.sum()
        }
    }

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            autoCentering = AutoCenteringParams(itemIndex = 0),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Text(
                    text = formatTime(elapsedMillis),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = WearAccent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                ) {
                    if (!isRunning) {
                        Chip(
                            onClick = {
                                lastLapTime = SystemClock.uptimeMillis() - (elapsedMillis - laps.sum())
                                isRunning = true
                            },
                            label = { Text(if (elapsedMillis == 0L) "Iniciar" else "Seguir", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = WearAccent,
                                contentColor = WearDarkInk
                            )
                        )
                    } else {
                        Chip(
                            onClick = {
                                val now = SystemClock.uptimeMillis()
                                laps.add(now - lastLapTime)
                                lastLapTime = now
                            },
                            label = { Text("Vuelta", fontSize = 12.sp) },
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = WearSurface,
                                contentColor = Color.White
                            )
                        )
                        Chip(
                            onClick = { isRunning = false },
                            label = { Text("Pausa", fontSize = 12.sp) },
                            colors = ChipDefaults.primaryChipColors(
                                backgroundColor = WearAccent,
                                contentColor = WearDarkInk
                            )
                        )
                    }
                }
            }

            if (!isRunning && elapsedMillis > 0L) {
                item {
                    Chip(
                        onClick = {
                            elapsedMillis = 0L
                            lastLapTime = 0L
                            laps.clear()
                        },
                        label = { Text("Reiniciar", fontSize = 12.sp) },
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = WearSurface,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
            }

            item { Spacer(Modifier.height(4.dp)) }

            item {
                Chip(
                    onClick = onNavigateToRestTimer,
                    label = { Text("Temporizador", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(
                        backgroundColor = WearSurface,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
            }

            item {
                Chip(
                    onClick = onNavigateToSettings,
                    label = { Text("Ajustes", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(
                        backgroundColor = WearSurface,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                )
            }
        }
    }
}
