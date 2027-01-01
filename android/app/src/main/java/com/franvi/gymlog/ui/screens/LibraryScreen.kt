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
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.ExerciseGoalEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.domain.EquipmentType
import com.franvi.gymlog.domain.ExerciseSearchEngine
import com.franvi.gymlog.domain.LoadType
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxPillChip
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.EmptyStatePanel
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.MuscleEmblemBadge
import com.franvi.gymlog.ui.components.PageHeader
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.components.SyncStatusPill
import com.franvi.gymlog.ui.theme.LocalGymLogColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    prefs: UserPreferences,
    exercises: List<ExerciseEntity>,
    personalRecords: List<PersonalRecordEntity>,
    goals: List<ExerciseGoalEntity>,
    bilboCycles: List<BilboCycleEntity>,
    isSupabaseConfigured: Boolean,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    outboxCount: Int,
    onSyncNow: () -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onSaveNote: (String, String) -> Unit,
    onSaveGoal: (String, Double) -> Unit,
    onEnableBilbo: (String, Double) -> Unit,
    onCreateExercise: (String, String, String, String, String, String, Boolean, String) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    onTrainNow: (String) -> Unit,
    contentBottomPadding: Dp = 96.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var query by remember { mutableStateOf("") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }
    var selectedEquipment by remember { mutableStateOf<EquipmentType?>(null) }
    var inspecting by remember { mutableStateOf<ExerciseEntity?>(null) }
    var exercisePendingDelete by remember { mutableStateOf<ExerciseEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }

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
    val filtered = remember(searchItems, query, onlyFavorites, selectedMuscle, selectedEquipment) {
        ExerciseSearchEngine.filterAndRank(
            items = searchItems,
            query = query,
            muscleFilter = selectedMuscle?.key,
            equipmentFilter = selectedEquipment?.key,
            favoritesOnly = onlyFavorites
        ).mapNotNull { exById[it.id] }
    }

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PageHeader(
                    title = strings.libraryTitle,
                    subtitle = "${exercises.size} · ${strings.librarySubtitle}",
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(strings.search) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = strings.clearSearchCd, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = tokens.borderStrong,
                            focusedContainerColor = tokens.glass1,
                            unfocusedContainerColor = tokens.glass1
                        ),
                        modifier = Modifier.weight(1f).testTag("library_search_input")
                    )
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { showCreateSheet = true }
                            .testTag("new_exercise_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = strings.newExercise, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AstryxPillChip(
                        label = strings.favorites,
                        selected = onlyFavorites,
                        icon = Icons.Default.Star,
                        onClick = { onlyFavorites = !onlyFavorites }
                    )
                    MuscleGroup.entries.forEach { mg ->
                        AstryxPillChip(
                            label = strings.muscleName(mg),
                            selected = selectedMuscle == mg,
                            onClick = { selectedMuscle = if (selectedMuscle == mg) null else mg }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EquipmentType.entries.forEach { eq ->
                        AstryxPillChip(
                            label = strings.equipmentName(eq),
                            selected = selectedEquipment == eq,
                            accent = tokens.cardio,
                            onClick = { selectedEquipment = if (selectedEquipment == eq) null else eq }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    val hasFilters = query.isNotBlank() || onlyFavorites || selectedMuscle != null || selectedEquipment != null
                    EmptyStatePanel(
                        icon = Icons.Default.Search,
                        title = if (hasFilters) strings.noResultsTitle else strings.libraryTitle,
                        body = if (hasFilters) strings.noResultsBody else strings.libraryEmptyFiltered,
                        action = if (hasFilters) {
                            {
                                OutlinedButton(
                                    onClick = {
                                        query = ""
                                        onlyFavorites = false
                                        selectedMuscle = null
                                        selectedEquipment = null
                                    },
                                    modifier = Modifier.height(48.dp).testTag("library_clear_search_btn")
                                ) {
                                    Text(strings.clearSearchAction)
                                }
                            }
                        } else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { ex ->
                    val mg = MuscleGroup.fromKey(ex.muscleGroup)
                    StudioCard(
                        tier = GlassTier.T1,
                        contentPadding = 12.dp,
                        modifier = Modifier.clickable { inspecting = ex }.testTag("exercise_card_${ex.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MuscleEmblemBadge(muscleGroup = mg)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.displayName(prefs.language), style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    PillBadge(text = strings.muscleName(mg), containerColor = tokens.accentSoft, contentColor = MaterialTheme.colorScheme.primary)
                                    PillBadge(text = strings.equipmentName(EquipmentType.fromKey(ex.equipment)))
                                    PillBadge(
                                        text = if (ex.isPublic) strings.publicBadge else strings.customBadge,
                                        containerColor = if (ex.isPublic) tokens.accentSoft else tokens.glass3,
                                        contentColor = if (ex.isPublic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (ex.syncState != "synced") {
                                        PillBadge(
                                            text = strings.pendingSync,
                                            containerColor = tokens.warningContainer,
                                            contentColor = tokens.warning
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { onToggleFavorite(ex.id, ex.isFavorite) }, modifier = Modifier.testTag("favorite_exercise_${ex.id}")) {
                                Icon(
                                    if (ex.isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                                    contentDescription = strings.favorites,
                                    tint = if (ex.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentInspect = inspecting?.let { target -> exercises.firstOrNull { it.id == target.id } ?: target }
    if (currentInspect != null) {
        val exPrs = personalRecords.filter { it.exerciseId == currentInspect.id }
        val exGoal = goals.firstOrNull { it.exerciseId == currentInspect.id }
        val exBilbo = bilboCycles.firstOrNull { it.exerciseId == currentInspect.id }
        var noteText by remember(currentInspect.id) { mutableStateOf(currentInspect.personalNote) }
        var goalText by remember(currentInspect.id) {
            mutableStateOf(exGoal?.targetOneRmKg?.let { UnitConverter.formatWeight(it, prefs.weightUnit, false) } ?: "")
        }
        var bilboStart by remember(currentInspect.id) {
            mutableStateOf(exBilbo?.currentWeightKg?.let { UnitConverter.formatWeight(it, prefs.weightUnit, false) } ?: "40")
        }
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = tokens.borderStrong,
            focusedContainerColor = tokens.glass1,
            unfocusedContainerColor = tokens.glass1
        )

        ModalBottomSheet(onDismissRequest = { inspecting = null }, containerColor = tokens.glass3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MuscleEmblemBadge(muscleGroup = MuscleGroup.fromKey(currentInspect.muscleGroup), size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentInspect.displayName(prefs.language), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${strings.muscleName(MuscleGroup.fromKey(currentInspect.muscleGroup))} · ${if (currentInspect.bilateral) strings.bilateralLabel else "Unilateral"} · ${strings.usageLabel}: ${currentInspect.usageCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(currentInspect.id, currentInspect.isFavorite) }) {
                        Icon(
                            if (currentInspect.isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                            contentDescription = strings.favorites,
                            tint = if (currentInspect.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Direct quick-launch action into active workout
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val id = currentInspect.id
                            inspecting = null
                            onTrainNow(id)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("train_now_exercise_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.trainNowWithExercise, fontWeight = FontWeight.SemiBold)
                    }
                    if (!currentInspect.isPublic) {
                        OutlinedButton(
                            onClick = {
                                exercisePendingDelete = currentInspect
                                inspecting = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (currentInspect.displayDescription(prefs.language).isNotBlank()) {
                    Text(currentInspect.displayDescription(prefs.language), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (exPrs.isNotEmpty()) {
                    val best = exPrs.maxByOrNull { it.oneRmKg }!!
                    PillBadge(
                        text = "PR 1RM: ${UnitConverter.formatWeight(best.oneRmKg, prefs.weightUnit)} (${best.repBand} ${strings.repsShort})",
                        containerColor = tokens.accentSoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(strings.personalNotesLabel) },
                    shape = RoundedCornerShape(10.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("${strings.goalOneRmLabel} (${prefs.weightUnit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp),
                        onClick = {
                            onSaveNote(currentInspect.id, noteText)
                            val parsedGoal = UnitConverter.parseDecimalInput(goalText)
                            if (parsedGoal != null && parsedGoal > 0) {
                                onSaveGoal(currentInspect.id, UnitConverter.displayToKg(parsedGoal, prefs.weightUnit))
                            }
                            inspecting = null
                        }
                    ) { Text(strings.save) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = bilboStart,
                        onValueChange = { bilboStart = it },
                        label = { Text("${strings.bilboTitle} (${prefs.weightUnit.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(52.dp),
                        onClick = {
                            val kg = UnitConverter.displayToKg(UnitConverter.parseDecimalInput(bilboStart) ?: 40.0, prefs.weightUnit)
                            onEnableBilbo(currentInspect.id, kg)
                        }
                    ) {
                        Icon(Icons.Default.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (exBilbo == null) strings.bilboEnable else strings.bilboReset)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCreateSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }, sheetState = sheetState, containerColor = tokens.glass3) {
            CreateExerciseSheetContent(
                onDismiss = { showCreateSheet = false },
                onCreate = { es, en, mg, eq, mov, load, bilat, notes ->
                    onCreateExercise(es, en, mg, eq, mov, load, bilat, notes)
                    showCreateSheet = false
                }
            )
        }
    }

    exercisePendingDelete?.let { ex ->
        ConfirmDialog(
            title = strings.delete,
            body = strings.deleteExerciseConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { onDeleteCustomExercise(ex.id); exercisePendingDelete = null },
            onDismiss = { exercisePendingDelete = null }
        )
    }
}

@Composable
private fun CreateExerciseSheetContent(
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String, String, String, Boolean, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    var nameEs by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by remember { mutableStateOf(EquipmentType.BARBELL) }
    var loadType by remember { mutableStateOf(LoadType.EXTERNAL) }
    var bilateral by remember { mutableStateOf(true) }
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
        Text(strings.newExercise, style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(value = nameEs, onValueChange = { nameEs = it }, label = { Text(strings.exerciseNameEsLabel) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(strings.exerciseNameEnLabel) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())

        Text(strings.muscleGroupLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MuscleGroup.entries.forEach { mg -> AstryxPillChip(label = strings.muscleName(mg), selected = muscle == mg, onClick = { muscle = mg }) }
        }
        Text(strings.equipmentLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EquipmentType.entries.forEach { eq -> AstryxPillChip(label = strings.equipmentName(eq), selected = equipment == eq, accent = tokens.cardio, onClick = { equipment = eq }) }
        }
        Text(strings.loadTypeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LoadType.entries.forEach { lt -> AstryxPillChip(label = strings.loadTypeName(lt), selected = loadType == lt, onClick = { loadType = lt }) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(strings.bilateralLabel, style = MaterialTheme.typography.bodyMedium)
            Switch(checked = bilateral, onCheckedChange = { bilateral = it })
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(strings.notes) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(0.9f).height(48.dp)) { Text(strings.cancel) }
            Button(
                onClick = { onCreate(nameEs, nameEn, muscle.key, equipment.key, "compound", loadType.key, bilateral, notes) },
                enabled = nameEs.isNotBlank() || nameEn.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.3f).height(48.dp)
            ) { Text(strings.save, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

