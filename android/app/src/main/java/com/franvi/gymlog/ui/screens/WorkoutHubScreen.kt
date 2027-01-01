package com.franvi.gymlog.ui.screens

import java.util.Calendar
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.CardioSessionEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.ExerciseGoalEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.remote.SupabaseContractConstants
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.CardioModality
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.domain.RoutineTemplate
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.ui.components.AstryxSegmentedControl
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.GpsCardioTrackerSheetContent
import com.franvi.gymlog.ui.components.MuscleEmblemBadge
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.RoutineTemplatesSheetContent
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

/**
 * Prompt Maestro "Workout" Tab:
 * - Strict Day-Split horizontal tabs (Día 1 | Día 2 | ...) highlighting the next day due from history
 * - Shows ONLY that day's exercises + "Iniciar Día X"
 * - Always-visible "Entrenamiento libre vacío" button
 * - Quick access to Starter Templates, GPS Cardio, Onboarding relaunch, and embedded Exercise Library
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutHubScreen(
    prefs: UserPreferences,
    exercises: List<ExerciseEntity>,
    routines: List<RoutineEntity>,
    routineBlocks: List<RoutineBlockEntity>,
    workouts: List<WorkoutEntity>,
    cardioSessions: List<CardioSessionEntity>,
    personalRecords: List<PersonalRecordEntity>,
    goals: List<ExerciseGoalEntity>,
    bilboCycles: List<BilboCycleEntity>,
    isSupabaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    outboxCount: Int,
    onOpenDrawer: () -> Unit,
    onSyncNow: () -> Unit,
    onStartFreeWorkout: () -> Unit,
    onSelectActiveRoutine: (String) -> Unit = {},
    onLaunchRoutine: (RoutineEntity, List<RoutineBlockEntity>) -> Unit,
    onInstallTemplate: (RoutineTemplate) -> Unit,
    onResetRoutineToTemplate: (String) -> Unit = {},
    onSaveGpsCardio: (String, Int, Double, Int, String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onSaveGoal: (String, Double) -> Unit,
    onEnableBilbo: (String, Double) -> Unit,
    onCreateExercise: (String, String, String, String, String, String, Boolean, String) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    onTrainExerciseNow: (String) -> Unit,
    onRelaunchOnboarding: () -> Unit,
    onOpenLegacyRoutines: () -> Unit,
    contentBottomPadding: Dp = 24.dp
) {
    val isEs = prefs.language == AppLanguage.ES
    val strings = stringsFor(prefs.language)
    val tokens = LocalGymLogColors.current
    val exById = remember(exercises) { exercises.associateBy { it.id } }
    val dayShortLabels = strings.dayShortNames()

    var subTab by remember { mutableIntStateOf(0) } // 0 = Plan & Free, 1 = Library
    var showTemplates by remember { mutableStateOf(false) }
    var showGpsCardio by remember { mutableStateOf(false) }

    val activeRoutine = remember(routines, prefs.activeRoutineId) {
        routines.firstOrNull { it.id == prefs.activeRoutineId } ?: routines.firstOrNull()
    }

    // Keep the active routine pinned across days instead of rotating to different routines each weekday.
    val daySlots = remember(activeRoutine, routineBlocks) {
        val r = activeRoutine ?: return@remember emptyList()
        val allBlocks = routineBlocks.filter { it.routineId == r.id }.sortedBy { it.blockOrder }
        val byDay = allBlocks.groupBy { (it.dayOfWeek ?: r.scheduledDay ?: 0).coerceIn(0, 6) }.toSortedMap()
        if (byDay.size > 1) {
            byDay.entries.map { (dayIdx, dBlocks) ->
                Triple(r, dayIdx, dBlocks)
            }
        } else {
            listOf(Triple(r, byDay.keys.firstOrNull() ?: r.scheduledDay, allBlocks))
        }
    }

    /** Índice del día de la semana de hoy, con lunes = 0 (como `dayOfWeek`). */
    val hoyIdx = remember { (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7 }

    /**
     * Qué pestaña lleva «TOCA».
     *
     * Antes era `entrenosHechos % días`: la insignia saltaba a un día distinto
     * cada entreno y podía marking dos días a la vez o ninguno. «TOCA» dice
     * *hoy*, así que solo se marca la pestaña cuyo día de la semana es hoy, y si
     * hoy no toca rutina no se marca ninguna.
     */
    val nextDueIndex = remember(daySlots, hoyIdx) {
        daySlots.indexOfFirst { it.second == hoyIdx }
    }
    var selectedDayIdx by remember(activeRoutine?.id, daySlots.size) {
        mutableIntStateOf(
            if (nextDueIndex >= 0) nextDueIndex
            else 0
        )
    }

    if (subTab == 1) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("drawer_menu_btn")) {
                    Icon(Icons.Default.Menu, contentDescription = strings.menuCd)
                }
                Box(modifier = Modifier.weight(1f)) {
                    AstryxSegmentedControl(
                        options = listOf(if (isEs) "Rutinas" else "Routines", if (isEs) "Ejercicios" else "Exercises"),
                        selectedIndex = subTab,
                        onSelect = { subTab = it },
                        tagPrefix = "workout_subtab"
                    )
                }
            }
            LibraryScreen(
                prefs = prefs,
                exercises = exercises,
                personalRecords = personalRecords,
                goals = goals,
                bilboCycles = bilboCycles,
                isSupabaseConfigured = isSupabaseConfigured,
                isSignedIn = isSignedIn,
                isSyncing = isSyncing,
                outboxCount = outboxCount,
                onSyncNow = onSyncNow,
                onToggleFavorite = onToggleFavorite,
                onSaveNote = onSaveNote,
                onSaveGoal = onSaveGoal,
                onEnableBilbo = onEnableBilbo,
                onCreateExercise = onCreateExercise,
                onDeleteCustomExercise = onDeleteCustomExercise,
                onTrainNow = onTrainExerciseNow,
                contentBottomPadding = contentBottomPadding
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = contentBottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("workout_drawer_btn")) {
                        Icon(Icons.Default.Menu, contentDescription = strings.menuCd)
                    }
                    Text(
                        text = if (isEs) "Entreno" else "Workout",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                TextButton(onClick = onRelaunchOnboarding, modifier = Modifier.testTag("workout_onboarding_btn")) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEs) "Configurar" else "Setup")
                }
            }
        }

        item {
            AstryxSegmentedControl(
                options = listOf(if (isEs) "Rutinas" else "Routines", if (isEs) "Ejercicios" else "Exercises"),
                selectedIndex = subTab,
                onSelect = { subTab = it },
                tagPrefix = "workout_subtab"
            )
        }

        // Always-available Free Empty Workout CTA:
        // Primary when user has no routine yet; secondary when a day-split routine is ready to start
        item {
            if (daySlots.isEmpty()) {
                Button(
                    onClick = onStartFreeWorkout,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("free_empty_workout_primary_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isEs) "Entreno libre" else "Free workout",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onStartFreeWorkout,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.borderStrong),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("free_empty_workout_secondary_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isEs) "Entreno libre" else "Free workout",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Quick actions row: GPS Cardio & Templates
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showGpsCardio = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("hub_gps_cardio_btn")
                ) {
                    Icon(Icons.Default.DirectionsRun, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Cardio GPS" else "GPS Cardio", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showTemplates = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("hub_templates_btn")
                ) {
                    Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Plantillas" else "Templates", maxLines = 1)
                }
            }
        }

        // Persisted active routine selector when multiple routines exist
        if (routines.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(routines) { idx, r ->
                        val isActive = activeRoutine?.id == r.id
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectActiveRoutine(r.id) }
                                .testTag("active_routine_chip_$idx"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primary else tokens.glass2,
                            border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary else tokens.border)
                        ) {
                            Text(
                                text = r.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Strict Day-Split Horizontal Tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEs) "Rutinas por días (${daySlots.size})" else "Day-split routines (${daySlots.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = onOpenLegacyRoutines) {
                    Text(if (isEs) "Gestionar" else "Manage")
                }
            }
        }

        if (daySlots.isEmpty()) {
            item {
                StudioCard(tier = GlassTier.T2, contentPadding = 16.dp) {
                    Text(
                        if (isEs) "Aún no tienes rutinas creadas." else "No routines created yet.",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (isEs) "Instala un plan adaptado a tus ${prefs.weeklyFrequency} días/semana o pulsa Plantillas."
                        else "Install a starter split for your ${prefs.weeklyFrequency} days/week or browse Templates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            PrepopulateRoutines.buildDaySplitPlan(prefs.weeklyFrequency).forEach(onInstallTemplate)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isEs) "Crear plan de ${prefs.weeklyFrequency} días" else "Create ${prefs.weeklyFrequency}-day split")
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(daySlots) { idx, (_, dayIdx, _) ->
                        val isSelected = idx == selectedDayIdx
                        val isNextDue = idx == nextDueIndex
                        val dayCode = dayIdx?.let { dayShortLabels.getOrNull(it) }
                        val tabTitle = if (dayCode != null) {
                            "${strings.dayNumberPrefix} ${idx + 1} · $dayCode"
                        } else {
                            "${strings.dayNumberPrefix} ${idx + 1}"
                        }
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { selectedDayIdx = idx }
                                .testTag("day_split_tab_$idx"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) tokens.accentSoft else tokens.glass2,
                            border = BorderStroke(
                                width = if (isSelected || isNextDue) 1.5.dp else 1.dp,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isNextDue -> tokens.prAccent
                                    else -> tokens.border
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tabTitle,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isNextDue) {
                                    PillBadge(
                                        text = if (isEs) "TOCA" else "DUE",
                                        containerColor = tokens.prAccent.copy(alpha = 0.2f),
                                        contentColor = tokens.prAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val currentSlot = daySlots.getOrNull(selectedDayIdx.coerceIn(0, daySlots.lastIndex))
            if (currentSlot != null) {
                val (currentRoutine, slotDayIdx, blocks) = currentSlot
                val slotDayBadge = slotDayIdx?.let { dayShortLabels.getOrNull(it) }

                item {
                    val matchesTemplate = remember(currentRoutine.id, currentRoutine.templateId, currentRoutine.name) {
                        PrepopulateRoutines.matchesTemplate(currentRoutine.name, currentRoutine.templateId)
                    }
                    StudioCard(tier = GlassTier.T2, contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (slotDayBadge != null) "${currentRoutine.name} ($slotDayBadge)" else currentRoutine.name,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (currentRoutine.notes.isNotBlank()) {
                                    Text(
                                        currentRoutine.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            PillBadge(
                                text = strings.exercisesCount(blocks.size),
                                containerColor = tokens.glass3,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        blocks.forEachIndexed { idx, block ->
                            val ex = exById[block.exerciseId]
                            val exName = if (isEs) ex?.nameEs ?: block.exerciseId else ex?.nameEn ?: block.exerciseId
                            val mg = MuscleGroup.fromKey(ex?.muscleGroup)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                MuscleEmblemBadge(muscleGroup = mg, size = 34.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. $exName",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${block.targetSets} × ${block.targetReps} · ${block.restSeconds}s",
                                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (matchesTemplate) {
                                OutlinedButton(
                                    onClick = { onResetRoutineToTemplate(currentRoutine.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("hub_reset_template_btn")
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isEs) "Restablecer" else "Reset", maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    val dayRoutine = if (slotDayBadge != null) {
                                        currentRoutine.copy(name = "${currentRoutine.name} · $slotDayBadge", scheduledDay = slotDayIdx)
                                    } else currentRoutine
                                    onLaunchRoutine(dayRoutine, blocks)
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("start_day_split_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isEs) "Iniciar Día ${selectedDayIdx + 1}" else "Start Day ${selectedDayIdx + 1}",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        if (cardioSessions.isNotEmpty()) {
            item {
                val recent = cardioSessions.first()
                StudioCard(tier = GlassTier.T1, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                if (isEs) "Último cardio" else "Latest cardio",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${strings.cardioName(CardioModality.fromKey(recent.modality))} · ${recent.durationMinutes} ${strings.minShort} · ${"%.2f".format(recent.distanceKm)} km",
                                style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Text(
                            DateUtil.formatDisplayDate(recent.dateIso, prefs.language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showTemplates) {
        ModalBottomSheet(onDismissRequest = { showTemplates = false }) {
            RoutineTemplatesSheetContent(
                language = prefs.language,
                onInstall = {
                    onInstallTemplate(it)
                    showTemplates = false
                },
                onClose = { showTemplates = false }
            )
        }
    }

    if (showGpsCardio) {
        ModalBottomSheet(onDismissRequest = { showGpsCardio = false }) {
            GpsCardioTrackerSheetContent(
                language = prefs.language,
                onSaveGpsSession = { mod, dur, dist, kcal, pts ->
                    onSaveGpsCardio(mod, dur, dist, kcal, pts)
                    showGpsCardio = false
                },
                onClose = { showGpsCardio = false }
            )
        }
    }
}

