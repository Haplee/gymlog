package com.franvi.gymlog.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.ScalingLazyColumn
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import com.franvi.gymlog.wear.ui.theme.Theme

@Composable
fun SettingsScreen(onNavigateBack: () -> Unit) {
    var hapticsEnabled by remember { mutableStateOf(true) }
    var autoStart by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(0) } // 0 = dark, 1 = light, 2 = system

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = 0.0f) }
    ) { padding ->
        ScalingLazyColumn(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            autoCentering = ScalingLazyColumn.AutoCenteringParams(itemIndex = 0)
        ) {
            item {
                Text(
                    text = "AJUSTES",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color(0xFFFACC15),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }

            // Haptics toggle
            item {
                Chip(
                    onClick = { hapticsEnabled = !hapticsEnabled },
                    colors = ChipDefaults.secondaryColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Hápticos", fontSize = 16.sp)
                        Switch(
                            checked = hapticsEnabled,
                            onCheckedChange = { hapticsEnabled = it },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                thumbColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                                trackColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E)
                            )
                        )
                    }
                }
            }

            // Auto-start toggle
            item {
                Chip(
                    onClick = { autoStart = !autoStart },
                    colors = ChipDefaults.secondaryColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Auto-iniciar cronómetro", fontSize = 16.sp)
                        Switch(
                            checked = autoStart,
                            onCheckedChange = { autoStart = it },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                thumbColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                                trackColor = androidx.compose.ui.graphics.Color(0xFF1E1E1E)
                            )
                        )
                    }
                }
            }

            // Theme selection
            item {
                Text(
                    text = "TEMA",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color(0xFFFACC15),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            listOf("Oscuro", "Claro", "Sistema").forEachIndexed { index, label ->
                item {
                    Chip(
                        onClick = { themeMode = index },
                        colors = ChipDefaults.secondaryColors(
                            containerColor = if (themeMode == index) 
                                androidx.compose.ui.graphics.Color(0xFFFACC15) 
                                else androidx.compose.ui.graphics.Color(0xFF1E1E1E),
                            contentColor = if (themeMode == index) 
                                androidx.compose.ui.graphics.Color(0xFF0A0A0A) 
                                else androidx.compose.ui.graphics.Color.White
                        ),
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                    ) {
                        Text(label, fontSize = 16.sp, fontWeight = if (themeMode == index) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            // About / version
            item {
                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.padding(16.dp))
            }
            item {
                Chip(
                    onClick = onNavigateBack,
                    colors = ChipDefaults.primaryColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFFFACC15),
                        contentColor = androidx.compose.ui.graphics.Color(0xFF0A0A0A)
                    ),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("VOLVER", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            item {
                Text(
                    text = "GymLog Wear v1.0",
                    fontSize = 12.sp,
                    color = androidx.compose.ui.graphics.Color(0xFF888888),
                    modifier = androidx.compose.ui.Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                )
            }
        }
    }
}