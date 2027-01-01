package com.franvi.gymlog.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.domain.BilboDecision
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.ProgressionCalculator
import com.franvi.gymlog.domain.ProjectionTrend
import com.franvi.gymlog.domain.RepBand
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxPillChip
import com.franvi.gymlog.ui.components.BilboCycleCard
import com.franvi.gymlog.ui.components.EmptyStatePanel
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.MetricBentoTile
import com.franvi.gymlog.ui.components.MuscleDistributionBars
import com.franvi.gymlog.ui.components.OneRmProgressionChart
import com.franvi.gymlog.ui.components.PageHeader
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.SectionTitle
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.components.WeeklyVolumeBarChart
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

@Composable
fun StatsScreen(
    prefs: UserPreferences,
    workouts: List<WorkoutEntity>,
    workoutSets: List<WorkoutSetEntity>,
    exercises: List<ExerciseEntity>,
    personalRecords: List<PersonalRecordEntity>,
    bilboCycles: List<BilboCycleEntity>,
    contentBottomPadding: Dp = 96.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var selectedBand by remember { mutableStateOf<String?>(null) }

    val exById = remember(exercises) { exercises.associateBy { it.id } }
    val workoutDateById = remember(workouts) { workouts.associate { it.id to it.dateIso } }

    val loggedExerciseIds = remember(workoutSets) {
        workoutSets.filter { !it.isWarmup && it.weightKg > 0 && it.reps > 0 }
            .map { it.exerciseId }
            .distinct()
    }
    var selectedProgExId by remember(loggedExerciseIds) { mutableStateOf(loggedExerciseIds.firstOrNull()) }

    val progressionSeries = remember(selectedProgExId, workoutSets, workoutDateById) {
        val target = selectedProgExId ?: return@remember emptyList()
        workoutSets.filter { it.exerciseId == target && !it.isWarmup && it.weightKg > 0 && it.reps > 0 }
            .groupBy { workoutDateById[it.workoutId] ?: "" }
            .filterKeys { it.isNotBlank() }
            .toSortedMap()
            .map { (date, sets) ->
                val peak = sets.maxOf {
                    if (it.estimatedOneRmKg > 0) it.estimatedOneRmKg else OneRmCalculator.epley(it.weightKg, it.reps)
                }
                date.takeLast(5) to peak
            }
    }

    val weekDates = remember { DateUtil.currentWeekDates() }
    val weekVolumesKg = remember(workouts, weekDates) {
        val byDate = workouts.groupBy { it.dateIso }.mapValues { (_, list) -> list.sumOf { it.totalVolumeKg } }
        weekDates.map { byDate[it] ?: 0.0 }
    }
    val weeklyTotalKg = remember(weekVolumesKg) { weekVolumesKg.sum() }

    val (currentStreak, bestStreak) = remember(workouts) {
        ProgressionCalculator.calculateStreaks(workouts.map { it.dateIso })
    }

    val projection = remember(workouts) {
        val byWeek = workouts.groupBy { DateUtil.weekIndexKey(it.dateIso) }
            .toSortedMap()
            .values
            .map { list -> list.sumOf { it.totalVolumeKg } }
        ProgressionCalculator.projectNextWeek(byWeek)
    }

    val muscleDist = remember(workoutSets, exById, prefs.language) {
        workoutSets.filter { !it.isWarmup }
            .mapNotNull { exById[it.exerciseId]?.muscleGroup }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { strings.muscleName(MuscleGroup.fromKey(it.key)) to it.value }
    }

    val recommendations = remember(workoutSets, exById, prefs.language, prefs.bilboIncrementKg) {
        workoutSets.filter { !it.isWarmup && (it.rpe != null || it.rir != null) }
            .groupBy { it.exerciseId }
            .mapNotNull { (exId, list) ->
                val ex = exById[exId] ?: return@mapNotNull null
                val recent = list.takeLast(4)
                val avgRpe = recent.mapNotNull { it.rpe }.takeIf { it.isNotEmpty() }?.average()
                val avgRir = recent.mapNotNull { it.rir }.takeIf { it.isNotEmpty() }?.average()
                val lastW = recent.lastOrNull()?.weightKg ?: return@mapNotNull null
                val (nextW, action) = ProgressionCalculator.suggestNextLoad(lastW, avgRpe, avgRir, prefs.bilboIncrementKg)
                Triple(ex.displayName(prefs.language), nextW, action)
            }
            .take(5)
    }

    val filteredPrs = remember(personalRecords, selectedBand) {
        if (selectedBand == null) personalRecords else personalRecords.filter { it.repBand == selectedBand }
    }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(title = strings.statsTitle, subtitle = strings.statsSubtitle)
            }

            if (workouts.isEmpty() && bilboCycles.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Default.ShowChart,
                        title = strings.statsEmptyTitle,
                        body = strings.statsEmptyBody
                    )
                }
                return@LazyColumn
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBentoTile(
                        label = strings.weeklyVolume,
                        value = UnitConverter.formatVolume(weeklyTotalKg, prefs.weightUnit),
                        subtitle = strings.metricHintVolume,
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.ShowChart,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBentoTile(
                        label = strings.projectedVolume,
                        value = UnitConverter.formatVolume(projection.nextWeekKg, prefs.weightUnit),
                        subtitle = when (projection.trend) {
                            ProjectionTrend.UP -> strings.trendUp
                            ProjectionTrend.FLAT -> strings.trendFlat
                            ProjectionTrend.DOWN -> strings.trendDown
                        },
                        accent = when (projection.trend) {
                            ProjectionTrend.UP -> tokens.success
                            ProjectionTrend.FLAT -> tokens.cardio
                            ProjectionTrend.DOWN -> tokens.warning
                        },
                        icon = if (projection.trend == ProjectionTrend.FLAT) Icons.Default.TrendingFlat else Icons.Default.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricBentoTile(
                        label = strings.currentStreak,
                        value = "$currentStreak ${strings.daysUnit}",
                        subtitle = strings.metricHintStreak,
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.LocalFireDepartment,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBentoTile(
                        label = strings.bestStreak,
                        value = "$bestStreak ${strings.daysUnit}",
                        accent = tokens.cardio,
                        icon = Icons.Default.Whatshot,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (loggedExerciseIds.isNotEmpty()) {
                item {
                    StudioCard(tier = GlassTier.T2) {
                        Text(strings.progressionTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            loggedExerciseIds.take(10).forEach { exId ->
                                val label = exById[exId]?.displayName(prefs.language) ?: exId
                                AstryxPillChip(
                                    label = label,
                                    selected = selectedProgExId == exId,
                                    onClick = { selectedProgExId = exId }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OneRmProgressionChart(
                            valuesKg = progressionSeries.map { it.second },
                            labels = progressionSeries.map { it.first },
                            unit = prefs.weightUnit
                        )
                    }
                }
            }

            if (bilboCycles.isNotEmpty()) {
                item { SectionTitle(title = strings.bilboActiveTitle) }
                items(bilboCycles, key = { "bilbo_${it.exerciseId}" }) { cycle ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = exById[cycle.exerciseId]?.displayName(prefs.language) ?: cycle.exerciseId,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        BilboCycleCard(cycle = cycle, unit = prefs.weightUnit, language = prefs.language)
                    }
                }
            }

            item {
                StudioCard(tier = GlassTier.T2) {
                    Text(strings.volumeGridTitle, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    WeeklyVolumeBarChart(dayLabels = strings.dayShortNames(), valuesKg = weekVolumesKg, unit = prefs.weightUnit)
                }
            }

            if (muscleDist.isNotEmpty()) {
                item {
                    StudioCard(tier = GlassTier.T2) {
                        Text(strings.muscleDistTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        MuscleDistributionBars(entries = muscleDist)
                    }
                }
            }

            item {
                StudioCard(tier = GlassTier.T2) {
                    Text(strings.fatigueTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        strings.metricHintFatigue,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    if (recommendations.isEmpty()) {
                        Text(strings.fatigueEmptyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recommendations.forEach { (name, nextKg, action) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    PillBadge(
                                        text = "${UnitConverter.formatWeight(nextKg, prefs.weightUnit)} · " + when (action) {
                                            "increase" -> strings.increaseShort
                                            "deload" -> strings.deloadShort
                                            else -> strings.bilboDecisionLabel(BilboDecision.HOLD).uppercase()
                                        },
                                        containerColor = when (action) {
                                            "increase" -> tokens.successContainer
                                            "deload" -> tokens.warningContainer
                                            else -> tokens.glass3
                                        },
                                        contentColor = when (action) {
                                            "increase" -> tokens.success
                                            "deload" -> tokens.warning
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionTitle(
                    title = strings.personalRecordsTitle,
                    trailing = {
                        PillBadge(
                            text = "${personalRecords.size} PR",
                            containerColor = tokens.accentSoft,
                            contentColor = MaterialTheme.colorScheme.primary,
                            icon = Icons.Default.EmojiEvents
                        )
                    }
                )
                Text(
                    strings.metricHintOneRm,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AstryxPillChip(label = strings.allRepBands, selected = selectedBand == null, onClick = { selectedBand = null })
                    RepBand.entries.forEach { band ->
                        AstryxPillChip(
                            label = "${band.key} ${strings.repsShort}",
                            selected = selectedBand == band.key,
                            onClick = { selectedBand = if (selectedBand == band.key) null else band.key }
                        )
                    }
                }
            }

            items(filteredPrs, key = { it.id }) { pr ->
                val exName = exById[pr.exerciseId]?.displayName(prefs.language) ?: pr.exerciseId
                val unified1Rm = OneRmCalculator.unified(pr.oneRmKg, pr.recordType, pr.valueNum, pr.weightKg, pr.reps)
                StudioCard(tier = GlassTier.T1, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${UnitConverter.formatWeight(pr.weightKg, prefs.weightUnit)} × ${pr.reps} · ${pr.repBand} ${strings.repsShort}",
                                style = MonoNumericStyle.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    letterSpacing = 0.1.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = UnitConverter.formatWeight(unified1Rm, prefs.weightUnit),
                                style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
                            )
                            Text(strings.oneRmShort, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

