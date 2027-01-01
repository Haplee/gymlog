package com.franvi.gymlog.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.CardioSessionEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.remote.SupabaseContractConstants
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.BlockType
import com.franvi.gymlog.domain.CardioModality
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxPillChip
import com.franvi.gymlog.ui.components.AstryxSegmentedControl
import com.franvi.gymlog.ui.components.AstryxStepper
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.EmptyStatePanel
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.PageHeader
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.SectionTitle
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.components.SyncStatusPill
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesCardioScreen(
    prefs: UserPreferences,
    exercises: List<ExerciseEntity>,
    routines: List<RoutineEntity>,
    routineBlocks: List<RoutineBlockEntity>,
    cardioSessions: List<CardioSessionEntity>,
    isSupabaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    outboxCount: Int,
    onSyncNow: () -> Unit,
    onSaveRoutine: (String, Int?, String, List<RoutineBlockEntity>, String?) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onLaunchRoutine: (RoutineEntity, List<RoutineBlockEntity>) -> Unit,
    onResetRoutineToTemplate: (String) -> Unit = {},
    onSaveCardio: (String, Int, Double, Int, Int?, Int?, String) -> Unit,
    onDeleteCardio: (String) -> Unit,
    contentBottomPadding: Dp = 96.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var showCardio by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<RoutineEntity?>(null) }
    var showRoutineSheet by remember { mutableStateOf(false) }
    var showCardioSheet by remember { mutableStateOf(false) }
    var routinePendingDelete by remember { mutableStateOf<RoutineEntity?>(null) }
    var routinePendingReset by remember { mutableStateOf<RoutineEntity?>(null) }
    var launchDayPickerTarget by remember { mutableStateOf<Pair<RoutineEntity, List<RoutineBlockEntity>>?>(null) }
    var cardioPendingDelete by remember { mutableStateOf<CardioSessionEntity?>(null) }

    val exById = remember(exercises) { exercises.associateBy { it.id } }
    val blocksByRoutine = remember(routineBlocks) { routineBlocks.groupBy { it.routineId } }
    val days = strings.dayShortNames()
    val fullDayNames = remember(prefs.language) {
        if (prefs.language == AppLanguage.ES) listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
        else listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(
                    title = if (showCardio) strings.cardioTitle else strings.routinesTitle,
                    subtitle = "${routines.size} ${strings.routinesTab.lowercase()} · ${exercises.size} ${strings.exercisesCountLabel.lowercase()}",
                    trailing = {
                        SyncStatusPill(
                            isConfigured = isSupabaseConfigured,
                            isSignedIn = isSignedIn,
                            isSyncing = isSyncing,
                            outboxCount = outboxCount,
                            onClick = onSyncNow
                        )
                    }
                )
            }

            item {
                AstryxSegmentedControl(
                    options = listOf(strings.routinesTab, strings.cardioTab),
                    selectedIndex = if (showCardio) 1 else 0,
                    onSelect = { showCardio = it == 1 },
                    tagPrefix = "routines_segment"
                )
            }

            if (!showCardio) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = {
                                editingRoutine = null
                                showRoutineSheet = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("new_routine_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(strings.newRoutine, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (routines.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.CalendarMonth,
                            title = strings.routinesEmptyTitle,
                            body = strings.routinesEmptyBody,
                            action = {
                                Button(
                                    onClick = { editingRoutine = null; showRoutineSheet = true },
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text(strings.newRoutine) }
                            }
                        )
                    }
                } else {
                    items(routines, key = { it.id }) { routine ->
                        val blocks = blocksByRoutine[routine.id].orEmpty()
                        val activeDays = remember(blocks, routine.scheduledDay) {
                            blocks.mapNotNull { it.dayOfWeek ?: routine.scheduledDay }
                                .distinct()
                                .sorted()
                                .ifEmpty { listOfNotNull(routine.scheduledDay) }
                        }
                        val hasMatchingTemplate = remember(routine.id, routine.templateId, routine.name) {
                            PrepopulateRoutines.matchesTemplate(routine.name, routine.templateId)
                        }
                        StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(routine.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val activeDaysBadge = activeDays
                                            .filter { it in days.indices }
                                            .joinToString(" · ") { days[it] }
                                        if (activeDaysBadge.isNotBlank()) {
                                            PillBadge(text = activeDaysBadge)
                                        }
                                        PillBadge(
                                            text = if (routine.syncState == "synced") strings.synced else strings.pendingSync,
                                            containerColor = if (routine.syncState == "synced") tokens.successContainer else tokens.warningContainer,
                                            contentColor = if (routine.syncState == "synced") tokens.success else tokens.warning
                                        )
                                    }
                                }
                                Row {
                                    if (hasMatchingTemplate) {
                                        IconButton(
                                            onClick = { routinePendingReset = routine },
                                            modifier = Modifier.testTag("reset_routine_${routine.id}")
                                        ) {
                                            Icon(Icons.Default.RestartAlt, contentDescription = strings.resetToTemplate, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            editingRoutine = routine
                                            showRoutineSheet = true
                                        },
                                        modifier = Modifier.testTag("edit_routine_${routine.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(
                                        onClick = { routinePendingDelete = routine },
                                        modifier = Modifier.testTag("delete_routine_${routine.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (blocks.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
                                Spacer(Modifier.height(8.dp))
                                if (activeDays.size > 1) {
                                    val blocksByDay = blocks.groupBy { (it.dayOfWeek ?: routine.scheduledDay ?: 0).coerceIn(0, 6) }
                                    activeDays.forEach { dayIdx ->
                                        val dayLabel = fullDayNames.getOrElse(dayIdx) { days.getOrElse(dayIdx) { "D${dayIdx + 1}" } }
                                        Text(
                                            text = dayLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                        )
                                        blocksByDay[dayIdx].orEmpty().forEach { b ->
                                            val name = exById[b.exerciseId]?.displayName(prefs.language) ?: b.exerciseId
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "${strings.blockTypeName(BlockType.fromKey(b.blockType))} · ${b.targetSets}×${b.targetReps}",
                                                    style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    blocks.forEach { b ->
                                        val name = exById[b.exerciseId]?.displayName(prefs.language) ?: b.exerciseId
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${strings.blockTypeName(BlockType.fromKey(b.blockType))} · ${b.targetSets}×${b.targetReps}",
                                                style = MonoNumericStyle.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasMatchingTemplate) {
                                    OutlinedButton(
                                        onClick = { routinePendingReset = routine },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("reset_template_button_${routine.id}")
                                    ) {
                                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.resetToTemplate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Button(
                                    onClick = {
                                        if (activeDays.size > 1) {
                                            launchDayPickerTarget = routine to blocks
                                        } else {
                                            onLaunchRoutine(routine, blocks)
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("launch_routine_${routine.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.launchRoutine, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.cardioTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${cardioSessions.size} · ${cardioSessions.sumOf { it.durationMinutes }} ${strings.minShort}",
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, color = tokens.cardio)
                                )
                            }
                            Button(
                                onClick = { showCardioSheet = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("log_cardio_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.logCardio)
                            }
                        }
                    }
                }

                if (cardioSessions.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.DirectionsRun,
                            title = strings.cardioEmptyTitle,
                            body = strings.cardioEmptyBody,
                            accent = tokens.cardio
                        )
                    }
                } else {
                    item { SectionTitle(title = strings.cardioHistoryTitle) }
                    items(cardioSessions, key = { it.id }) { session ->
                        StudioCard(tier = GlassTier.T1, contentPadding = 12.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(strings.cardioName(CardioModality.fromKey(session.modality)), style = MaterialTheme.typography.titleMedium)
                                        PillBadge(text = DateUtil.formatDisplayDate(session.dateIso, prefs.language), containerColor = tokens.cardioContainer, contentColor = tokens.cardio)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${session.durationMinutes} ${strings.minShort} · ${session.distanceKm} km · ${session.caloriesKcal} kcal",
                                        style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                    if (session.avgHr != null || session.maxHr != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Default.Favorite, contentDescription = null, tint = tokens.warning, modifier = Modifier.size(12.dp))
                                            Text(strings.avgMaxBpm(session.avgHr, session.maxHr), style = MaterialTheme.typography.labelSmall, color = tokens.warning)
                                        }
                                    }
                                }
                                IconButton(onClick = { cardioPendingDelete = session }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRoutineSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showRoutineSheet = false },
            sheetState = sheetState,
            containerColor = tokens.glass3
        ) {
            RoutineBuilderSheetContent(
                editing = editingRoutine,
                initialBlocks = editingRoutine?.let { blocksByRoutine[it.id].orEmpty() }.orEmpty(),
                exercises = exercises,
                language = prefs.language,
                onDismiss = { showRoutineSheet = false },
                onSave = { name, day, notes, blocks, existingId ->
                    onSaveRoutine(name, day, notes, blocks, existingId)
                    showRoutineSheet = false
                }
            )
        }
    }

    if (showCardioSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCardioSheet = false },
            sheetState = sheetState,
            containerColor = tokens.glass3
        ) {
            CardioLoggerSheetContent(
                onDismiss = { showCardioSheet = false },
                onSave = { mod, dur, dist, kcal, avgHr, maxHr, notes ->
                    onSaveCardio(mod, dur, dist, kcal, avgHr, maxHr, notes)
                    showCardioSheet = false
                }
            )
        }
    }

    launchDayPickerTarget?.let { (routine, blocks) ->
        val dayPickerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val groupedByDay = blocks.groupBy { (it.dayOfWeek ?: routine.scheduledDay ?: 0).coerceIn(0, 6) }.toSortedMap()
        ModalBottomSheet(
            onDismissRequest = { launchDayPickerTarget = null },
            sheetState = dayPickerSheetState,
            containerColor = tokens.glass3
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .testTag("launch_day_picker_sheet"),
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
                                val dayRoutine = routine.copy(
                                    name = "${routine.name} · $dayName",
                                    scheduledDay = dayIdx
                                )
                                launchDayPickerTarget = null
                                onLaunchRoutine(dayRoutine, chosenBlocks)
                            }
                            .testTag("day_picker_option_$dayIdx"),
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
                    onClick = { launchDayPickerTarget = null },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(strings.cancel) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    routinePendingReset?.let { r ->
        ConfirmDialog(
            title = strings.resetToTemplate,
            body = strings.resetTemplateConfirm,
            confirmLabel = strings.resetToTemplate,
            cancelLabel = strings.cancel,
            isDestructive = false,
            onConfirm = {
                onResetRoutineToTemplate(r.id)
                routinePendingReset = null
            },
            onDismiss = { routinePendingReset = null }
        )
    }

    routinePendingDelete?.let { r ->
        ConfirmDialog(
            title = strings.delete,
            body = strings.deleteRoutineConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { onDeleteRoutine(r.id); routinePendingDelete = null },
            onDismiss = { routinePendingDelete = null }
        )
    }

    cardioPendingDelete?.let { c ->
        ConfirmDialog(
            title = strings.delete,
            body = strings.deleteCardioConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { onDeleteCardio(c.id); cardioPendingDelete = null },
            onDismiss = { cardioPendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutineBuilderSheetContent(
    editing: RoutineEntity?,
    initialBlocks: List<RoutineBlockEntity>,
    exercises: List<ExerciseEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSave: (String, Int?, String, List<RoutineBlockEntity>, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var name by remember(editing?.id) { mutableStateOf(editing?.name.orEmpty()) }
    var notes by remember(editing?.id) { mutableStateOf(editing?.notes.orEmpty()) }
    var selectedDay by remember(editing?.id) { mutableStateOf(editing?.scheduledDay ?: 0) }
    var newBlockType by remember { mutableStateOf(BlockType.STRENGTH) }
    val selectedBlocks = remember(editing?.id) { mutableStateListOf<RoutineBlockEntity>().apply { addAll(initialBlocks) } }
    var showExercisePicker by remember { mutableStateOf(false) }
    val days = strings.dayShortNames()

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = tokens.borderStrong,
        focusedContainerColor = tokens.glass1,
        unfocusedContainerColor = tokens.glass1
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(if (editing == null) strings.newRoutine else strings.editRoutineTitle, style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(strings.routineNameLabel) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("routine_name_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(strings.scheduleDayLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEachIndexed { idx, label ->
                    AstryxPillChip(
                        label = label,
                        selected = selectedDay == idx,
                        onClick = { selectedDay = idx }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(strings.addBlock, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BlockType.entries.forEach { bt ->
                    AstryxPillChip(
                        label = strings.blockTypeName(bt),
                        selected = newBlockType == bt,
                        onClick = { newBlockType = bt }
                    )
                }
            }
        }

        OutlinedButton(
            onClick = { showExercisePicker = true },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, tokens.accentBorder),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("${strings.selectExercise} (${selectedBlocks.size})", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }

        selectedBlocks.forEachIndexed { idx, block ->
            val exName = exercises.firstOrNull { it.id == block.exerciseId }?.displayName(language) ?: block.exerciseId
            StudioCard(tier = GlassTier.T2, contentPadding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${idx + 1}. $exName", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(strings.blockTypeName(BlockType.fromKey(block.blockType)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (idx > 0) {
                        IconButton(onClick = {
                            val item = selectedBlocks.removeAt(idx)
                            selectedBlocks.add(idx - 1, item)
                        }) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = strings.moveUpCd, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < selectedBlocks.lastIndex) {
                        IconButton(onClick = {
                            val item = selectedBlocks.removeAt(idx)
                            selectedBlocks.add(idx + 1, item)
                        }) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = strings.moveDownCd, modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = { selectedBlocks.removeAt(idx) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(strings.targetSetsLabel, style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
                        AstryxStepper(
                            value = block.targetSets,
                            onDecrement = {
                                if (block.targetSets > 1) selectedBlocks[idx] = block.copy(targetSets = block.targetSets - 1)
                            },
                            onIncrement = {
                                if (block.targetSets < 10) selectedBlocks[idx] = block.copy(targetSets = block.targetSets + 1)
                            }
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(strings.restTimerTitle, style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(60, 90, 120, 180).forEach { sec ->
                                val active = block.restSeconds == sec
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) tokens.accentSoft else tokens.glass1)
                                        .border(1.dp, if (active) MaterialTheme.colorScheme.primary else tokens.borderStrong, RoundedCornerShape(6.dp))
                                        .clickable { selectedBlocks[idx] = block.copy(restSeconds = sec) }
                                        .padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${sec}s", style = MonoNumericStyle.copy(fontSize = 11.sp, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (block.blockType == BlockType.TIMED_TEST.key) {
                            if (language == AppLanguage.ES) "Duración objetivo" else "Target duration"
                        } else {
                            if (language == AppLanguage.ES) "Repeticiones objetivo" else "Target reps"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText
                    )
                    val repPresets = if (block.blockType == BlockType.TIMED_TEST.key) {
                        listOf("30s", "45s", "60s", "90s")
                    } else {
                        listOf("6-8", "8-10", "8-12", "10-15", "15-30")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        repPresets.forEach { preset ->
                            val active = block.targetReps == preset
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) tokens.accentSoft else tokens.glass1)
                                    .border(1.dp, if (active) MaterialTheme.colorScheme.primary else tokens.borderStrong, RoundedCornerShape(6.dp))
                                    .clickable { selectedBlocks[idx] = block.copy(targetReps = preset) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset, style = MonoNumericStyle.copy(fontSize = 11.sp, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val blockDay = block.dayOfWeek ?: selectedDay
                    days.forEachIndexed { dIdx, dLabel ->
                        val activeDay = blockDay == dIdx
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (activeDay) tokens.accentSoft else tokens.glass1)
                                .border(1.dp, if (activeDay) tokens.accentBorder else tokens.border, RoundedCornerShape(6.dp))
                                .clickable { selectedBlocks[idx] = block.copy(dayOfWeek = dIdx) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(dLabel, style = MonoNumericStyle.copy(fontSize = 11.sp, color = if (activeDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(strings.notes) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(0.9f).height(48.dp)) {
                Text(strings.cancel)
            }
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, selectedDay, notes, selectedBlocks.toList(), editing?.id) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_routine_button")
            ) { Text(strings.save, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showExercisePicker) {
        ModalBottomSheet(onDismissRequest = { showExercisePicker = false }, containerColor = tokens.glass3) {
            ExercisePickerSheetContent(
                exercises = exercises,
                language = language,
                multiSelectEnabled = true,
                onPick = { exId ->
                    selectedBlocks.add(
                        RoutineBlockEntity(
                            routineId = editing?.id.orEmpty(),
                            exerciseId = exId,
                            blockOrder = selectedBlocks.size,
                            blockType = newBlockType.key,
                            targetSets = 3,
                            targetReps = if (newBlockType == BlockType.BILBO) "15-30" else "8-12",
                            restSeconds = 90,
                            dayOfWeek = selectedDay
                        )
                    )
                    showExercisePicker = false
                },
                onPickMultiple = { ids ->
                    ids.forEach { exId ->
                        selectedBlocks.add(
                            RoutineBlockEntity(
                                routineId = editing?.id.orEmpty(),
                                exerciseId = exId,
                                blockOrder = selectedBlocks.size,
                                blockType = newBlockType.key,
                                targetSets = 3,
                                targetReps = if (newBlockType == BlockType.BILBO) "15-30" else "8-12",
                                restSeconds = 90,
                                dayOfWeek = selectedDay
                            )
                        )
                    }
                    showExercisePicker = false
                }
            )
        }
    }
}

@Composable
private fun CardioLoggerSheetContent(
    onDismiss: () -> Unit,
    onSave: (String, Int, Double, Int, Int?, Int?, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var modality by remember { mutableStateOf(CardioModality.RUN) }
    var duration by remember { mutableStateOf("30") }
    var distance by remember { mutableStateOf("5.0") }
    var calories by remember { mutableStateOf("320") }
    var avgHr by remember { mutableStateOf("") }
    var maxHr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = tokens.borderStrong,
        focusedContainerColor = tokens.glass1,
        unfocusedContainerColor = tokens.glass1
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.logCardio, style = MaterialTheme.typography.headlineMedium)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CardioModality.entries.forEach { mod ->
                AstryxPillChip(
                    label = strings.cardioName(mod),
                    selected = modality == mod,
                    accent = tokens.cardio,
                    onClick = { modality = mod }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = duration,
                onValueChange = { duration = it.filter { c -> c.isDigit() } },
                label = { Text(strings.durationMinLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = distance,
                onValueChange = { distance = it },
                label = { Text(strings.distanceKmLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = calories,
                onValueChange = { calories = it.filter { c -> c.isDigit() } },
                label = { Text(strings.caloriesShortLabel, maxLines = 1) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = avgHr,
                onValueChange = { avgHr = it.filter { c -> c.isDigit() } },
                label = { Text(strings.avgHrShortLabel, maxLines = 1) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = maxHr,
                onValueChange = { maxHr = it.filter { c -> c.isDigit() } },
                label = { Text(strings.maxHrShortLabel, maxLines = 1) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(strings.notes) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(0.9f).height(48.dp)) {
                Text(strings.cancel)
            }
            Button(
                onClick = {
                    onSave(
                        modality.key,
                        duration.toIntOrNull() ?: 20,
                        distance.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        calories.toIntOrNull() ?: 0,
                        avgHr.toIntOrNull(),
                        maxHr.toIntOrNull(),
                        notes
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.3f).height(48.dp)
            ) { Text(strings.save, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

