package com.franvi.gymlog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.AppStrings
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.EmptyStatePanel
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.MetricBentoTile
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.SectionTitle
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

/**
 * HistoryScreen — full log of completed workouts, grouped by month.
 *
 * Each entry expands to show every exercise and set performed (reps, time,
 * 1RM), and can be searched by exercise name or deleted, mirroring the
 * exercise history available in previous GymLog versions.
 */
@Composable
fun HistoryScreen(
    prefs: UserPreferences,
    exercises: List<ExerciseEntity>,
    workouts: List<WorkoutEntity>,
    workoutSets: List<WorkoutSetEntity>,
    onOpenDrawer: () -> Unit,
    onDeleteWorkout: (String) -> Unit,
    contentBottomPadding: Dp = 24.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val exById = remember(exercises) { exercises.associateBy { it.id } }

    var query by remember { mutableStateOf("") }
    var expandedWorkoutId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<WorkoutEntity?>(null) }

    val completedWorkouts = remember(workouts) {
        workouts.filter { it.status == "completed" }.sortedByDescending { it.startedAtMs }
    }
    val setsByWorkout = remember(workoutSets) { workoutSets.groupBy { it.workoutId } }

    val filteredWorkouts = remember(completedWorkouts, query, setsByWorkout, exById, prefs.language) {
        val q = query.trim()
        if (q.isEmpty()) completedWorkouts
        else completedWorkouts.filter { w ->
            (setsByWorkout[w.id] ?: emptyList()).any { s ->
                val name = exById[s.exerciseId]?.displayName(prefs.language) ?: s.exerciseId
                name.contains(q, ignoreCase = true)
            }
        }
    }

    val monthGroups = remember(filteredWorkouts) {
        filteredWorkouts.groupBy { it.dateIso.take(7) }.entries.sortedByDescending { it.key }
    }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("history_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "history_header") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("history_drawer_btn")) {
                        Icon(Icons.Default.Menu, contentDescription = strings.menuCd)
                    }
                    Column {
                        Text(strings.historyTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            strings.historySubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (completedWorkouts.isNotEmpty()) {
                item(key = "history_summary") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricBentoTile(
                            label = strings.historyTrainingsLabel,
                            value = "${filteredWorkouts.size}",
                            icon = Icons.Default.History,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBentoTile(
                            label = strings.historyVolumeLabel,
                            value = UnitConverter.formatVolume(filteredWorkouts.sumOf { it.totalVolumeKg }, prefs.weightUnit),
                            accent = tokens.prAccent,
                            icon = Icons.Default.TrendingUp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "history_search") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.historySearchHint) },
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
                            unfocusedBorderColor = tokens.borderStrong,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("history_search_field")
                    )
                }
            }

            when {
                completedWorkouts.isEmpty() -> item(key = "history_empty") {
                    EmptyStatePanel(
                        icon = Icons.Default.History,
                        title = strings.historyEmptyTitle,
                        body = strings.historyEmptyBody
                    )
                }

                filteredWorkouts.isEmpty() -> item(key = "history_no_results") {
                    EmptyStatePanel(
                        icon = Icons.Default.Search,
                        title = strings.noResultsTitle,
                        body = strings.historyNoResultsBody,
                        action = {
                            OutlinedButton(
                                onClick = { query = "" },
                                modifier = Modifier.height(48.dp).testTag("history_clear_search_btn")
                            ) {
                                Text(strings.clearSearchAction)
                            }
                        }
                    )
                }

                else -> monthGroups.forEach { (monthKey, monthWorkouts) ->
                    item(key = "history_month_$monthKey") {
                        SectionTitle(title = DateUtil.formatMonthYear("$monthKey-01", prefs.language))
                    }
                    items(monthWorkouts, key = { "history_workout_${it.id}" }) { workout ->
                        HistoryWorkoutCard(
                            workout = workout,
                            sets = setsByWorkout[workout.id] ?: emptyList(),
                            exById = exById,
                            prefs = prefs,
                            strings = strings,
                            expanded = expandedWorkoutId == workout.id,
                            onToggleExpand = {
                                expandedWorkoutId = if (expandedWorkoutId == workout.id) null else workout.id
                            },
                            onDelete = { pendingDelete = workout }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { w ->
        ConfirmDialog(
            title = strings.historyDeleteTitle,
            body = strings.deleteWorkoutConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = {
                pendingDelete = null
                onDeleteWorkout(w.id)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun HistoryWorkoutCard(
    workout: WorkoutEntity,
    sets: List<WorkoutSetEntity>,
    exById: Map<String, ExerciseEntity>,
    prefs: UserPreferences,
    strings: AppStrings,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalGymLogColors.current
    val exerciseCount = remember(sets) { sets.map { it.exerciseId }.distinct().size }
    val groupedSets = remember(sets) { sets.groupBy { it.exerciseId } }
    val title = workout.title.ifBlank { strings.freeWorkoutLabel }

    /**
     * Duración de la fila.
     *
     * Por encima de dos horas se pasa a horas y minutos: una sesión abandonada
     * con el cronómetro puesto salía como «566 min», que se lee como un dato
     * roto cuando el número es correcto.
     */
    fun durationLabel(minutes: Int, language: AppLanguage): String =
        if (minutes >= 120) DateUtil.formatMinutesAsHours(minutes, language)
        else "$minutes ${strings.minShort}"

    StudioCard(
        tier = GlassTier.T1,
        contentPadding = 12.dp,
        modifier = Modifier.testTag("history_workout_${workout.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { onToggleExpand() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PillBadge(
                        text = DateUtil.formatDisplayDate(workout.dateIso, prefs.language),
                        containerColor = tokens.accentSoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    // Una sesión sin series guardadas no puede mostrar volumen ni
                    // recuentos: el dato almacenado puede sobrevivir a la pérdida
                    // de las series (pulls incompletos) y se leía incoherente
                    // («no guardó series» + 3.7k kg). setsCount/exercisesCount ya
                    // incluyen el número.
                    text = buildString {
                        append(durationLabel(workout.durationMinutes, prefs.language))
                        if (sets.isNotEmpty()) {
                            append(" · ")
                            append(UnitConverter.formatVolume(workout.totalVolumeKg, prefs.weightUnit))
                            append(" · ")
                            append(strings.setsCount(workout.completedSets))
                            append(" · ")
                            append(strings.exercisesCount(exerciseCount))
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) strings.historyCollapseCd else strings.historyExpandCd,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
            Spacer(Modifier.height(10.dp))
            if (groupedSets.isEmpty()) {
                Text(
                    strings.historyNoSetsBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("history_workout_sets_${workout.id}")) {
                    groupedSets.forEach { (exId, exSets) ->
                        Column {
                            Text(
                                text = exById[exId]?.displayName(prefs.language) ?: exId,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            exSets.forEachIndexed { idx, s ->
                                val isTimed = (s.durationSeconds ?: 0) > 0 && s.reps == 0
                                val e1rm = if (!isTimed && s.reps > 0) OneRmCalculator.epley(s.weightKg, s.reps) else 0.0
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
                                    if (!isTimed && e1rm > 0) {
                                        Text(
                                            text = "${strings.oneRmShort} ${UnitConverter.formatWeight(e1rm, prefs.weightUnit)}",
                                            style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.height(48.dp).testTag("history_delete_${workout.id}")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.delete, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}