package com.franvi.gymlog.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.domain.RoutineTemplate
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxSegmentedControl
import com.franvi.gymlog.ui.components.GymLogLogo
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.theme.motionTween

/**
 * Mandatory 3-step guided onboarding flow (relaunchable from Workout & Settings):
 * Step 1: Weekly training frequency (1..7 days)
 * Step 2: Routine mode (starter split adapted to 1..7 days with preview, custom, or skip to free)
 * Step 3: Quick calibration of units (kg/lb) and real gym equipment inventory
 */
@Composable
fun GuidedOnboardingFlow(
    language: AppLanguage,
    initialFrequency: Int,
    initialUnit: WeightUnit,
    initialPlatesCsv: String,
    initialDumbbellStep: Double,
    initialMachineStep: Double,
    onComplete: (
        weeklyFrequency: Int,
        unit: WeightUnit,
        platesCsv: String,
        dumbbellStep: Double,
        machineStep: Double,
        installTemplates: List<RoutineTemplate>,
        skipToFree: Boolean
    ) -> Unit
) {
    val isEs = language == AppLanguage.ES
    val strings = stringsFor(language)
    val tokens = LocalGymLogColors.current
    val reducedMotion = LocalReducedMotion.current

    var step by remember { mutableIntStateOf(0) }
    var frequency by remember { mutableIntStateOf(initialFrequency.coerceIn(1, 7)) }
    // 0 = starter plan, 1 = create custom later, 2 = skip to free workout
    var routineMode by remember { mutableIntStateOf(0) }
    var unit by remember { mutableStateOf(initialUnit) }
    var platesCsv by remember { mutableStateOf(initialPlatesCsv.ifBlank { "25,20,15,10,5,2.5,1.25" }) }
    var dbStepText by remember { mutableStateOf(UnitConverter.formatDecimalInput(initialDumbbellStep)) }
    var machineStepText by remember { mutableStateOf(UnitConverter.formatDecimalInput(initialMachineStep)) }
    // 0 = commercial gym, 1 = home / basic, 2 = custom advanced
    var equipPreset by remember { mutableIntStateOf(0) }

    val previewPlan = remember(frequency) { PrepopulateRoutines.buildDaySplitPlan(frequency) }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GymLogLogo()
                PillBadge(
                    text = "${step + 1} / 3",
                    containerColor = tokens.accentSoft,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = tokens.glass3
            )

            Spacer(Modifier.height(20.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    fadeIn(motionTween(240, reducedMotion)) togetherWith fadeOut(motionTween(180, reducedMotion))
                },
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (isEs) "¿Cuántos días entrenarás por semana?" else "How many days a week will you train?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isEs) "Adaptaremos tus rutinas por días y la lógica de fatiga semanal a tu calendario real."
                                else "We'll adapt your day-split routines and weekly fatigue logic to your real schedule.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf((1..4).toList(), (5..7).toList()).forEach { days ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        days.forEach { d ->
                                            val selected = d == frequency
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .height(52.dp)
                                                    .clickable { frequency = d }
                                                    .testTag("onboarding_freq_$d"),
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primary else tokens.glass2,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) MaterialTheme.colorScheme.primary else tokens.borderStrong
                                                )
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "$d",
                                                        style = MonoNumericStyle.copy(
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        if (days.size < 4) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            StudioCard(contentPadding = 14.dp) {
                                Text(
                                    text = if (isEs) "Distribución sugerida ($frequency días/semana)" else "Suggested split ($frequency days/week)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = previewPlan.joinToString(" · ") { if (isEs) it.nameEs else it.nameEn },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        1 -> {
                            Icon(
                                Icons.Default.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (isEs) "Elige cómo empezar" else "Choose how to start",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            listOf(
                                Triple(
                                    0,
                                    if (isEs) "Plan guiado ($frequency días)" else "Starter plan ($frequency days)",
                                    if (isEs) "Instala una rutina separada por días lista para iniciar hoy." else "Installs a day-split routine ready to start today."
                                ),
                                Triple(
                                    1,
                                    if (isEs) "Crear mi propia rutina" else "Build my own routine",
                                    if (isEs) "Empieza vacío y configura cada día a tu gusto." else "Start blank and customize every training day."
                                ),
                                Triple(
                                    2,
                                    if (isEs) "Ir directo a entreno libre" else "Skip to free workout",
                                    if (isEs) "Entra sin rutinas y registra ejercicios sobre la marcha." else "Jump straight in and log exercises on the fly."
                                )
                            ).forEach { (idx, title, desc) ->
                                val selected = routineMode == idx
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { routineMode = idx }
                                        .testTag("onboarding_mode_$idx"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) tokens.accentSoft else tokens.glass2,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else tokens.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.height(2.dp))
                                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            if (routineMode == 0) {
                                StudioCard(contentPadding = 12.dp) {
                                    Text(
                                        text = if (isEs) "Vista previa día a día" else "Day-by-day preview",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    previewPlan.forEach { tpl ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isEs) tpl.nameEs else tpl.nameEn,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = strings.exercisesCount(tpl.exercises.size),
                                                style = MonoNumericStyle.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (isEs) "¿Dónde entrenas normalmente?" else "Where do you usually train?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isEs) "Elige tu unidad y un perfil de equipo. Siempre podrás ajustarlo después en Ajustes."
                                else "Pick your unit and an equipment preset. You can always tweak it later in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AstryxSegmentedControl(
                                options = listOf("kg", "lbs"),
                                selectedIndex = if (unit == WeightUnit.KG) 0 else 1,
                                onSelect = { unit = if (it == 0) WeightUnit.KG else WeightUnit.LBS },
                                tagPrefix = "onboarding_unit"
                            )
                            listOf(
                                Triple(
                                    0,
                                    if (isEs) "Gimnasio comercial" else "Commercial gym",
                                    if (isEs) "Discos de 1.25 a 25 kg · saltos de 2 kg y 5 kg" else "Plates 1.25–25 kg · 2 kg & 5 kg steps"
                                ),
                                Triple(
                                    1,
                                    if (isEs) "En casa / equipo básico" else "Home / basic setup",
                                    if (isEs) "Discos de 1.25 a 10 kg · saltos de 1 kg y 2.5 kg" else "Plates 1.25–10 kg · 1 kg & 2.5 kg steps"
                                ),
                                Triple(
                                    2,
                                    if (isEs) "Personalizar (avanzado)" else "Customize (advanced)",
                                    if (isEs) "Elige exactamente tus discos y saltos (admite 1.25 o 7,5)" else "Set exact plates and steps (supports decimals)"
                                )
                            ).forEach { (idx, title, desc) ->
                                val selected = equipPreset == idx
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            equipPreset = idx
                                            when (idx) {
                                                0 -> {
                                                    platesCsv = "25,20,15,10,5,2.5,1.25"
                                                    dbStepText = "2"
                                                    machineStepText = "5"
                                                }
                                                1 -> {
                                                    platesCsv = "10,5,2.5,1.25"
                                                    dbStepText = "1"
                                                    machineStepText = "2.5"
                                                }
                                            }
                                        }
                                        .testTag("onboarding_equip_preset_$idx"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) tokens.accentSoft else tokens.glass2,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else tokens.border
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                            Spacer(Modifier.height(2.dp))
                                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(visible = equipPreset == 2) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = platesCsv,
                                        onValueChange = { platesCsv = it },
                                        label = { Text(if (isEs) "Discos disponibles (kg, separados por coma)" else "Available plates (kg, comma-separated)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("onboarding_plates_input")
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = dbStepText,
                                            onValueChange = { dbStepText = UnitConverter.sanitizeDecimalInput(it) },
                                            label = { Text(if (isEs) "Salto mancuerna (kg)" else "Dumbbell step (kg)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = machineStepText,
                                            onValueChange = { machineStepText = UnitConverter.sanitizeDecimalInput(it) },
                                            label = { Text(if (isEs) "Salto máquina (kg)" else "Machine step (kg)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isEs) "Aviso: GymLog ofrece orientación algorítmica de carga y no sustituye consejo médico ni fisioterapéutico."
                                else "Note: GymLog provides algorithmic load guidance and does not replace medical or physiotherapy advice.",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.mutedText
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    IconButton(onClick = { step-- }, modifier = Modifier.testTag("onboarding_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isEs) "Atrás" else "Back")
                    }
                } else {
                    TextButton(
                        onClick = {
                            onComplete(
                                frequency, unit, platesCsv,
                                UnitConverter.parseDecimalInput(dbStepText) ?: 2.0,
                                UnitConverter.parseDecimalInput(machineStepText) ?: 5.0,
                                emptyList(), true
                            )
                        }
                    ) {
                        Text(if (isEs) "Omitir" else "Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (step < 2) {
                    Button(
                        onClick = { step++ },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("onboarding_next")
                    ) {
                        Text(if (isEs) "Continuar" else "Next", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.size(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                } else {
                    Button(
                        onClick = {
                            onComplete(
                                frequency,
                                unit,
                                platesCsv,
                                UnitConverter.parseDecimalInput(dbStepText) ?: 2.0,
                                UnitConverter.parseDecimalInput(machineStepText) ?: 5.0,
                                if (routineMode == 0) previewPlan else emptyList(),
                                routineMode == 2
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("onboarding_finish")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isEs) "Empezar a entrenar" else "Start Training", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

