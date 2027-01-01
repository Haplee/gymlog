package com.franvi.gymlog.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.GpsPoint
import com.franvi.gymlog.domain.GpsRouteMath
import com.franvi.gymlog.domain.PlateCalculator
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.domain.RoutineTemplate
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PlateCalculatorSheetContent(
    initialWeightKg: Double,
    unit: WeightUnit,
    language: AppLanguage,
    onClose: () -> Unit
) {
    val es = language == AppLanguage.ES
    val tokens = LocalGymLogColors.current
    var targetInput by remember(initialWeightKg, unit) {
        val disp = UnitConverter.kgToDisplay(initialWeightKg.coerceAtLeast(20.0), unit)
        mutableStateOf(if (disp % 1.0 == 0.0) disp.toInt().toString() else String.format("%.1f", disp))
    }
    var barWeight by remember(unit) {
        mutableDoubleStateOf(if (unit == WeightUnit.KG) 20.0 else 45.0)
    }
    val barPresets = if (unit == WeightUnit.KG) listOf(20.0, 15.0, 10.0) else listOf(45.0, 35.0, 25.0)
    val parsedTarget = UnitConverter.parseDecimalInput(targetInput) ?: barWeight
    val breakdown = remember(parsedTarget, barWeight, unit) {
        PlateCalculator.calculate(parsedTarget, barWeight, unit)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (es) "Calculadora de discos" else "Plate Calculator",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = targetInput,
            onValueChange = { targetInput = it },
            label = { Text(if (es) "Peso total (${unit.symbol})" else "Target weight (${unit.symbol})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("plate_calc_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            barPresets.forEach { bp ->
                AstryxPillChip(
                    label = "${if (es) "Barra" else "Bar"} ${bp.toInt()} ${unit.symbol}",
                    selected = barWeight == bp,
                    onClick = { barWeight = bp }
                )
            }
        }

        // Visual barbell sleeve diagram
        StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (es) "Por cada lado (barra ${barWeight.toInt()} ${unit.symbol}):"
                    else "Per side (${barWeight.toInt()} ${unit.symbol} bar):",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    val midY = size.height / 2f
                    val shaftHeight = 12.dp.toPx()
                    drawRoundRect(
                        color = tokens.borderStrong,
                        topLeft = Offset(0f, midY - shaftHeight / 2f),
                        size = Size(size.width, shaftHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    val platePalette = listOf(
                        Color(0xFFDC2626),
                        Color(0xFF2563EB),
                        Color(0xFFEAB308),
                        Color(0xFF16A34A),
                        Color(0xFFF3F4F6),
                        Color(0xFF9CA3AF),
                        Color(0xFF6B7280)
                    )
                    val plates = breakdown.platesPerSide.flatMapIndexed { idx, pc ->
                        val h = (26.dp.toPx() + (pc.weight.coerceAtMost(25.0) / 25.0 * 38.dp.toPx()).toFloat())
                            .coerceAtMost(size.height - 6.dp.toPx())
                        List(pc.count.coerceAtMost(4)) { platePalette[idx % platePalette.size] to h }
                    }
                    if (plates.isNotEmpty()) {
                        val margin = 10.dp.toPx()
                        val centerGap = 14.dp.toPx()
                        val halfAvailable = (size.width / 2f - margin - centerGap / 2f).coerceAtLeast(0f)
                        val step = minOf(18.dp.toPx(), halfAvailable / plates.size)
                        val plateW = minOf(14.dp.toPx(), (step - 2.dp.toPx()).coerceAtLeast(2f))
                        val midX = size.width / 2f
                        plates.forEachIndexed { i, (color, h) ->
                            val rightX = midX + centerGap / 2f + i * step
                            val leftX = midX - centerGap / 2f - (i + 1) * step + (step - plateW)
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(rightX, midY - h / 2f),
                                size = Size(plateW, h),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(leftX, midY - h / 2f),
                                size = Size(plateW, h),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
                if (breakdown.platesPerSide.isEmpty()) {
                    Text(
                        text = if (es) "Solo la barra." else "Empty bar only.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.mutedText
                    )
                } else {
                    Text(
                        text = breakdown.platesPerSide.joinToString("  ·  ") {
                            "${it.count}× ${if (it.weight % 1.0 == 0.0) it.weight.toInt() else it.weight} ${unit.symbol}"
                        },
                        style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (breakdown.remainder > 0.05) {
                    Text(
                        text = if (es) "Exacto alcanzado: ${String.format("%.1f", breakdown.achievedWeight)} ${unit.symbol} (faltan ${String.format("%.2f", breakdown.remainder)})"
                        else "Achieved: ${String.format("%.1f", breakdown.achievedWeight)} ${unit.symbol} (${String.format("%.2f", breakdown.remainder)} remaining)",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.warning
                    )
                }
            }
        }
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(if (es) "Listo" else "Done")
        }
        Spacer(Modifier.height(10.dp))
    }
}

@SuppressLint("MissingPermission")
@Composable
fun GpsCardioTrackerSheetContent(
    language: AppLanguage,
    onSaveGpsSession: (modality: String, durationMin: Int, distanceKm: Double, calories: Int, gpsJson: String) -> Unit,
    onClose: () -> Unit
) {
    val es = language == AppLanguage.ES
    val context = LocalContext.current
    val tokens = LocalGymLogColors.current

    var modality by remember { mutableStateOf("run") }
    var isTracking by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }
    var statusNote by remember { mutableStateOf("") }
    val points = remember { mutableStateListOf<GpsPoint>() }
    val distanceKm = remember(points.size) { GpsRouteMath.totalDistanceKm(points) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        hasLocationPerm = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocationPerm) {
            isTracking = true
        } else {
            statusNote = if (es) "Permiso de ubicación denegado." else "Location permission denied."
        }
    }

    LaunchedEffect(isTracking) {
        while (isTracking) {
            delay(1000L)
            elapsedSec++
        }
    }

    DisposableEffect(isTracking, hasLocationPerm) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                points.add(GpsPoint(loc.latitude, loc.longitude, System.currentTimeMillis()))
            }
        }
        if (isTracking && hasLocationPerm) {
            runCatching {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 4f, listener)
                } else if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000L, 6f, listener)
                } else {
                    statusNote = if (es) "Activa el GPS del dispositivo." else "Enable device GPS."
                }
            }
        }
        onDispose {
            runCatching { lm.removeUpdates(listener) }
        }
    }

    val mins = elapsedSec / 60
    val secs = elapsedSec % 60
    val pace = GpsRouteMath.formatPace(elapsedSec / 60.0, distanceKm)
    val estCalories = ((elapsedSec / 60.0) * if (modality == "run") 10.0 else if (modality == "bike") 7.5 else 4.5).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = if (es) "Cardio con GPS" else "GPS Cardio",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("run" to if (es) "Correr" else "Run", "bike" to if (es) "Bici" else "Bike", "walk" to if (es) "Caminar" else "Walk").forEach { (key, label) ->
                AstryxPillChip(label = label, selected = modality == key, onClick = { if (!isTracking) modality = key })
            }
        }
        StudioCard(tier = GlassTier.T2, borderColor = if (isTracking) tokens.accentBorder else tokens.border, contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MonoNumericStyle.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format("%.2f km", distanceKm), style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                        Text(if (es) "Distancia" else "Distance", style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(pace, style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold))
                        Text(if (es) "Ritmo" else "Pace", style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${points.size}", style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold))
                        Text(LocalAppStrings.current.gpsPointsShort, style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
                    }
                }
            }
        }
        if (statusNote.isNotBlank()) {
            Text(statusNote, style = MaterialTheme.typography.bodySmall, color = tokens.warning)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (isTracking) {
                        isTracking = false
                    } else if (hasLocationPerm) {
                        isTracking = true
                        statusNote = ""
                    } else {
                        permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                },
                modifier = Modifier.weight(1f).height(48.dp).testTag("gps_toggle_button")
            ) {
                Icon(if (isTracking) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isTracking) (if (es) "Pausar" else "Pause") else (if (es) "Iniciar GPS" else "Start GPS"))
            }
            OutlinedButton(
                onClick = {
                    isTracking = false
                    onSaveGpsSession(
                        modality,
                        (elapsedSec / 60).coerceAtLeast(1),
                        distanceKm,
                        estCalories,
                        GpsRouteMath.encodePoints(points)
                    )
                    onClose()
                },
                enabled = elapsedSec >= 10 || points.isNotEmpty(),
                modifier = Modifier.weight(1f).height(48.dp).testTag("gps_save_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (es) "Guardar" else "Save")
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun RoutineTemplatesSheetContent(
    language: AppLanguage,
    onInstall: (RoutineTemplate) -> Unit,
    onClose: () -> Unit
) {
    val es = language == AppLanguage.ES
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (es) "Rutinas predefinidas" else "Starter Templates",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        PrepopulateRoutines.templates.forEach { tpl ->
            StudioCard(tier = GlassTier.T2, contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (es) tpl.nameEs else tpl.nameEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (es) tpl.descEs else tpl.descEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val totalExercises = tpl.resolvedDays().values.sumOf { it.size }
                        val metaLabel = if (tpl.isMultiDay) {
                            "${tpl.resolvedDays().size} ${if (es) "días" else "days"} · $totalExercises ${if (es) "ejercicios" else "exercises"}"
                        } else {
                            "$totalExercises ${if (es) "ejercicios" else "exercises"}"
                        }
                        Text(
                            metaLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = { onInstall(tpl) },
                        modifier = Modifier.height(48.dp).testTag("install_tpl_${tpl.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (es) "Añadir" else "Add")
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(if (es) "Cerrar" else "Close")
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
fun AccentPaletteSelectorRow(
    selected: AccentPalette,
    onSelect: (AccentPalette) -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.lazy.LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(AccentPalette.entries.size) { idx ->
            val palette = AccentPalette.entries[idx]
            val color = Color(palette.darkHex)
            val isSelected = palette == selected
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(palette) }
                    .testTag("accent_${palette.key}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = palette.key,
                            tint = if (palette.darkInkLight) Color.White else Color(0xFF041410),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

