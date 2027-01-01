package com.franvi.gymlog.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.CardioSessionEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.data.repository.WorkoutSaveResult
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.CardioFatigueInput
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.EffectiveLoadCalculator
import com.franvi.gymlog.domain.EquipmentType
import com.franvi.gymlog.domain.ExerciseHistoryResolver
import com.franvi.gymlog.domain.ExerciseSearchEngine
import com.franvi.gymlog.domain.LoadType
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.ProgressionCalculator
import com.franvi.gymlog.domain.RepEstimator
import com.franvi.gymlog.domain.SetType
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WearableFatigueInput
import com.franvi.gymlog.domain.WeightProgressionEngine
import com.franvi.gymlog.domain.WeightSuggestionEngine
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxNumericCell
import com.franvi.gymlog.ui.components.AstryxPillChip
import com.franvi.gymlog.ui.components.BilboCycleCard
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.EmptyStatePanel
import com.franvi.gymlog.ui.components.FatigueBreakdownSheetContent
import com.franvi.gymlog.ui.components.FeaturedSpotlightCard
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.GymLogLogo
import com.franvi.gymlog.ui.components.MuscleEmblemBadge
import com.franvi.gymlog.ui.components.PageHeader
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.PrCelebrationEvent
import com.franvi.gymlog.ui.components.PrCelebrationOverlay
import com.franvi.gymlog.ui.components.PremiumRingGauge
import com.franvi.gymlog.ui.components.SectionTitle
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.components.SyncStatusPill
import com.franvi.gymlog.ui.components.WeeklyCalendarStrip
import com.franvi.gymlog.ui.components.WeightSuggestionBar
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.LocalReducedMotion
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.theme.SpaceGroteskFontFamily
import com.franvi.gymlog.ui.theme.motionSpring
import com.franvi.gymlog.ui.theme.motionTween
import com.franvi.gymlog.ui.viewmodel.ActiveExerciseBlock
import com.franvi.gymlog.ui.viewmodel.ActiveWorkoutDraft
import com.franvi.gymlog.ui.viewmodel.DraftSet
import com.franvi.gymlog.ui.viewmodel.RestTimerState
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val LoggerYellow = Color(0xFFFACC15)
private val LoggerYellowSoft = Color(0x24FACC15)
private val LoggerYellowBorder = Color(0x66FACC15)
private val LoggerYellowInk = Color(0xFF0A0C0E)
private val LoggerGreen = Color(0xFF22C55E)
private val LoggerGreenSoft = Color(0x2222C55E)
private val LoggerFailureRed = Color(0xFFEF4444)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainScreen(
    prefs: UserPreferences,
    exercises: List<ExerciseEntity>,
    routines: List<RoutineEntity>,
    routineBlocks: List<RoutineBlockEntity>,
    bilboCycles: List<BilboCycleEntity>,
    latestWearable: WearableDailyEntity?,
    recentWorkouts: List<WorkoutEntity>,
    allWorkoutSets: List<WorkoutSetEntity>,
    personalRecords: List<PersonalRecordEntity>,
    cardioSessions: List<CardioSessionEntity> = emptyList(),
    latestBodyWeightKg: Double? = null,
    latestBodyWeightDateIso: String? = null,
    prCount: Int,
    activeWorkout: ActiveWorkoutDraft?,
    savedSummary: WorkoutSaveResult?,
    prCelebration: PrCelebrationEvent? = null,
    outboxCount: Int,
    isSupabaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onOpenLogin: () -> Unit,
    onStartWorkout: () -> Unit,
    onStartRestTimer: (Int) -> Unit,
    restTimer: RestTimerState = RestTimerState(),
    onStartBlockRestTimer: (Int, Int) -> Unit = { _, sec -> onStartRestTimer(sec) },
    onToggleRestTimerPause: () -> Unit = {},
    onAdjustRestTimer: (Int) -> Unit = {},
    onSwitchRestTimerPreset: (Int) -> Unit = {},
    onDismissRestTimer: () -> Unit = {},
    onSetRestAutoStart: (Boolean) -> Unit = {},
    onSetRestTimerSeconds: (Int) -> Unit = {},
    onToggleFavorite: (String, Boolean) -> Unit = { _, _ -> },
    onLaunchRoutine: (RoutineEntity, List<RoutineBlockEntity>) -> Unit,
    onUpdateTitle: (String) -> Unit,
    onAddExercise: (String) -> Unit,
    onAddExercises: (List<String>) -> Unit = { list -> list.forEach(onAddExercise) },
    onApplySuggestedWeight: (Int) -> Unit = {},
    onSaveWeeklyBodyWeight: (Double) -> Unit = {},
    onDismissWeeklyWeightPrompt: () -> Unit = {},
    onRemoveExercise: (Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onRemoveSet: (Int, String) -> Unit,
    onUpdateSet: (Int, String, (DraftSet) -> DraftSet) -> Unit,
    onEnableBilbo: (String, Double) -> Unit,
    onFinishWorkout: () -> Unit,
    onDiscardWorkout: () -> Unit,
    onDeleteWorkout: (String) -> Unit,
    onDismissSavedSummary: () -> Unit,
    onDismissPrCelebration: () -> Unit = {},
    onNavigateToHealth: () -> Unit,
    onNavigateToRoutines: () -> Unit,
    onNavigateToStats: () -> Unit,
    contentBottomPadding: Dp = 96.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val haptics = LocalHapticFeedback.current
    var showPicker by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var inspectingWorkout by remember { mutableStateOf<WorkoutEntity?>(null) }
    var workoutPendingDelete by remember { mutableStateOf<WorkoutEntity?>(null) }
    var inspectingFatigueIdx by remember { mutableStateOf<Int?>(null) }
    var quickLaunchDayPickerTarget by remember { mutableStateOf<Pair<RoutineEntity, List<RoutineBlockEntity>>?>(null) }

    val exById = remember(exercises) { exercises.associateBy { it.id } }
    val bilboById = remember(bilboCycles) { bilboCycles.associateBy { it.exerciseId } }
    val blocksByRoutine = remember(routineBlocks) { routineBlocks.groupBy { it.routineId } }
    val days = strings.dayShortNames()
    val fullDayNames = remember(prefs.language) {
        if (prefs.language == AppLanguage.ES) listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        else listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }

    val weekDatesList = remember { DateUtil.currentWeekDates() }
    val todayIso = remember { DateUtil.todayIso() }
    val todayIdx = remember(weekDatesList, todayIso) { weekDatesList.indexOf(todayIso).coerceAtLeast(0) }
    var selectedDayIdx by remember(todayIdx) { mutableIntStateOf(todayIdx) }

    val weekDatesSet = remember(weekDatesList) { weekDatesList.toSet() }
    val workoutDateSet = remember(recentWorkouts) { recentWorkouts.map { it.dateIso }.toSet() }
    val scheduledDaySet = remember(routines, routineBlocks) {
        buildSet {
            routines.mapNotNullTo(this) { it.scheduledDay }
            routineBlocks.mapNotNullTo(this) { it.dayOfWeek }
        }
    }

    val weeklyVolKg = remember(recentWorkouts, weekDatesSet) {
        recentWorkouts.filter { it.dateIso in weekDatesSet }.sumOf { it.totalVolumeKg }
    }
    val weeklyGoalKg = remember(recentWorkouts, todayIso) {
        val currentWeekKey = DateUtil.weekIndexKey(todayIso)
        val priorWeeks = recentWorkouts
            .groupBy { DateUtil.weekIndexKey(it.dateIso) }
            .filterKeys { it != currentWeekKey }
            .values
            .map { list -> list.sumOf { it.totalVolumeKg } }
            .filter { it > 0.0 }
        if (priorWeeks.isNotEmpty()) {
            val avg = priorWeeks.average()
            ((avg / 500.0).roundToInt() * 500.0).coerceAtLeast(2500.0)
        } else {
            10000.0
        }
    }
    val (currentStreak, _) = remember(recentWorkouts) {
        ProgressionCalculator.calculateStreaks(recentWorkouts.map { it.dateIso })
    }

    val topPr = remember(personalRecords) {
        personalRecords.maxByOrNull { it.oneRmKg.takeIf { v -> v > 0 } ?: it.weightKg }
    }
    val activeBilbo = remember(bilboCycles) {
        bilboCycles.maxByOrNull { it.updatedAtMs }
    }
    // Keep the user's persisted active routine pinned across days instead of swapping each weekday.
    val todayRoutine = remember(routines, blocksByRoutine, todayIdx, prefs.activeRoutineId) {
        routines.firstOrNull { it.id == prefs.activeRoutineId }
            ?: routines.firstOrNull { r ->
                blocksByRoutine[r.id].orEmpty().any { it.dayOfWeek == todayIdx }
            }
            ?: routines.firstOrNull { it.scheduledDay == todayIdx }
            ?: routines.firstOrNull()
    }
    val formattedHeaderDate = remember(prefs.language) {
        val locale = if (prefs.language == AppLanguage.ES) Locale("es", "ES") else Locale.ENGLISH
        SimpleDateFormat("EEEE, d MMM", locale).format(Date()).replaceFirstChar { it.uppercase() }
    }

    // Honest Readiness score integrating 7-day strength sets, 72h cardio fatigue, and Health Connect when available
    val readiness = remember(latestWearable, recentWorkouts, allWorkoutSets, cardioSessions, todayIso, prefs.language, strings) {
        val todayDay = DateUtil.parseEpochDay(todayIso) ?: 0L
        val workoutDateById = recentWorkouts.associate { it.id to it.dateIso }
        val weeklyHardSets = allWorkoutSets.count { ws ->
            !ws.isWarmup && ws.completed && (workoutDateById[ws.workoutId]?.let { DateUtil.parseEpochDay(it) }?.let { todayDay - it in 0L..6L } == true)
        }
        val recentCardioInputs = cardioSessions.mapNotNull { c ->
            val day = DateUtil.parseEpochDay(c.dateIso) ?: return@mapNotNull null
            val diff = (todayDay - day).toInt()
            if (diff in 0..3) CardioFatigueInput(c.modality, c.durationMinutes, c.caloriesKcal, diff) else null
        }
        val latestDay = recentWorkouts.mapNotNull { DateUtil.parseEpochDay(it.dateIso) }.maxOrNull()
        val gap = if (latestDay != null) (todayDay - latestDay).toInt().coerceAtLeast(0) else null
        val wearableIn = latestWearable?.let { WearableFatigueInput(it.sleepMinutes, it.restingHr, it.avgHr) }
        val overall = WeightSuggestionEngine.computeOverallReadiness(
            weeklyHardSets = weeklyHardSets,
            recentCardio = recentCardioInputs,
            wearable = wearableIn,
            daysSinceLastStrength = gap
        )
        val sub = if (prefs.language == AppLanguage.ES) overall.subtitleEs else overall.subtitleEn
        val badge = if (overall.readinessPct >= 82) strings.readinessRecovered else strings.readinessOptimal
        Triple(overall.readinessPct, sub, badge)
    }

    // Live ticking elapsed seconds while workout is active
    var elapsedSec by remember(activeWorkout?.startedAtMs) { mutableLongStateOf(0L) }
    LaunchedEffect(activeWorkout?.startedAtMs) {
        val start = activeWorkout?.startedAtMs ?: return@LaunchedEffect
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    var expandedExerciseIdx by remember(activeWorkout?.startedAtMs) { mutableStateOf<Int?>(null) }

    val workoutBlocks = activeWorkout?.blocks.orEmpty()
    val activeRestHostIdx = restTimer.blockIndex?.takeIf { it in workoutBlocks.indices } ?: 0
    val activeRestHostKey = workoutBlocks.getOrNull(activeRestHostIdx)?.let { "${it.exerciseId}_$activeRestHostIdx" }
    val workoutListState = rememberLazyListState()
    val restHostItemVisible by remember(workoutListState, activeRestHostKey) {
        derivedStateOf {
            activeRestHostKey != null &&
                workoutListState.layoutInfo.visibleItemsInfo.any { it.key == activeRestHostKey }
        }
    }
    val restHostExpanded = activeWorkout != null && workoutBlocks.isNotEmpty() &&
        (expandedExerciseIdx == activeRestHostIdx || workoutBlocks.size == 1)
    val showRestFallback = activeWorkout != null && restTimer.isVisible &&
        !(restHostExpanded && restHostItemVisible)

    val lastSessionSetByExercise = remember(allWorkoutSets, recentWorkouts) {
        ExerciseHistoryResolver.lastWorkingSetByExercise(allWorkoutSets, recentWorkouts)
    }
    val lastSessionWeightByExercise = remember(lastSessionSetByExercise) {
        lastSessionSetByExercise.mapValues { it.value.weightKg }.filterValues { it > 0.0 }
    }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = workoutListState,
            modifier = Modifier.fillMaxSize().testTag("train_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(
                    title = if (activeWorkout == null) {
                        strings.trainGreeting
                    } else {
                        activeWorkout.title.ifBlank { if (prefs.language == AppLanguage.ES) "Sesión activa" else "Active session" }
                    },
                    leading = { GymLogLogo() },
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isSignedIn && activeWorkout == null) {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { onOpenLogin() }
                                        .testTag("train_login_button"),
                                    shape = RoundedCornerShape(8.dp),
                                    color = tokens.accentSoft,
                                    border = BorderStroke(1.dp, tokens.accentBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                                        Text(strings.openLoginLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                    }
                                }
                            }
                            SyncStatusPill(
                                isConfigured = isSupabaseConfigured,
                                isSignedIn = isSignedIn,
                                isSyncing = isSyncing,
                                outboxCount = outboxCount,
                                onClick = onSyncNow
                            )
                        }
                    }
                )
            }

            if (activeWorkout == null) {
                // 1. Interactive 7-Day Calendar Strip + Contextual Preview Card
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = formattedHeaderDate,
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.4.sp),
                            color = tokens.mutedText
                        )
                        WeeklyCalendarStrip(
                            weekDates = weekDatesList,
                            dayLabels = days,
                            todayIso = todayIso,
                            selectedIndex = selectedDayIdx,
                            workoutDateSet = workoutDateSet,
                            scheduledDaySet = scheduledDaySet,
                            onSelectIndex = { selectedDayIdx = it }
                        )
                        AnimatedContent(
                            targetState = selectedDayIdx,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "day_preview"
                        ) { dayIdx ->
                            val selectedIso = weekDatesList.getOrElse(dayIdx) { todayIso }
                            val dayWorkout = recentWorkouts.firstOrNull { it.dateIso == selectedIso }
                            val dayRoutine = routines.firstOrNull { r ->
                                blocksByRoutine[r.id].orEmpty().any { it.dayOfWeek == dayIdx }
                            } ?: routines.firstOrNull { it.scheduledDay == dayIdx }
                            when {
                                dayWorkout != null -> {
                                    StudioCard(
                                        tier = GlassTier.T1,
                                        borderColor = tokens.success.copy(alpha = 0.28f),
                                        contentPadding = 12.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { inspectingWorkout = dayWorkout }
                                            .testTag("day_preview_workout")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(tokens.success)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        dayWorkout.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        "${dayWorkout.durationMinutes} ${strings.minShort} · ${dayWorkout.completedSets} ${strings.setsShort} · ${UnitConverter.formatVolume(dayWorkout.totalVolumeKg, prefs.weightUnit)}",
                                                        style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    )
                                                }
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = strings.tapToInspectLabel,
                                                tint = tokens.mutedText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                dayRoutine != null -> {
                                    val allBlocks = blocksByRoutine[dayRoutine.id].orEmpty()
                                    val blocks = allBlocks.filter { (it.dayOfWeek ?: dayRoutine.scheduledDay) == dayIdx }
                                        .ifEmpty { allBlocks }
                                    StudioCard(
                                        tier = GlassTier.T1,
                                        borderColor = tokens.accentBorder,
                                        contentPadding = 12.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                val dayLabel = fullDayNames.getOrElse(dayIdx) { days.getOrElse(dayIdx) { "" } }
                                                val scopedRoutine = if (allBlocks.any { it.dayOfWeek != null && it.dayOfWeek != dayRoutine.scheduledDay }) {
                                                    dayRoutine.copy(name = "${dayRoutine.name} · $dayLabel", scheduledDay = dayIdx)
                                                } else dayRoutine
                                                onLaunchRoutine(scopedRoutine, blocks)
                                            }
                                            .testTag("day_preview_routine")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    PillBadge(
                                                        text = strings.scheduledLabel,
                                                        containerColor = tokens.accentSoft,
                                                        contentColor = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        "${blocks.size} ${strings.exercisesCountLabel.lowercase()}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.mutedText
                                                    )
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    dayRoutine.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.PlayArrow,
                                                    contentDescription = strings.launchRoutine,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    StudioCard(tier = GlassTier.T1, contentPadding = 12.dp) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.NightsStay,
                                                contentDescription = null,
                                                tint = tokens.cardio,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Column {
                                                Text(strings.restDayTitle, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    strings.restDayBody,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 1.5 Weekly Body Weight Check-in Prompt (supports bodyweight & loaded/ballast calculations)
                if (EffectiveLoadCalculator.shouldPromptWeeklyWeight(latestBodyWeightDateIso, prefs.lastWeightPromptDismissedIso, todayIso)) {
                    item {
                        WeeklyBodyWeightCheckInCard(
                            currentWeightKg = latestBodyWeightKg,
                            lastDateIso = latestBodyWeightDateIso,
                            prefs = prefs,
                            onSaveKg = onSaveWeeklyBodyWeight,
                            onDismiss = onDismissWeeklyWeightPrompt
                        )
                    }
                }

                // 2. Dual Animated Rings Row (Readiness + Weekly Volume)
                item {
                    val (readinessPct, readinessSub, readinessBadge) = readiness
                    val volProgress = (weeklyVolKg / weeklyGoalKg).toFloat().coerceIn(0f, 1f)
                    val volFormatted = UnitConverter.formatVolume(weeklyVolKg, prefs.weightUnit)
                        .replace(" ${prefs.weightUnit.symbol}", "")
                    val goalFormatted = UnitConverter.formatVolume(weeklyGoalKg, prefs.weightUnit)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PremiumRingGauge(
                            title = strings.readinessLabel,
                            valueText = "$readinessPct%",
                            subtitle = readinessSub,
                            progress = readinessPct / 100f,
                            startColor = tokens.success,
                            endColor = Color(0xFF86EFAC),
                            badgeText = readinessBadge,
                            onClick = onNavigateToHealth,
                            testTag = "readiness_ring_card",
                            modifier = Modifier.weight(1f)
                        )
                        PremiumRingGauge(
                            title = strings.weeklyGoalLabel,
                            valueText = volFormatted,
                            subtitle = "${strings.ofGoalPrefix} $goalFormatted",
                            progress = volProgress,
                            startColor = MaterialTheme.colorScheme.primary,
                            endColor = tokens.accentHighlight,
                            badgeText = if (currentStreak > 0) "${currentStreak}d" else null,
                            onClick = onNavigateToStats,
                            testTag = "volume_ring_card",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Sculptural Hero Workout CTA
                item {
                    val heroBlocks = todayRoutine?.let { tr ->
                        val all = blocksByRoutine[tr.id].orEmpty()
                        all.filter { (it.dayOfWeek ?: tr.scheduledDay) == todayIdx }.ifEmpty { all }
                    }.orEmpty()
                    val estMinutes = if (heroBlocks.isNotEmpty()) {
                        (heroBlocks.sumOf { it.targetSets } * 3.5).roundToInt().coerceAtLeast(25)
                    } else 45
                    val heroMuscles = remember(heroBlocks, exById) {
                        heroBlocks.mapNotNull { b -> exById[b.exerciseId]?.muscleGroup }
                            .distinct()
                            .take(4)
                            .map { MuscleGroup.fromKey(it) }
                    }
                    val heroBrush = if (tokens.isDark) {
                        Brush.radialGradient(
                            colors = listOf(Color(0x28E5C07B), tokens.glass2),
                            center = Offset(140f, 0f),
                            radius = 680f
                        )
                    } else {
                        Brush.radialGradient(
                            colors = listOf(Color(0x1E9E7428), tokens.glass1),
                            center = Offset(140f, 0f),
                            radius = 680f
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.glass2,
                        border = BorderStroke(1.dp, tokens.accentBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(heroBrush)
                                .padding(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.todayFocusLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 1.1.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                PillBadge(
                                    text = if (todayRoutine != null) "$estMinutes ${strings.estimatedMinSuffix}" else "$prCount PRs",
                                    containerColor = tokens.accentSoft,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = todayRoutine?.name ?: strings.quickStartTitle,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (todayRoutine != null) {
                                    "${heroBlocks.size} ${strings.exercisesCountLabel.lowercase()} · ${heroBlocks.sumOf { it.targetSets }} ${strings.setsShort}"
                                } else {
                                    strings.quickStartSubtitle
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (heroMuscles.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    heroMuscles.forEach { mg ->
                                        MuscleEmblemBadge(muscleGroup = mg, size = 30.dp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        if (todayRoutine != null) {
                                            onLaunchRoutine(todayRoutine, heroBlocks)
                                        } else {
                                            onStartWorkout()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("start_workout_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (todayRoutine != null) strings.launchRoutine else strings.startWorkout,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                                OutlinedButton(
                                    onClick = if (todayRoutine != null) onStartWorkout else onNavigateToRoutines,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, tokens.borderStrong),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("open_routines_shortcut")
                                ) {
                                    Text(
                                        text = if (todayRoutine != null) strings.freeSessionAction else strings.navRoutines,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Featured PR & Bilbo Cycle Spotlight Card
                if (topPr != null || activeBilbo != null) {
                    item {
                        FeaturedSpotlightCard(
                            topPr = topPr,
                            topPrExerciseName = topPr?.let { exById[it.exerciseId]?.displayName(prefs.language) },
                            topPrLoadType = topPr?.let { exById[it.exerciseId]?.loadType },
                            userBodyWeightKg = latestBodyWeightKg,
                            activeBilbo = activeBilbo,
                            bilboExerciseName = activeBilbo?.let { exById[it.exerciseId]?.displayName(prefs.language) },
                            unit = prefs.weightUnit,
                            language = prefs.language,
                            onViewStats = onNavigateToStats
                        )
                    }
                }

                // 5. Quick Routines Horizontal Carousel
                if (routines.isNotEmpty()) {
                    item {
                        SectionTitle(
                            title = strings.quickLaunchLabel,
                            trailing = {
                                TextButton(onClick = onNavigateToRoutines) {
                                    Text(strings.all, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        )
                    }
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 4.dp)
                        ) {
                            items(routines.take(6), key = { "ql_${it.id}" }) { r ->
                                val blocks = blocksByRoutine[r.id].orEmpty()
                                val rDays = blocks.mapNotNull { it.dayOfWeek ?: r.scheduledDay }.distinct().sorted()
                                val leadMuscle = blocks.firstOrNull()?.let { exById[it.exerciseId]?.muscleGroup }
                                    ?.let { MuscleGroup.fromKey(it) } ?: MuscleGroup.FULL_BODY
                                val preview = blocks.take(2)
                                    .mapNotNull { b -> exById[b.exerciseId]?.displayName(prefs.language) }
                                    .joinToString(" · ")
                                StudioCard(
                                    tier = GlassTier.T2,
                                    contentPadding = 14.dp,
                                    modifier = Modifier
                                        .width(228.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (rDays.size > 1) {
                                                quickLaunchDayPickerTarget = r to blocks
                                            } else {
                                                onLaunchRoutine(r, blocks)
                                            }
                                        }
                                        .testTag("quick_routine_${r.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MuscleEmblemBadge(muscleGroup = leadMuscle, size = 34.dp)
                                        val badgeLabel = rDays.filter { it in days.indices }.joinToString("·") { days[it] }
                                        if (badgeLabel.isNotBlank()) {
                                            PillBadge(
                                                text = badgeLabel,
                                                containerColor = tokens.accentSoft,
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        // Dos líneas para que sufijos como «B1»/«B2» de
                                        // los nombres de rutina no queden cortos (issue #126).
                                        text = r.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (preview.isNotBlank()) preview else "${blocks.size} ${strings.exercisesCountLabel.lowercase()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${blocks.size} ${strings.exercisesCountLabel.lowercase()}",
                                            style = MonoNumericStyle.copy(fontSize = 11.sp, color = tokens.mutedText)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accentSoft)
                                                .border(1.dp, tokens.accentBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.PlayArrow,
                                                contentDescription = strings.launchRoutine,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Hairline Recent Sessions Feed
                if (recentWorkouts.isNotEmpty()) {
                    item { SectionTitle(title = strings.lastSessionLabel) }
                    item {
                        StudioCard(tier = GlassTier.T1, contentPadding = 0.dp) {
                            recentWorkouts.take(6).forEachIndexed { idx, w ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = tokens.hairline,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { inspectingWorkout = w }
                                        .padding(horizontal = 14.dp, vertical = 13.dp)
                                        .testTag("workout_history_${w.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (w.syncState == "synced") tokens.success else tokens.warning)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                w.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${DateUtil.formatDisplayDate(w.dateIso, prefs.language)} · ${w.durationMinutes} ${strings.minShort} · ${w.completedSets} ${strings.setsShort}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = UnitConverter.formatVolume(w.totalVolumeKg, prefs.weightUnit),
                                            style = MonoNumericStyle.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = strings.tapToInspectLabel,
                                            tint = tokens.mutedText,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (routines.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.FitnessCenter,
                            title = strings.quickStartTitle,
                            body = strings.emptyWorkoutHint
                        )
                    }
                }
            } else {
                // ACTIVE WORKOUT SESSION — Live Elapsed Timer + Compact Athletic Table
                item {
                    val mm = elapsedSec / 60
                    val ss = elapsedSec % 60
                    val elapsedStr = String.format("%02d:%02d", mm, ss)

                    StudioCard(tier = GlassTier.T2, borderColor = tokens.accentBorder, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PillBadge(
                                    text = elapsedStr,
                                    containerColor = tokens.accentSoft,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                    icon = Icons.Default.Timer
                                )
                                Text(
                                    text = "${UnitConverter.formatVolume(activeWorkout.totalVolumeKg, prefs.weightUnit)} · ${activeWorkout.completedCount} ${strings.setsShort}",
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        val targetBlockIdx = expandedExerciseIdx?.takeIf { it in activeWorkout.blocks.indices } ?: 0
                                        onStartBlockRestTimer(targetBlockIdx, prefs.restTimerSeconds)
                                    }
                                    .testTag("manual_rest_timer_button"),
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.glass3,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Timer, contentDescription = strings.restTimerTitle, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("${prefs.restTimerSeconds}s", style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = activeWorkout.title,
                            onValueChange = onUpdateTitle,
                            placeholder = { Text(strings.workoutTitleHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = tokens.borderStrong,
                                focusedContainerColor = tokens.glass1,
                                unfocusedContainerColor = tokens.glass1
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("workout_title_input")
                        )
                        Spacer(Modifier.height(10.dp))
                        var showWorkoutMenu by remember { mutableStateOf(false) }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onFinishWorkout,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("save_workout_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.saveWorkout, fontWeight = FontWeight.SemiBold)
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { showWorkoutMenu = true },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    border = BorderStroke(1.dp, tokens.border),
                                    modifier = Modifier.height(48.dp).testTag("workout_more_menu_button")
                                ) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = if (prefs.language == AppLanguage.ES) "M\u00e1s opciones" else "More options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showWorkoutMenu,
                                    onDismissRequest = { showWorkoutMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(strings.discardWorkout, color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showWorkoutMenu = false
                                            showDiscardConfirm = true
                                        },
                                        modifier = Modifier.testTag("discard_workout_button")
                                    )
                                }
                            }
                        }
                    }
                }

                if (showRestFallback) {
                    item(key = "active_rest_panel_fallback") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = tokens.glass1,
                            border = BorderStroke(1.dp, tokens.accentBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            ActiveRestPanel(
                                restTimer = restTimer,
                                onToggleRestTimerPause = onToggleRestTimerPause,
                                onAdjustRestTimer = onAdjustRestTimer,
                                onSwitchRestTimerPreset = onSwitchRestTimerPreset,
                                onDismissRestTimer = onDismissRestTimer
                            )
                        }
                    }
                }

                if (activeWorkout.blocks.isEmpty()) {
                    item {
                        var quickQuery by remember { mutableStateOf("") }
                        val quickItems = remember(exercises) {
                            exercises.map { ex ->
                                ExerciseSearchEngine.SearchItem(
                                    id = ex.id,
                                    nameEs = ex.nameEs,
                                    nameEn = ex.nameEn,
                                    muscleGroup = ex.muscleGroup,
                                    equipment = ex.equipment,
                                    isFavorite = ex.isFavorite,
                                    usageCount = ex.usageCount
                                )
                            }
                        }
                        val quickSuggestions = remember(quickItems, quickQuery, exercises) {
                            val byId = exercises.associateBy { it.id }
                            ExerciseSearchEngine.filterAndRank(
                                items = quickItems,
                                query = quickQuery,
                                favoritesOnly = false,
                                recentOnly = false
                            ).take(6).mapNotNull { byId[it.id] }
                        }
                        StudioCard(tier = GlassTier.T2, contentPadding = 16.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (prefs.language == AppLanguage.ES) "Añade ejercicios para empezar" else "Add exercises to start",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedTextField(
                                    value = quickQuery,
                                    onValueChange = { quickQuery = it },
                                    placeholder = {
                                        Text(
                                            if (prefs.language == AppLanguage.ES) "Buscar ejercicio rápido..." else "Quick search exercise..."
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        if (quickQuery.isNotEmpty()) {
                                            IconButton(onClick = { quickQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = strings.close, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("free_workout_quick_search")
                                )
                                if (quickSuggestions.isNotEmpty()) {
                                    Text(
                                        text = if (quickQuery.isBlank()) {
                                            if (prefs.language == AppLanguage.ES) "Favoritos y recientes" else "Favorites & recent"
                                        } else {
                                            if (prefs.language == AppLanguage.ES) "Resultados" else "Results"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        quickSuggestions.forEach { ex ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = tokens.glass1,
                                                border = BorderStroke(1.dp, tokens.border),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { onAddExercise(ex.id) }
                                                    .testTag("quick_add_exercise_${ex.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = ex.displayName(prefs.language),
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = strings.addExercise,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = { showPicker = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_exercise_empty_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("+ ${strings.addExercise}".replace("+ + ", "+ "))
                                }
                            }
                        }
                    }
                }

                itemsIndexed(activeWorkout.blocks, key = { idx, b -> "${b.exerciseId}_$idx" }) { blockIdx, block ->
                    val exEntity = exById[block.exerciseId]
                    val isExpanded = expandedExerciseIdx == blockIdx || activeWorkout.blocks.size == 1
                    val lastKg = lastSessionWeightByExercise[block.exerciseId]
                        ?: block.weightSuggestion?.baseWeightKg?.takeIf { it > 0.0 }
                    // 1RM de referencia para las reps aproximadas: mejor Epley entre
                    // las series de trabajo ya guardadas de este ejercicio.
                    val reference1Rm = remember(allWorkoutSets, block.exerciseId) {
                        RepEstimator.referenceOneRmKg(
                            allWorkoutSets
                                .filter { it.exerciseId == block.exerciseId && !it.isWarmup }
                                .map { it.weightKg to it.reps }
                        )
                    }
                    if (isExpanded) {
                        val isThisBlockResting = restTimer.isVisible && !showRestFallback && blockIdx == activeRestHostIdx
                        AstryxExerciseBlockCard(
                            exercise = exEntity,
                            block = block,
                            bilbo = bilboById[block.exerciseId],
                            userBodyWeightKg = latestBodyWeightKg,
                            lastSessionSet = lastSessionSetByExercise[block.exerciseId],
                            reference1RmKg = reference1Rm,
                            prefs = prefs,
                            onCollapse = if (activeWorkout.blocks.size > 1) {
                                { expandedExerciseIdx = null }
                            } else null,
                            restTimer = if (isThisBlockResting) restTimer else RestTimerState(isVisible = false),
                            onStartBlockRest = { sec -> onStartBlockRestTimer(blockIdx, sec) },
                            onToggleRestTimerPause = onToggleRestTimerPause,
                            onAdjustRestTimer = onAdjustRestTimer,
                            onSwitchRestTimerPreset = onSwitchRestTimerPreset,
                            onDismissRestTimer = onDismissRestTimer,
                            onSetRestAutoStart = onSetRestAutoStart,
                            onSetRestTimerSeconds = onSetRestTimerSeconds,
                            onToggleFavorite = {
                                val currentFav = exEntity?.isFavorite == true
                                onToggleFavorite(block.exerciseId, currentFav)
                            },
                            onSaveWorkout = onFinishWorkout,
                            onApplySuggested = { onApplySuggestedWeight(blockIdx) },
                            onInspectFatigue = { inspectingFatigueIdx = blockIdx },
                            onRemoveExercise = { onRemoveExercise(blockIdx) },
                            onAddSet = { onAddSet(blockIdx) },
                            onRemoveSet = { setId -> onRemoveSet(blockIdx, setId) },
                            onUpdateSet = { setId, updater -> onUpdateSet(blockIdx, setId, updater) },
                            onHaptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onEnableBilbo = { startKg -> onEnableBilbo(block.exerciseId, startKg) }
                        )
                    } else {
                        CollapsedExerciseListItem(
                            exercise = exEntity,
                            block = block,
                            lastWeightKg = lastKg,
                            prefs = prefs,
                            onClick = { expandedExerciseIdx = blockIdx }
                        )
                    }
                }

                if (activeWorkout.blocks.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { showPicker = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, tokens.accentBorder),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_exercise_list_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.addExercise, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Animated Champagne Gold PR Celebration Overlay
        PrCelebrationOverlay(
            event = prCelebration,
            unit = prefs.weightUnit,
            language = prefs.language,
            onDismiss = onDismissPrCelebration
        )
    }

    if (showPicker) {
        ModalBottomSheet(onDismissRequest = { showPicker = false }, containerColor = tokens.glass3) {
            ExercisePickerSheetContent(
                exercises = exercises,
                language = prefs.language,
                multiSelectEnabled = true,
                onPick = { id -> onAddExercise(id); showPicker = false },
                onPickMultiple = { ids ->
                    onAddExercises(ids)
                    showPicker = false
                }
            )
        }
    }

    inspectingFatigueIdx?.let { idx ->
        val block = activeWorkout?.blocks?.getOrNull(idx)
        val suggestion = block?.weightSuggestion
        if (block != null && suggestion != null) {
            ModalBottomSheet(onDismissRequest = { inspectingFatigueIdx = null }, containerColor = tokens.glass3) {
                FatigueBreakdownSheetContent(
                    exerciseName = exById[block.exerciseId]?.displayName(prefs.language) ?: block.exerciseId,
                    suggestion = suggestion,
                    unit = prefs.weightUnit,
                    language = prefs.language,
                    onApply = {
                        onApplySuggestedWeight(idx)
                        inspectingFatigueIdx = null
                    }
                )
            }
        }
    }

    quickLaunchDayPickerTarget?.let { (routine, blocks) ->
        val dayPickerState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val groupedByDay = blocks.groupBy { (it.dayOfWeek ?: routine.scheduledDay ?: 0).coerceIn(0, 6) }.toSortedMap()
        ModalBottomSheet(
            onDismissRequest = { quickLaunchDayPickerTarget = null },
            sheetState = dayPickerState,
            containerColor = tokens.glass3
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("home_day_picker_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.pickDayToLaunch, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(routine.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                groupedByDay.forEach { (dayIdx, dayBlocks) ->
                    val dayName = fullDayNames.getOrElse(dayIdx) { days.getOrElse(dayIdx) { "${strings.dayNumberPrefix} ${dayIdx + 1}" } }
                    val preview = dayBlocks.take(3).joinToString(", ") { b ->
                        exById[b.exerciseId]?.displayName(prefs.language) ?: b.exerciseId
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val chosenBlocks = dayBlocks.sortedBy { it.blockOrder }
                                val dayRoutine = routine.copy(name = "${routine.name} · $dayName", scheduledDay = dayIdx)
                                quickLaunchDayPickerTarget = null
                                onLaunchRoutine(dayRoutine, chosenBlocks)
                            }
                            .testTag("home_day_picker_option_$dayIdx"),
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.glass2,
                        border = BorderStroke(1.dp, tokens.accentBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (preview.isNotBlank()) {
                                    Text(
                                        preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            PillBadge(text = "${dayBlocks.size} ${strings.exercisesCountLabel.lowercase()}")
                        }
                    }
                }
                OutlinedButton(
                    onClick = { quickLaunchDayPickerTarget = null },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(strings.cancel) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    inspectingWorkout?.let { w ->
        val wSets = remember(allWorkoutSets, w.id) { allWorkoutSets.filter { it.workoutId == w.id } }
        ModalBottomSheet(onDismissRequest = { inspectingWorkout = null }, containerColor = tokens.glass3) {
            WorkoutDetailSheetContent(
                workout = w,
                sets = wSets,
                exById = exById,
                prefs = prefs,
                onDelete = {
                    inspectingWorkout = null
                    workoutPendingDelete = w
                }
            )
        }
    }

    workoutPendingDelete?.let { w ->
        ConfirmDialog(
            title = strings.delete,
            body = strings.deleteWorkoutConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = {
                onDeleteWorkout(w.id)
                workoutPendingDelete = null
            },
            onDismiss = { workoutPendingDelete = null }
        )
    }

    if (showDiscardConfirm) {
        ConfirmDialog(
            title = strings.discardConfirmTitle,
            body = strings.discardConfirmBody,
            confirmLabel = strings.discardWorkout,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { showDiscardConfirm = false; onDiscardWorkout() },
            onDismiss = { showDiscardConfirm = false }
        )
    }

    if (savedSummary != null) {
        AlertDialog(
            onDismissRequest = onDismissSavedSummary,
            containerColor = tokens.glass3,
            shape = RoundedCornerShape(14.dp),
            icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) },
            title = { Text(strings.workoutSavedTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.workoutSavedSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${UnitConverter.formatVolume(savedSummary.workout.totalVolumeKg, prefs.weightUnit)} · ${savedSummary.workout.completedSets} ${strings.setsShort} · ${savedSummary.workout.durationMinutes} ${strings.minShort}",
                        style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    )
                    if (savedSummary.newPrCount > 0) {
                        PillBadge(
                            text = "${strings.newPrUnlocked} × ${savedSummary.newPrCount}",
                            containerColor = tokens.accentSoft,
                            contentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                }
            },
            confirmButton = { Button(onClick = onDismissSavedSummary, shape = RoundedCornerShape(8.dp)) { Text(strings.close) } }
        )
    }
}

@Composable
private fun HomeKpiChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    val tokens = LocalGymLogColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = tokens.glass1,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                }
                Text(
                    text = value,
                    style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accent),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WearableGlanceBar(wearable: WearableDailyEntity?, onClick: () -> Unit) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    StudioCard(
        tier = GlassTier.T1,
        contentPadding = 12.dp,
        modifier = Modifier.clickable { onClick() }.testTag("recovery_strip_card")
    ) {
        if (wearable == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Favorite, contentDescription = null, tint = tokens.cardio, modifier = Modifier.size(16.dp))
                    Text(strings.connectWearableCta, style = MaterialTheme.typography.bodyMedium)
                }
                PillBadge(text = strings.healthConnectTitle, containerColor = tokens.cardioContainer, contentColor = tokens.cardio)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                GlanceStat(Icons.Default.DirectionsRun, wearable.steps.toString(), strings.stepsLabel, tokens.cardio)
                GlanceStat(Icons.Default.NightsStay, wearable.sleepMinutes?.let { DateUtil.formatMinutesAsHours(it) } ?: "—", strings.sleepLabel, tokens.cardio)
                GlanceStat(Icons.Default.Favorite, wearable.avgHr?.let { "$it bpm" } ?: "—", strings.hrLabel, tokens.warning)
            }
        }
    }
}

@Composable
private fun GlanceStat(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Column {
            Text(value, style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CollapsedExerciseListItem(
    exercise: ExerciseEntity?,
    block: ActiveExerciseBlock,
    lastWeightKg: Double?,
    prefs: UserPreferences,
    onClick: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    val es = prefs.language == AppLanguage.ES
    val exName = exercise?.displayName(prefs.language) ?: block.exerciseId
    val completedSets = block.sets.count { it.completed }
    val totalSets = block.sets.size
    val allDone = totalSets > 0 && completedSets == totalSets
    val isTimeBlock = block.sets.any { it.isTimeMode } || block.blockType == "timed_test"
    val repsOrTimeLabel = if (isTimeBlock) {
        val sec = block.sets.firstOrNull()?.durationSeconds ?: block.sets.firstOrNull()?.durationInput?.toIntOrNull() ?: 45
        "${sec}s"
    } else {
        val reps = block.sets.firstOrNull()?.repsInput?.takeIf { it.isNotBlank() } ?: block.targetReps.toString()
        "$reps reps"
    }
    val recommendedKg = block.weightSuggestion?.takeIf { it.hasBaseline }?.suggestedWeightKg
        ?: block.suggestedLoadKg.takeIf { it > 0.0 }
    val recText = recommendedKg?.let { UnitConverter.formatWeight(it, prefs.weightUnit) } ?: "—"
    val lastText = lastWeightKg?.takeIf { it > 0.0 }?.let { UnitConverter.formatWeight(it, prefs.weightUnit) } ?: "—"

    StudioCard(
        tier = GlassTier.T2,
        borderColor = if (allDone) tokens.success.copy(alpha = 0.55f) else tokens.border,
        contentPadding = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("exercise_list_item_${block.exerciseId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = exName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$completedSets/$totalSets ${if (es) "series" else "sets"} · $repsOrTimeLabel",
                    style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${if (es) "Rec:" else "Rec:"} $recText",
                        style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "${if (es) "Última:" else "Last:"} $lastText",
                        style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
            if (allDone) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = tokens.success,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickAdjustChip(
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (accent) tokens.accentSoft else tokens.glass1,
        border = BorderStroke(1.dp, if (accent) tokens.accentBorder else tokens.border)
    ) {
        Text(
            text = label,
            style = MonoNumericStyle.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AstryxExerciseBlockCard(
    exercise: ExerciseEntity?,
    block: ActiveExerciseBlock,
    bilbo: BilboCycleEntity?,
    userBodyWeightKg: Double?,
    lastSessionSet: WorkoutSetEntity? = null,
    reference1RmKg: Double? = null,
    prefs: UserPreferences,
    onCollapse: (() -> Unit)? = null,
    restTimer: RestTimerState,
    onStartBlockRest: (Int) -> Unit,
    onToggleRestTimerPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSwitchRestTimerPreset: (Int) -> Unit,
    onDismissRestTimer: () -> Unit,
    onSetRestAutoStart: (Boolean) -> Unit,
    onSetRestTimerSeconds: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveWorkout: () -> Unit,
    onApplySuggested: () -> Unit,
    onInspectFatigue: () -> Unit,
    onRemoveExercise: () -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (String) -> Unit,
    onUpdateSet: (String, (DraftSet) -> DraftSet) -> Unit,
    onHaptic: () -> Unit,
    onEnableBilbo: (Double) -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val reducedMotion = LocalReducedMotion.current
    val exName = exercise?.displayName(prefs.language) ?: block.exerciseId
    val loadType = LoadType.fromKey(exercise?.loadType)
    val isTimeBlock = if (block.sets.isNotEmpty()) block.sets.any { it.isTimeMode } else block.blockType == "timed_test"

    var exTimerRunning by remember(block.exerciseId) { mutableStateOf(false) }
    var exTimerSec by remember(block.exerciseId) { mutableIntStateOf(0) }

    LaunchedEffect(exTimerRunning) {
        while (exTimerRunning) {
            delay(1000L)
            exTimerSec += 1
        }
    }

    val defaultBlockRestSec = remember(block.restSeconds, prefs.restTimerSeconds, prefs.restByExerciseEnabled) {
        (if (prefs.restByExerciseEnabled) block.restSeconds else prefs.restTimerSeconds).coerceIn(15, 600)
    }
    var selectedRestSec by remember(block.exerciseId, defaultBlockRestSec) {
        mutableIntStateOf(defaultBlockRestSec)
    }
    val restPresets = remember { listOf(60, 90, 120, 180) }

    StudioCard(
        tier = GlassTier.T2,
        contentPadding = 14.dp,
        modifier = Modifier.animateContentSize(motionTween(240, reducedMotion))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .let { if (onCollapse != null) it.clickable { onCollapse() } else it },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (block.lastSessionSummary.isNotBlank()) {
                    Text(
                        text = "${strings.lastSessionLabel}: ${block.lastSessionSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val best1Rm = block.sets.maxOfOrNull { it.estOneRmKg } ?: 0.0
                if (best1Rm > 0) {
                    PillBadge(
                        text = "${strings.oneRmShort} ${UnitConverter.formatWeight(best1Rm, prefs.weightUnit)}",
                        containerColor = tokens.accentSoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
                if (bilbo == null) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                val startKg = block.sets.firstOrNull()?.weightKg?.takeIf { it > 0 } ?: 40.0
                                onEnableBilbo(startKg)
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.glass3,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.AutoGraph, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Bilbo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (loadType == LoadType.BODYWEIGHT || loadType == LoadType.BODYWEIGHT_LOADED) {
            Spacer(Modifier.height(8.dp))
            val bwText = userBodyWeightKg?.let { UnitConverter.formatWeight(it, prefs.weightUnit) } ?: "-"
            val addedKg = block.sets.lastOrNull { !it.isWarmup }?.weightKg ?: 0.0
            val totalKg = EffectiveLoadCalculator.effectiveLoadKg(loadType.key, addedKg, userBodyWeightKg)
            val label = when {
                loadType == LoadType.BODYWEIGHT -> "${strings.weightBodyLabel}: $bwText"
                userBodyWeightKg != null && addedKg > 0.0 ->
                    "${strings.weightBodyLabel}: $bwText + ${UnitConverter.formatWeight(addedKg, prefs.weightUnit)} = ${UnitConverter.formatWeight(totalKg, prefs.weightUnit)}"
                else -> "${strings.weightLabel}: $bwText"
            }
            PillBadge(
                text = label,
                containerColor = tokens.accentSoft,
                contentColor = MaterialTheme.colorScheme.primary
            )
        }

        if (block.weightSuggestion != null && block.weightSuggestion.hasBaseline) {
            Spacer(Modifier.height(8.dp))
            WeightSuggestionBar(
                suggestion = block.weightSuggestion,
                unit = prefs.weightUnit,
                language = prefs.language,
                onApply = onApplySuggested,
                onInspect = onInspectFatigue
            )
        }

        if (bilbo != null) {
            Spacer(Modifier.height(8.dp))
            BilboCycleCard(cycle = bilbo, unit = prefs.weightUnit, language = prefs.language)
        }

        if (lastSessionSet != null && (lastSessionSet.weightKg > 0.0 || lastSessionSet.reps > 0 || (lastSessionSet.durationSeconds ?: 0) > 0)) {
            val lastWeightVal = UnitConverter.kgToDisplay(lastSessionSet.weightKg, prefs.weightUnit)
            val lastWeightText = "${UnitConverter.formatDecimalInput(lastWeightVal, prefs.language == AppLanguage.ES)} ${prefs.weightUnit.symbol}"
            val lastDetail = when {
                (lastSessionSet.durationSeconds ?: 0) > 0 -> "$lastWeightText · ${lastSessionSet.durationSeconds}s"
                lastSessionSet.weightKg > 0.0 && lastSessionSet.reps > 0 -> "$lastWeightText x ${lastSessionSet.reps}"
                lastSessionSet.weightKg > 0.0 -> lastWeightText
                else -> "${lastSessionSet.reps} ${strings.repsShort}"
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${strings.lastSessionLabel}: $lastDetail",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp).testTag("last_session_hint")
            )
        }

        Spacer(Modifier.height(10.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.glass1,
            border = BorderStroke(1.dp, tokens.border),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("toggle_block_mode_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(false, strings.repsModeLabel, "mode_reps_tab"),
                    Triple(true, strings.timeModeLabel, "mode_time_tab")
                ).forEach { (targetTimeMode, label, tag) ->
                    val active = isTimeBlock == targetTimeMode
                    // Verde primario de la app (no ámbar): el amarillo queda
                    // reservado para PR/series especiales y el verde comunica
                    // el estado activo del modo, como la nav y los CTAs.
                    val tabBg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = motionTween(180, reducedMotion),
                        label = "mode_tab_bg_$tag"
                    )
                    val tabInk by animateColorAsState(
                        targetValue = if (active) LoggerYellowInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = motionTween(180, reducedMotion),
                        label = "mode_tab_ink_$tag"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(tabBg)
                            .clickable {
                                val nextMode = if (targetTimeMode) "time" else "reps"
                                block.sets.forEach { s -> onUpdateSet(s.id) { it.copy(mode = nextMode) } }
                                if (!targetTimeMode) exTimerRunning = false
                            }
                            .testTag(tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = tabInk
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (block.sets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.setsShort.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(48.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                val weightHeader = if (loadType == LoadType.BODYWEIGHT_LOADED) {
                    if (prefs.language == AppLanguage.ES) "LASTRE" else "BALLAST"
                } else {
                    prefs.weightUnit.symbol.uppercase()
                }
                Text(
                    text = weightHeader,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1.05f),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = if (isTimeBlock) strings.timeModeLabel else strings.repsModeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(0.95f),
                    textAlign = TextAlign.Center,
                    color = if (isTimeBlock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.width(100.dp))
            }
        }

        Spacer(Modifier.height(6.dp))

        // Orden natural 1,2,3,… (antes se pintaban al revés 4,3,2,1) y UNA sola
        // serie editable: la primera sin confirmar. Las confirmadas se resumen
        // en filas compactas corregibles y las siguientes aparecen sólo cuando
        // les toca: al confirmar una, aparece automáticamente la siguiente.
        // Sin fila vacía extra cuando el plan ya está cubierto.
        val firstPendingIdx = remember(block.sets) { block.sets.indexOfFirst { !it.completed } }
        val completedSets = if (firstPendingIdx >= 0) block.sets.take(firstPendingIdx) else block.sets
        val activeSetIdx = if (firstPendingIdx in block.sets.indices) firstPendingIdx else -1

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(motionTween(240, reducedMotion)),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            completedSets.forEachIndexed { origIdx, s ->
                key(s.id) {
                    CompactCompletedSetRow(
                        index = origIdx + 1,
                        set = s,
                        onEdit = { onUpdateSet(s.id) { it.copy(completed = false) } },
                        onRemove = { onRemoveSet(s.id) }
                    )
                }
            }
            if (activeSetIdx >= 0) {
                val s = block.sets[activeSetIdx]
                val prevSet = if (activeSetIdx > 0) block.sets[activeSetIdx - 1] else null
                key(s.id) {
                    var isDeleting by remember(s.id) { mutableStateOf(false) }
                    LaunchedEffect(isDeleting) {
                        if (isDeleting) {
                            if (!reducedMotion) delay(220L)
                            onRemoveSet(s.id)
                        }
                    }

                    AnimatedVisibility(
                        visible = !isDeleting,
                        enter = expandVertically(
                            animationSpec = motionTween(240, reducedMotion),
                            expandFrom = Alignment.Top
                        ) + fadeIn(motionTween(200, reducedMotion)) + slideInVertically(
                            animationSpec = motionTween(240, reducedMotion),
                            initialOffsetY = { -it / 2 }
                        ),
                        exit = shrinkVertically(
                            animationSpec = motionTween(220, reducedMotion),
                            shrinkTowards = Alignment.Top
                        ) + fadeOut(motionTween(180, reducedMotion)) + slideOutHorizontally(
                            animationSpec = motionTween(220, reducedMotion),
                            targetOffsetX = { it / 3 }
                        )
                    ) {
                        AstryxSetCard(
                            index = activeSetIdx + 1,
                            set = s,
                            prevSet = prevSet,
                            reducedMotion = reducedMotion,
                            onUpdate = { onUpdateSet(s.id, it) },
                            onToggle = {
                                if (!s.completed) onHaptic()
                                onUpdateSet(s.id) { cur ->
                                    val autoWeight = if (cur.weightInput.isBlank() && prevSet != null) prevSet.weightInput else cur.weightInput
                                    val autoReps = if (!cur.isTimeMode && cur.repsInput.isBlank() && prevSet != null) prevSet.repsInput else cur.repsInput
                                    val autoDur = if (cur.isTimeMode && cur.durationInput.isBlank() && prevSet != null) prevSet.durationInput else cur.durationInput
                                    cur.copy(
                                        weightInput = autoWeight,
                                        repsInput = autoReps,
                                        durationInput = autoDur,
                                        completed = !cur.completed
                                    )
                                }
                            },
                            onRemove = { isDeleting = true }
                        )
                    }
                }
            }
        }

        // Reps aproximadas con el peso de la serie activa (Epley invertido desde
        // el 1RM de referencia): se recalcula al subir/bajar peso con ± y al
        // escribirlo. Sin referencia fiable lo dice en vez de inventar un número.
        if (activeSetIdx >= 0) {
            val estimateSet = block.sets[activeSetIdx]
            if (!estimateSet.isTimeMode) {
                val parsedKg = UnitConverter.displayToKg(
                    UnitConverter.parseDecimalInput(estimateSet.weightInput) ?: 0.0,
                    prefs.weightUnit
                )
                val est = RepEstimator.estimate(parsedKg, reference1RmKg)
                val estText = when (est) {
                    is RepEstimator.Estimate.Ok -> strings.repsEstimateHint(est.reps)
                    RepEstimator.Estimate.OutOfRange -> strings.repsEstimateOutOfRange
                    RepEstimator.Estimate.InsufficientData -> strings.repsEstimateNoData
                }
                Text(
                    text = estText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (est is RepEstimator.Estimate.Ok) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        tokens.mutedText
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .testTag("rep_estimate_hint")
                )
            }
        }

        val targetSetIdx = block.sets.indexOfFirst { !it.completed }.let { if (it >= 0) it else block.sets.lastIndex }
        if (targetSetIdx >= 0) {
            val targetSet = block.sets[targetSetIdx]
            val prevForTarget = if (targetSetIdx > 0) block.sets[targetSetIdx - 1] else null
            val stepValue = remember(exercise?.equipment, prefs.weightUnit, prefs.availablePlatesKg, prefs.dumbbellStepKg, prefs.machineStepKg) {
                WeightProgressionEngine.resolveStepDisplay(
                    equipment = exercise?.equipment,
                    unit = prefs.weightUnit,
                    availablePlatesKg = prefs.parsedAvailablePlatesKg,
                    dumbbellStepKg = prefs.dumbbellStepKg,
                    machineStepKg = prefs.machineStepKg
                )
            }
            val displayComma = targetSet.weightInput.contains(',') || (targetSet.weightInput.isBlank() && prefs.language == AppLanguage.ES)
            val stepLabel = UnitConverter.formatDecimalInput(stepValue, displayComma)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickAdjustChip("-${stepLabel} ${prefs.weightUnit.symbol}") {
                    onUpdateSet(targetSet.id) { cur ->
                        val useComma = cur.weightInput.contains(',')
                        val base = UnitConverter.parseDecimalInput(cur.weightInput)
                            ?: prevForTarget?.weightInput?.let { UnitConverter.parseDecimalInput(it) }
                            ?: 0.0
                        val next = (base - stepValue).coerceAtLeast(0.0)
                        cur.copy(weightInput = UnitConverter.formatDecimalInput(next, useComma))
                    }
                }
                QuickAdjustChip("+${stepLabel} ${prefs.weightUnit.symbol}") {
                    onUpdateSet(targetSet.id) { cur ->
                        val useComma = cur.weightInput.contains(',')
                        val base = UnitConverter.parseDecimalInput(cur.weightInput)
                            ?: prevForTarget?.weightInput?.let { UnitConverter.parseDecimalInput(it) }
                            ?: 0.0
                        val next = base + stepValue
                        cur.copy(weightInput = UnitConverter.formatDecimalInput(next, useComma))
                    }
                }
                if (targetSet.isTimeMode) {
                    QuickAdjustChip("-5s") {
                        onUpdateSet(targetSet.id) { cur ->
                            val base = cur.durationInput.toIntOrNull() ?: prevForTarget?.durationInput?.toIntOrNull() ?: 0
                            cur.copy(durationInput = (base - 5).coerceAtLeast(0).toString())
                        }
                    }
                    QuickAdjustChip("+5s") {
                        onUpdateSet(targetSet.id) { cur ->
                            val base = cur.durationInput.toIntOrNull() ?: prevForTarget?.durationInput?.toIntOrNull() ?: 0
                            cur.copy(durationInput = (base + 5).toString())
                        }
                    }
                } else {
                    QuickAdjustChip("-1 ${strings.repsShort}") {
                        onUpdateSet(targetSet.id) { cur ->
                            val base = cur.repsInput.toIntOrNull() ?: prevForTarget?.repsInput?.toIntOrNull() ?: 0
                            cur.copy(repsInput = (base - 1).coerceAtLeast(0).toString())
                        }
                    }
                    QuickAdjustChip("+1 ${strings.repsShort}") {
                        onUpdateSet(targetSet.id) { cur ->
                            val base = cur.repsInput.toIntOrNull() ?: prevForTarget?.repsInput?.toIntOrNull() ?: 0
                            cur.copy(repsInput = (base + 1).toString())
                        }
                    }
                }
                if (prevForTarget != null && (targetSet.weightInput.isBlank() || targetSet.repsInput.isBlank())) {
                    QuickAdjustChip(if (prefs.language == AppLanguage.ES) "Copiar" else "Copy", accent = true) {
                        onUpdateSet(targetSet.id) { cur ->
                            cur.copy(
                                weightInput = cur.weightInput.ifBlank { prevForTarget.weightInput },
                                repsInput = if (!cur.isTimeMode) cur.repsInput.ifBlank { prevForTarget.repsInput } else cur.repsInput,
                                durationInput = if (cur.isTimeMode) cur.durationInput.ifBlank { prevForTarget.durationInput } else cur.durationInput
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isTimeBlock,
            enter = expandVertically(
                animationSpec = motionTween(240, reducedMotion),
                expandFrom = Alignment.Top
            ) + fadeIn(motionTween(200, reducedMotion)),
            exit = shrinkVertically(
                animationSpec = motionTween(200, reducedMotion),
                shrinkTowards = Alignment.Top
            ) + fadeOut(motionTween(160, reducedMotion))
        ) {
            val timerBorderColor by animateColorAsState(
                targetValue = if (exTimerRunning) LoggerYellowBorder else tokens.border,
                animationSpec = motionTween(200, reducedMotion),
                label = "stopwatch_border"
            )
            val toggleBg by animateColorAsState(
                targetValue = if (exTimerRunning) LoggerYellowSoft else LoggerYellow,
                animationSpec = motionTween(180, reducedMotion),
                label = "stopwatch_toggle_bg"
            )
            val toggleInk by animateColorAsState(
                targetValue = if (exTimerRunning) LoggerYellow else LoggerYellowInk,
                animationSpec = motionTween(180, reducedMotion),
                label = "stopwatch_toggle_ink"
            )
            val canApplyTime = exTimerSec > 0 && block.sets.isNotEmpty()
            val applyBg by animateColorAsState(
                targetValue = if (canApplyTime) LoggerGreen else tokens.glass3,
                animationSpec = motionTween(180, reducedMotion),
                label = "stopwatch_apply_bg"
            )
            val applyInk by animateColorAsState(
                targetValue = if (canApplyTime) LoggerYellowInk else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = motionTween(180, reducedMotion),
                label = "stopwatch_apply_ink"
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = tokens.glass1,
                border = BorderStroke(1.dp, timerBorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("exercise_timer_bar")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.exerciseTimerLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (exTimerRunning) LoggerYellow else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "%d:%02d".format(exTimerSec / 60, exTimerSec % 60),
                        style = MonoNumericStyle.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 34.sp,
                            letterSpacing = (-0.6).sp,
                            fontWeight = FontWeight.Bold,
                            color = if (exTimerRunning) LoggerYellow else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("exercise_timer_display")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { exTimerRunning = !exTimerRunning }
                                .testTag("exercise_timer_toggle"),
                            shape = RoundedCornerShape(10.dp),
                            color = toggleBg,
                            border = BorderStroke(1.dp, if (exTimerRunning) LoggerYellowBorder else LoggerYellow)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (exTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (exTimerRunning) strings.pauseTimerCta else strings.startTimerCta,
                                    tint = toggleInk,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (exTimerRunning) strings.pauseTimerCta.uppercase() else strings.startTimerCta,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp
                                    ),
                                    color = toggleInk
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    exTimerRunning = false
                                    exTimerSec = 0
                                }
                                .testTag("exercise_timer_reset"),
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.glass3,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = strings.retry,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = canApplyTime) {
                                    exTimerRunning = false
                                    val recorded = exTimerSec.coerceAtLeast(1)
                                    val targetSet = block.sets.firstOrNull { !it.completed } ?: block.sets.lastOrNull()
                                    if (targetSet != null) {
                                        onHaptic()
                                        onUpdateSet(targetSet.id) {
                                            it.copy(
                                                mode = "time",
                                                durationInput = recorded.toString(),
                                                durationSeconds = recorded,
                                                completed = true
                                            )
                                        }
                                    }
                                    exTimerSec = 0
                                }
                                .testTag("exercise_timer_apply"),
                            shape = RoundedCornerShape(10.dp),
                            color = applyBg,
                            border = BorderStroke(1.dp, if (canApplyTime) LoggerGreen else tokens.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = strings.confirm,
                                    tint = applyInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onAddSet,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, tokens.borderStrong),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("add_set_button")
            ) {
                Text(
                    text = strings.addSetShort,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            IconButton(
                onClick = onRemoveExercise,
                modifier = Modifier.testTag("delete_exercise_button")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            val isFav = exercise?.isFavorite == true
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("favorite_exercise_button")
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = strings.favorites,
                    tint = if (isFav) LoggerYellow else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = onSaveWorkout,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("block_save_workout_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = strings.saveShort,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        val isResting = restTimer.isVisible
        // Jerarquía de color: el descanso usa el acento primario (verde), no
        // amarillo. El amarillo queda para avisos puntuales (PR, fallo muscular).
        val restPanelBorder by animateColorAsState(
            targetValue = if (isResting) tokens.accentBorder else tokens.border,
            animationSpec = motionTween(220, reducedMotion),
            label = "rest_panel_border"
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = tokens.glass1,
            border = BorderStroke(1.dp, restPanelBorder),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(motionTween(240, reducedMotion))
        ) {
            AnimatedContent(
                targetState = isResting,
                transitionSpec = {
                    (fadeIn(motionTween(220, reducedMotion)) + expandVertically(motionTween(240, reducedMotion), expandFrom = Alignment.Top))
                        .togetherWith(fadeOut(motionTween(160, reducedMotion)) + shrinkVertically(motionTween(200, reducedMotion), shrinkTowards = Alignment.Top))
                },
                label = "rest_panel_state"
            ) { activeCountdown ->
                if (!activeCountdown) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .testTag("rest_panel_idle"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.restPanelTitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.9.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val autoOn = prefs.restAutoStart
                            val autoBg by animateColorAsState(
                                targetValue = if (autoOn) tokens.accentSoft else tokens.glass3,
                                animationSpec = motionTween(180, reducedMotion),
                                label = "rest_auto_bg"
                            )
                            val autoInk by animateColorAsState(
                                targetValue = if (autoOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = motionTween(180, reducedMotion),
                                label = "rest_auto_ink"
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSetRestAutoStart(!autoOn) }
                                    .testTag("rest_auto_toggle"),
                                shape = RoundedCornerShape(8.dp),
                                color = autoBg,
                                border = BorderStroke(1.dp, if (autoOn) tokens.accentBorder else tokens.border)
                            ) {
                                Text(
                                    text = if (autoOn) strings.autoOnLabel else strings.autoOffLabel,
                                    style = MonoNumericStyle.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = autoInk
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            restPresets.forEach { presetSec ->
                                val isSelected = selectedRestSec == presetSec
                                val pBg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else tokens.glass2,
                                    animationSpec = motionTween(160, reducedMotion),
                                    label = "idle_preset_bg_$presetSec"
                                )
                                val pInk by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = motionTween(160, reducedMotion),
                                    label = "idle_preset_ink_$presetSec"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(pBg)
                                        .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else tokens.border, RoundedCornerShape(8.dp))
                                        .clickable {
                                            selectedRestSec = presetSec
                                            onSetRestTimerSeconds(presetSec)
                                        }
                                        .testTag("rest_preset_$presetSec"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${presetSec}s",
                                        style = MonoNumericStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = pInk
                                        )
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedRestSec = (selectedRestSec - 15).coerceIn(15, 600)
                                    }
                                    .testTag("rest_idle_minus"),
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.glass2,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Remove,
                                        contentDescription = "${strings.adjustLabel} -15s",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onStartBlockRest(selectedRestSec) }
                                    .testTag("block_rest_timer_btn"),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = strings.blockRestAction,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${selectedRestSec}s",
                                        style = MonoNumericStyle.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedRestSec = (selectedRestSec + 15).coerceIn(15, 600)
                                    }
                                    .testTag("rest_idle_plus"),
                                shape = RoundedCornerShape(10.dp),
                                color = tokens.glass2,
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "${strings.adjustLabel} +15s",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    ActiveRestPanel(
                        restTimer = restTimer,
                        onToggleRestTimerPause = onToggleRestTimerPause,
                        onAdjustRestTimer = onAdjustRestTimer,
                        onSwitchRestTimerPreset = onSwitchRestTimerPreset,
                        onDismissRestTimer = onDismissRestTimer,
                        onPresetSelected = { selectedRestSec = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveRestPanel(
    restTimer: RestTimerState,
    onToggleRestTimerPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSwitchRestTimerPreset: (Int) -> Unit,
    onDismissRestTimer: () -> Unit,
    onPresetSelected: (Int) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val reducedMotion = LocalReducedMotion.current
    val restPresets = remember { listOf(60, 90, 120, 180) }
    val mm = restTimer.remainingSeconds / 60
    val ss = restTimer.remainingSeconds % 60
    val countdownFormatted = String.format(Locale.US, "%02d:%02d", mm, ss)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .testTag("rest_panel_active"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = strings.restRemainingTitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp
            ),
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = countdownFormatted,
            style = MonoNumericStyle.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 36.sp,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier.testTag("rest_countdown_text")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            restPresets.forEach { presetSec ->
                val isActivePreset = restTimer.totalSeconds == presetSec
                val pBg by animateColorAsState(
                    targetValue = if (isActivePreset) MaterialTheme.colorScheme.primary else tokens.glass2,
                    animationSpec = motionTween(160, reducedMotion),
                    label = "live_preset_bg_$presetSec"
                )
                val pInk by animateColorAsState(
                    targetValue = if (isActivePreset) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = motionTween(160, reducedMotion),
                    label = "live_preset_ink_$presetSec"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(pBg)
                        .border(1.dp, if (isActivePreset) MaterialTheme.colorScheme.primary else tokens.border, RoundedCornerShape(8.dp))
                        .clickable {
                            onPresetSelected(presetSec)
                            onSwitchRestTimerPreset(presetSec)
                        }
                        .testTag("rest_live_preset_$presetSec"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${presetSec}s",
                        style = MonoNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = pInk
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleRestTimerPause() }
                    .testTag("rest_pause_resume_btn"),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (restTimer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (restTimer.isRunning) strings.pauseTimerCta else strings.resumeTimerCta,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onDismissRestTimer() }
                    .testTag("rest_skip_btn"),
                shape = RoundedCornerShape(10.dp),
                color = tokens.glass2,
                border = BorderStroke(1.dp, tokens.borderStrong)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.skipRestCta,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAdjustRestTimer(-15) }
                    .testTag("rest_live_minus"),
                shape = RoundedCornerShape(8.dp),
                color = tokens.glass2,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Remove,
                        contentDescription = "${strings.adjustLabel} -15s",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = strings.adjustLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onAdjustRestTimer(15) }
                    .testTag("rest_live_plus"),
                shape = RoundedCornerShape(8.dp),
                color = tokens.glass2,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "${strings.adjustLabel} +15s",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Resumen compacto de una serie ya confirmada: estado completado sutil (no
 * tarjeta verde saturada), un toque para corregirla y × para eliminarla.
 */
@Composable
private fun CompactCompletedSetRow(
    index: Int,
    set: DraftSet,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val detail = if (set.isTimeMode) {
        val dur = set.durationInput.toIntOrNull() ?: set.durationSeconds ?: 0
        if (dur > 0) "${dur}s" else "—"
    } else {
        val w = set.weightInput.ifBlank { "0" }
        val r = set.repsInput.ifBlank { "0" }
        "$w × $r"
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tokens.glass1,
        border = BorderStroke(1.dp, LoggerGreen.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("compact_set_$index")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onEdit)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = strings.setCompletedFormat(index),
                tint = LoggerGreen,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (set.isWarmup) "W" else "$index",
                style = MonoNumericStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.width(22.dp)
            )
            Text(
                text = detail,
                style = MonoNumericStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onEdit,
                modifier = Modifier.size(40.dp).testTag("edit_compact_set_$index")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = strings.editSetAction,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(40.dp).testTag("remove_compact_set_$index")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AstryxSetCard(
    index: Int,
    set: DraftSet,
    prevSet: DraftSet? = null,
    reducedMotion: Boolean,
    onUpdate: ((DraftSet) -> DraftSet) -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current

    var wasCompleted by remember(set.id) { mutableStateOf(set.completed) }
    var confirmFlash by remember(set.id) { mutableStateOf(false) }
    var confirmPulse by remember(set.id) { mutableStateOf(false) }

    LaunchedEffect(set.completed) {
        if (!wasCompleted && set.completed) {
            confirmFlash = true
            confirmPulse = true
            if (!reducedMotion) {
                delay(180L)
                confirmPulse = false
                delay(720L)
            }
            confirmFlash = false
            confirmPulse = false
        } else if (!set.completed) {
            confirmFlash = false
            confirmPulse = false
        }
        wasCompleted = set.completed
    }

    val cardBg by animateColorAsState(
        targetValue = if (set.completed) LoggerGreenSoft else tokens.glass1,
        animationSpec = motionTween(220, reducedMotion),
        label = "set_card_bg_${set.id}"
    )
    val cardBorder by animateColorAsState(
        targetValue = when {
            confirmFlash -> LoggerGreen
            set.completed -> LoggerGreen.copy(alpha = 0.45f)
            else -> tokens.border
        },
        animationSpec = motionTween(280, reducedMotion),
        label = "set_card_border_${set.id}"
    )
    val checkBg by animateColorAsState(
        targetValue = if (set.completed) LoggerGreen else tokens.glass3,
        animationSpec = motionTween(200, reducedMotion),
        label = "set_check_bg_${set.id}"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (set.completed) LoggerGreen else tokens.border,
        animationSpec = motionTween(200, reducedMotion),
        label = "set_check_border_${set.id}"
    )
    val checkInk by animateColorAsState(
        targetValue = if (set.completed) LoggerYellowInk else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = motionTween(200, reducedMotion),
        label = "set_check_ink_${set.id}"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (confirmPulse) 1.15f else 1f,
        animationSpec = motionSpring(reducedMotion),
        label = "set_check_scale_${set.id}"
    )

    val badgeText = when {
        set.isWarmup -> "W"
        set.setType == SetType.BILBO -> "B"
        set.setType == SetType.DROPSET -> "D"
        set.setType == SetType.AMRAP -> "A"
        set.setType == SetType.REST_PAUSE -> "R"
        else -> "$index"
    }
    val badgeColor = when {
        set.isWarmup -> tokens.warning
        set.setType != SetType.NORMAL -> LoggerYellow
        else -> MaterialTheme.colorScheme.onSurface
    }
    // Calentamiento y tipos especiales (B/D/A/R) se rellenan con degradado y
    // brillo; el índice normal se mantiene plano para no competir con el dato.
    val badgeActive = set.isWarmup || set.setType != SetType.NORMAL
    val badgeInk = if (badgeActive) LoggerYellowInk else badgeColor

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(if (confirmFlash) 2.dp else 1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("set_card_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Badge plano: relleno de color solo cuando la serie es especial
                // (calentamiento/tipo); número grande centrado, sin sombras.
                val badgeShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                        .clip(badgeShape)
                        .background(if (badgeActive) badgeColor else tokens.glass3)
                        .border(
                            1.dp,
                            if (badgeActive) badgeColor else badgeColor.copy(alpha = 0.45f),
                            badgeShape
                        )
                        .clickable {
                            onUpdate { cur ->
                                when {
                                    !cur.isWarmup && cur.setType == SetType.NORMAL -> cur.copy(isWarmup = true)
                                    cur.isWarmup -> cur.copy(isWarmup = false, setType = SetType.BILBO)
                                    cur.setType == SetType.BILBO -> cur.copy(setType = SetType.DROPSET)
                                    cur.setType == SetType.DROPSET -> cur.copy(setType = SetType.AMRAP)
                                    cur.setType == SetType.AMRAP -> cur.copy(setType = SetType.REST_PAUSE)
                                    else -> cur.copy(isWarmup = false, setType = SetType.NORMAL)
                                }
                            }
                        }
                        .testTag("set_badge_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = MonoNumericStyle.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeInk
                        )
                    )
                }

                AstryxNumericCell(
                    value = set.weightInput,
                    onValueChange = { v -> onUpdate { it.copy(weightInput = UnitConverter.sanitizeDecimalInput(v)) } },
                    placeholder = prevSet?.weightInput?.ifBlank { "0" } ?: "0",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1.05f),
                    testTag = "weight_input_$index"
                )

                if (set.isTimeMode) {
                    AstryxNumericCell(
                        value = set.durationInput,
                        onValueChange = { v -> onUpdate { it.copy(durationInput = v.filter { c -> c.isDigit() }) } },
                        placeholder = prevSet?.durationInput?.ifBlank { "s" } ?: "s",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.95f),
                        testTag = "duration_input_$index"
                    )
                } else {
                    AstryxNumericCell(
                        value = set.repsInput,
                        onValueChange = { v -> onUpdate { it.copy(repsInput = v.filter { c -> c.isDigit() }) } },
                        placeholder = prevSet?.repsInput?.ifBlank { "0" } ?: "0",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(0.95f),
                        testTag = "reps_input_$index"
                    )
                }

                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .minimumInteractiveComponentSize()
                        .scale(checkScale)
                        .clip(RoundedCornerShape(9.dp))
                        .background(checkBg)
                        .border(1.dp, checkBorder, RoundedCornerShape(9.dp))
                        .clickable { onToggle() }
                        .testTag("complete_set_button_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = strings.confirm,
                        tint = checkInk,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRemove() }
                        .testTag("remove_set_button_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = strings.delete,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.rirLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AstryxNumericCell(
                    value = set.rirInput,
                    onValueChange = { v -> onUpdate { it.copy(rirInput = v) } },
                    placeholder = "-",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.width(68.dp),
                    testTag = "rir_input_$index"
                )
                AnimatedVisibility(
                    visible = set.isPr,
                    enter = expandHorizontally(motionTween(180, reducedMotion)) + fadeIn(motionTween(180, reducedMotion)),
                    exit = shrinkHorizontally(motionTween(160, reducedMotion)) + fadeOut(motionTween(140, reducedMotion))
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(LoggerYellow)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("pr_badge_$index"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PR",
                            style = MonoNumericStyle.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = LoggerYellowInk
                            )
                        )
                    }
                }
            }

            Text(
                text = strings.rpeLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val rpeOptions = listOf("5", "6", "7", "8", "9", "10", "F")
                rpeOptions.forEach { opt ->
                    val isSelected = set.rpeInput.equals(opt, ignoreCase = true)
                    val isFailure = opt == "F"
                    val rpeBg by animateColorAsState(
                        targetValue = when {
                            isSelected && isFailure -> LoggerFailureRed
                            isSelected -> LoggerYellow
                            else -> tokens.glass2
                        },
                        animationSpec = motionTween(160, reducedMotion),
                        label = "rpe_bg_${set.id}_$opt"
                    )
                    val rpeBorder by animateColorAsState(
                        targetValue = when {
                            isSelected && isFailure -> LoggerFailureRed
                            isSelected -> LoggerYellow
                            else -> tokens.border
                        },
                        animationSpec = motionTween(160, reducedMotion),
                        label = "rpe_border_${set.id}_$opt"
                    )
                    val rpeInk by animateColorAsState(
                        targetValue = when {
                            isSelected && isFailure -> LoggerYellowInk
                            isSelected -> LoggerYellowInk
                            isFailure -> LoggerFailureRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = motionTween(160, reducedMotion),
                        label = "rpe_ink_${set.id}_$opt"
                    )
                    // Chips planos que ocupan todo el ancho con peso uniforme:
                    // número grande centrado, sin sombras ni brillos.
                    val rpeShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(rpeShape)
                            .background(rpeBg)
                            .border(1.dp, rpeBorder, rpeShape)
                            .clickable {
                                val nextRpe = if (isSelected) "" else opt
                                onUpdate { it.copy(rpeInput = nextRpe) }
                            }
                            .testTag("rpe_chip_${index}_$opt"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isFailure) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = strings.failureRpeDesc,
                                tint = rpeInk,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = opt,
                                style = MonoNumericStyle.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = rpeInk
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutDetailSheetContent(
    workout: WorkoutEntity,
    sets: List<WorkoutSetEntity>,
    exById: Map<String, ExerciseEntity>,
    prefs: UserPreferences,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val grouped = remember(sets) { sets.groupBy { it.exerciseId } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(workout.title, style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${DateUtil.formatDisplayDate(workout.dateIso, prefs.language)} · ${workout.durationMinutes} ${strings.minShort} · ${UnitConverter.formatVolume(workout.totalVolumeKg, prefs.weightUnit)}",
                    style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_workout_detail_button")) {
                Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = tokens.hairline)

        if (grouped.isEmpty()) {
            Text(strings.noPriorSession, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                grouped.forEach { (exId, exSets) ->
                    item(key = exId) {
                        StudioCard(tier = GlassTier.T2, contentPadding = 12.dp) {
                            Text(
                                exById[exId]?.displayName(prefs.language) ?: exId,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            exSets.forEachIndexed { idx, s ->
                                val isTimed = (s.durationSeconds ?: 0) > 0 && s.reps == 0
                                val e1rm = if (!isTimed && s.estimatedOneRmKg > 0) s.estimatedOneRmKg
                                    else if (!isTimed && s.reps > 0) OneRmCalculator.epley(s.weightKg, s.reps)
                                    else 0.0
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (isTimed) {
                                            "${if (s.isWarmup) "W" else "${idx + 1}."}  ${UnitConverter.formatWeight(s.weightKg, prefs.weightUnit)} · ${s.durationSeconds}s"
                                        } else {
                                            "${if (s.isWarmup) "W" else "${idx + 1}."}  ${UnitConverter.formatWeight(s.weightKg, prefs.weightUnit)} × ${s.reps}"
                                        },
                                        style = MonoNumericStyle.copy(fontSize = 13.sp)
                                    )
                                    Text(
                                        text = if (isTimed) (if (prefs.language == AppLanguage.ES) "Tiempo" else "Timed")
                                        else "${strings.oneRmShort} ${UnitConverter.formatWeight(e1rm, prefs.weightUnit)}",
                                        style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun ExercisePickerSheetContent(
    exercises: List<ExerciseEntity>,
    language: AppLanguage,
    multiSelectEnabled: Boolean = false,
    onPick: (String) -> Unit,
    onPickMultiple: ((List<String>) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val es = language == AppLanguage.ES
    var query by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var selectedEquipment by remember { mutableStateOf<EquipmentType?>(null) }
    var quickMode by remember { mutableIntStateOf(0) } // 0 = All, 1 = Favorites, 2 = Recent
    val selectedIds = remember { mutableStateListOf<String>() }

    val exById = remember(exercises) { exercises.associateBy { it.id } }
    val searchItems = remember(exercises) {
        exercises.map { ex ->
            ExerciseSearchEngine.SearchItem(
                id = ex.id,
                nameEs = ex.nameEs,
                nameEn = ex.nameEn,
                muscleGroup = ex.muscleGroup,
                equipment = ex.equipment,
                isFavorite = ex.isFavorite,
                usageCount = ex.usageCount
            )
        }
    }

    val filtered = remember(searchItems, query, selectedMuscle, selectedEquipment, quickMode) {
        ExerciseSearchEngine.filterAndRank(
            items = searchItems,
            query = query,
            muscleFilter = selectedMuscle?.key,
            equipmentFilter = selectedEquipment?.key,
            favoritesOnly = quickMode == 1,
            recentOnly = quickMode == 2
        ).mapNotNull { exById[it.id] }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(580.dp)
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(strings.selectExercise, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (es) "${filtered.size} ejercicios · búsqueda inteligente ES/EN"
                    else "${filtered.size} exercises · smart ES/EN search",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.mutedText
                )
            }
            if (multiSelectEnabled && selectedIds.isNotEmpty()) {
                TextButton(onClick = { selectedIds.clear() }) {
                    Text(if (es) "Limpiar (${selectedIds.size})" else "Clear (${selectedIds.size})")
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(if (es) "Ej: press banca, sentadilla, polea..." else "Try: bench, squat, cable...")
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = strings.clearSearchCd, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = tokens.borderStrong,
                focusedContainerColor = tokens.glass1,
                unfocusedContainerColor = tokens.glass1
            ),
            modifier = Modifier.fillMaxWidth().testTag("picker_search_input")
        )
        Spacer(Modifier.height(8.dp))

        // Quick tabs: All / Favorites / Recent
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AstryxPillChip(
                label = strings.all,
                selected = quickMode == 0,
                onClick = { quickMode = 0 }
            )
            AstryxPillChip(
                label = if (es) "Favoritos" else "Favorites",
                selected = quickMode == 1,
                onClick = { quickMode = if (quickMode == 1) 0 else 1 }
            )
            AstryxPillChip(
                label = if (es) "Recientes" else "Recent",
                selected = quickMode == 2,
                onClick = { quickMode = if (quickMode == 2) 0 else 2 }
            )
        }
        Spacer(Modifier.height(6.dp))

        // Muscle group chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MuscleGroup.entries.forEach { mg ->
                AstryxPillChip(
                    label = strings.muscleName(mg),
                    selected = selectedMuscle == mg,
                    onClick = { selectedMuscle = if (selectedMuscle == mg) null else mg }
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        // Equipment chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EquipmentType.entries.forEach { eq ->
                AstryxPillChip(
                    label = strings.equipmentName(eq),
                    selected = selectedEquipment == eq,
                    onClick = { selectedEquipment = if (selectedEquipment == eq) null else eq }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyStatePanel(
                    icon = Icons.Default.Search,
                    title = if (es) "Sin resultados" else "No matches",
                    body = if (es) "Prueba con otro término o limpia los filtros." else "Try another keyword or clear filters.",
                    action = {
                        TextButton(onClick = {
                            query = ""
                            selectedMuscle = null
                            selectedEquipment = null
                            quickMode = 0
                        }) {
                            Text(if (es) "Limpiar filtros" else "Reset filters")
                        }
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.id }) { ex ->
                    val selIdx = selectedIds.indexOf(ex.id)
                    val isSelected = selIdx >= 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) tokens.accentSoft else tokens.glass2,
                        border = BorderStroke(
                            width = if (isSelected) 1.4.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (multiSelectEnabled && onPickMultiple != null) {
                                    if (isSelected) selectedIds.remove(ex.id) else selectedIds.add(ex.id)
                                } else {
                                    onPick(ex.id)
                                }
                            }
                            .testTag("pick_exercise_${ex.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MuscleEmblemBadge(muscleGroup = MuscleGroup.fromKey(ex.muscleGroup), size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        ex.displayName(language),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ex.isFavorite) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = strings.favorites,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    // Los ejercicios propios van marcados también al
                                    // añadir a rutina/sesión, no solo en Biblioteca.
                                    (if (!ex.isPublic) "${strings.customBadge} · " else "") +
                                        "${strings.muscleName(MuscleGroup.fromKey(ex.muscleGroup))} · ${strings.equipmentName(EquipmentType.fromKey(ex.equipment))}" +
                                        if (ex.usageCount > 0) " · ${ex.usageCount}×" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (multiSelectEnabled && isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${selIdx + 1}",
                                        style = MonoNumericStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            } else {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = strings.add,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (multiSelectEnabled && onPickMultiple != null && selectedIds.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { onPickMultiple(selectedIds.toList()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(bottom = 4.dp)
                    .testTag("confirm_multi_exercises_button")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (es) "Añadir ${selectedIds.size} ejercicio${if (selectedIds.size > 1) "s" else ""}"
                    else "Add ${selectedIds.size} exercise${if (selectedIds.size > 1) "s" else ""}",
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun WeeklyBodyWeightCheckInCard(
    currentWeightKg: Double?,
    lastDateIso: String?,
    prefs: UserPreferences,
    onSaveKg: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    val es = prefs.language == AppLanguage.ES
    val unit = prefs.weightUnit
    var weightInput by remember(currentWeightKg, unit) {
        val initial = currentWeightKg?.let {
            val converted = UnitConverter.kgToDisplay(it, unit)
            if (converted % 1.0 == 0.0) converted.toInt().toString()
            else String.format(Locale.US, "%.1f", converted)
        } ?: ""
        mutableStateOf(initial)
    }
    var showError by remember { mutableStateOf(false) }

    val parsedDisplay = UnitConverter.parseDecimalInput(weightInput)
    val parsedKg = parsedDisplay?.let { UnitConverter.displayToKg(it, unit) }
    val isValidKg = parsedKg != null && parsedKg in 20.0..350.0

    StudioCard(
        tier = GlassTier.T2,
        borderColor = tokens.accentBorder,
        contentPadding = 14.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tokens.accentSoft)
                        .border(1.dp, tokens.accentBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MonitorWeight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (es) "Revisión semanal de peso" else "Weekly body weight check-in",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (es) "Se usa para ejercicios con peso corporal y lastre."
                        else "Used for bodyweight and weighted-ballast exercises.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (currentWeightKg != null && !lastDateIso.isNullOrBlank()) {
                Text(
                    text = if (es) {
                        "Último registro: ${UnitConverter.formatWeight(currentWeightKg, unit)} · ${DateUtil.formatDisplayDate(lastDateIso, prefs.language)}"
                    } else {
                        "Last logged: ${UnitConverter.formatWeight(currentWeightKg, unit)} · ${DateUtil.formatDisplayDate(lastDateIso, prefs.language)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.mutedText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = weightInput,
                    onValueChange = {
                        weightInput = it
                        showError = false
                    },
                    singleLine = true,
                    isError = showError,
                    label = {
                        Text(if (es) "Peso actual (${unit.symbol})" else "Current weight (${unit.symbol})")
                    },
                    placeholder = { Text(if (unit.symbol == "kg") "75.0" else "165.0") },
                    suffix = { Text(unit.symbol, color = tokens.mutedText) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = tokens.borderStrong
                    ),
                    supportingText = if (showError) {
                        {
                            Text(
                                text = if (es) "Introduce un peso válido." else "Enter a valid weight.",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    } else null,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weekly_weight_input")
                )

                Button(
                    onClick = {
                        if (isValidKg && parsedKg != null) {
                            onSaveKg(parsedKg)
                        } else {
                            showError = true
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .height(48.dp)
                        .testTag("weekly_weight_save_button")
                ) {
                    Text(
                        text = if (es) "Guardar" else "Save",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("weekly_weight_dismiss_button")
                ) {
                    Text(
                        text = if (es) "Más tarde" else "Later",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}



