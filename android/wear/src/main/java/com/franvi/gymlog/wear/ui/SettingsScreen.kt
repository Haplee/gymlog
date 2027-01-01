package com.franvi.gymlog.wear.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import androidx.wear.compose.material.ToggleChipDefaults
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition

@Composable
fun SettingsScreen(onNavigateBack: () -> Unit) {
    var hapticsEnabled by remember { mutableStateOf(true) }
    var autoStart by remember { mutableStateOf(false) }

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
                Text(
                    text = "AJUSTES",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFACC15),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            item {
                ToggleChip(
                    checked = hapticsEnabled,
                    onCheckedChange = { hapticsEnabled = it },
                    label = { Text("Vibración", fontSize = 13.sp, color = Color.White) },
                    toggleControl = { },
                    colors = ToggleChipDefaults.toggleChipColors(
                        checkedEndBackgroundColor = Color(0xFFFACC15),
                        uncheckedEndBackgroundColor = Color(0xFF1E1E1E)
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            item {
                ToggleChip(
                    checked = autoStart,
                    onCheckedChange = { autoStart = it },
                    label = { Text("Auto-iniciar", fontSize = 13.sp, color = Color.White) },
                    toggleControl = { },
                    colors = ToggleChipDefaults.toggleChipColors(
                        checkedEndBackgroundColor = Color(0xFFFACC15),
                        uncheckedEndBackgroundColor = Color(0xFF1E1E1E)
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                )
            }

            item {
                Chip(
                    onClick = onNavigateBack,
                    label = { Text("Volver", fontSize = 13.sp) },
                    colors = ChipDefaults.secondaryChipColors(
                        backgroundColor = Color(0xFF1E1E1E),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}
