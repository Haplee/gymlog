package com.franvi.gymlog.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.franvi.gymlog.data.local.BodyMeasurementEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.ProgressPhotoEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import androidx.compose.ui.text.style.TextOverflow
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.AuthSession
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.MuscleGroup
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.StatsAnalyticsEngine
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.platform.SharePrintHelper
import com.franvi.gymlog.ui.components.AstryxSegmentedControl
import com.franvi.gymlog.ui.components.BodyWeightTrendChart
import com.franvi.gymlog.ui.components.ConsistencyHeatmap
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.MetricBentoTile
import com.franvi.gymlog.ui.components.MuscleBodyMap
import com.franvi.gymlog.ui.components.OneRmProgressionChart
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.components.WeeklyVolumeBarChart
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

/**
 * Prompt Maestro "Profile" Evolution Hub:
 * - Progression charts: Body Weight, Estimated 1RM (per-exercise picker), Weekly Volume
 * - Consistency heatmap & dual front/back MuscleBodyMap
 * - Set Records (all-time) & Annual PRs (2026)
 * - Body measurements entry & zero-permission Photo Picker progress gallery
 */
@Composable
fun ProfileEvolutionScreen(
    prefs: UserPreferences,
    session: AuthSession,
    exercises: List<ExerciseEntity>,
    workouts: List<WorkoutEntity>,
    workoutSets: List<WorkoutSetEntity>,
    personalRecords: List<PersonalRecordEntity>,
    bodyMeasurements: List<BodyMeasurementEntity>,
    progressPhotos: List<ProgressPhotoEntity>,
    onOpenDrawer: () -> Unit,
    onOpenLogin: () -> Unit,
    onSaveBodyWeight: (Double) -> Unit,
    onSaveProgressPhoto: (String, String, Double?, String) -> Unit,
    onDeleteProgressPhoto: (String) -> Unit,
    contentBottomPadding: Dp = 24.dp
) {
    val isEs = prefs.language == AppLanguage.ES
    val strings = stringsFor(prefs.language)
    val tokens = LocalGymLogColors.current
    val context = LocalContext.current
    val exById = remember(exercises) { exercises.associateBy { it.id } }

    var sectionTab by remember { mutableIntStateOf(0) } // 0=Charts, 1=Records, 2=Body
    var weightInput by remember { mutableStateOf("") }

    val trainedExIds = remember(workoutSets) {
        workoutSets.filter { !it.isWarmup && it.weightKg > 0 && it.reps > 0 }.map { it.exerciseId }.distinct()
    }
    var selectedExId by remember(trainedExIds) { mutableStateOf(trainedExIds.firstOrNull().orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            onSaveProgressPhoto(
                DateUtil.todayIso(),
                uri.toString(),
                bodyMeasurements.firstOrNull()?.weightKg,
                ""
            )
        }
    }

    val streaks = remember(workouts) {
        StatsAnalyticsEngine.computeStreaks(workouts.map { it.dateIso }, DateUtil.todayIso())
    }
    val volumeByDate = remember(workouts) {
        workouts.groupBy { it.dateIso }.mapValues { (_, ws) -> ws.sumOf { it.totalVolumeKg } }
    }
    val heatmapDays = remember(volumeByDate) {
        StatsAnalyticsEngine.buildHeatmap(volumeByDate, days = 84, todayIso = DateUtil.todayIso())
    }
    val muscleSets = remember(workoutSets, exById) {
        val counts = mutableMapOf<String, Int>()
        workoutSets.filter { !it.isWarmup && it.completed }.forEach { set ->
            val ex = exById[set.exerciseId] ?: return@forEach
            // La BD remota guarda los grupos en español ("Pecho", "Espalda (Dorsal)")
            // y el mapa busca claves canónicas ("chest", "back"). Sin normalizar,
            // el mapa muscular salía vacío/invisible (issue #126).
            val groupKey = MuscleGroup.normalizeKey(ex.muscleGroup)
            counts[groupKey] = (counts[groupKey] ?: 0) + 1
            if (com.franvi.gymlog.ui.components.isForearmFocused(ex.muscleDetail, ex.nameEs, ex.nameEn)) {
                counts["forearms"] = (counts["forearms"] ?: 0) + 1
            }
        }
        counts
    }
    val currentYear = DateUtil.currentYear()
    val startOfYearMs = remember(currentYear) {
        java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(currentYear, java.util.Calendar.JANUARY, 1, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val annualPrs = remember(personalRecords, startOfYearMs) {
        personalRecords.filter { it.achievedAtMs >= startOfYearMs }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = contentBottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("profile_drawer_btn")) {
                        Icon(Icons.Default.Menu, contentDescription = strings.menuCd)
                    }
                    Column {
                        Text(
                            text = prefs.displayName.ifBlank { session.email.substringBefore('@').ifBlank { if (isEs) "Atleta" else "Athlete" } },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            // Correo enmascarado: la pantalla no debe exponerlo completo.
                            text = if (session.isSignedIn) maskEmail(session.email) else if (isEs) "Modo offline local" else "Local offline mode",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = {
                        val weekVol = workouts.take(7).sumOf { it.totalVolumeKg }
                        SharePrintHelper.shareStatsPosterImage(
                            context = context,
                            title = if (isEs) "Progreso GymLog" else "GymLog Progress",
                            weeklyVolume = UnitConverter.formatVolume(weekVol, prefs.weightUnit),
                            streakDays = streaks.currentDays,
                            workouts = workouts.size,
                            prs = personalRecords.size
                        )
                    }) {
                        Icon(Icons.Default.Share, contentDescription = strings.shareCd)
                    }
                    if (!session.isSignedIn) {
                        OutlinedButton(onClick = onOpenLogin) { Text(if (isEs) "Entrar" else "Sign in") }
                    }
                }
            }
        }

        // KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricBentoTile(
                    label = if (isEs) "Entrenos" else "Workouts",
                    value = "${workouts.size}",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricBentoTile(
                    label = if (isEs) "Racha" else "Streak",
                    value = "${streaks.currentDays}d",
                    // La racha actual sola se leía incoherente con el historial:
                    // se muestra además la mejor histórica para dar contexto.
                    subtitle = if (streaks.longestDays > streaks.currentDays) {
                        if (isEs) "récord ${streaks.longestDays}d" else "best ${streaks.longestDays}d"
                    } else null,
                    accent = tokens.prAccent,
                    modifier = Modifier.weight(1f)
                )
                MetricBentoTile(
                    label = "PRs",
                    value = "${personalRecords.size}",
                    accent = tokens.prAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            AstryxSegmentedControl(
                options = listOf(
                    if (isEs) "Gráficas" else "Charts",
                    if (isEs) "Récords" else "Records",
                    if (isEs) "Cuerpo" else "Body"
                ),
                selectedIndex = sectionTab,
                onSelect = { sectionTab = it },
                tagPrefix = "profile_tab"
            )
        }

        when (sectionTab) {
            0 -> {
                // Smooth 1RM Progression Chart (per exercise)
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(
                            if (isEs) "Progresión 1RM por ejercicio" else "1RM Progression by Exercise",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringsFor(prefs.language).metricHintOneRm,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        if (trainedExIds.isEmpty()) {
                            Text(
                                if (isEs) "Completa series con peso para ver tu curva de progresión." else "Complete weighted sets to unlock your progression curve.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(trainedExIds) { id ->
                                    val ex = exById[id]
                                    val name = if (isEs) ex?.nameEs ?: id else ex?.nameEn ?: id
                                    val sel = id == selectedExId
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) tokens.accentSoft else tokens.glass3,
                                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else tokens.borderStrong),
                                        modifier = Modifier.minimumInteractiveComponentSize().clickable { selectedExId = id }
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            val workoutTsById = remember(workouts) { workouts.associate { it.id to it.startedAtMs } }
                            // groupBy sobre la lista ordenada por fecha conserva el
                            // orden de aparición (LinkedHashMap): cada punto es una
                            // sesión real y su etiqueta es su fecha, no «S1/S2» sin
                            // significado (issue #126).
                            val seriesByWorkout = workoutSets
                                .filter { it.exerciseId == selectedExId && !it.isWarmup && it.weightKg > 0 && it.reps > 0 }
                                .sortedBy { workoutTsById[it.workoutId] ?: 0L }
                                .groupBy { it.workoutId }
                            val series = seriesByWorkout.values.mapNotNull { list ->
                                list.maxOfOrNull { OneRmCalculator.epley(it.weightKg, it.reps) }
                            }
                            val chartDateFmt = remember(prefs.language) {
                                java.text.SimpleDateFormat(
                                    "dd/MM",
                                    if (prefs.language == AppLanguage.ES) java.util.Locale("es", "ES") else java.util.Locale.ENGLISH
                                )
                            }
                            val chartLabels = seriesByWorkout.keys.map { wId ->
                                val ts = workoutTsById[wId] ?: 0L
                                if (ts > 0L) chartDateFmt.format(java.util.Date(ts)) else ""
                            }
                            OneRmProgressionChart(
                                valuesKg = series,
                                labels = chartLabels,
                                unit = prefs.weightUnit
                            )
                        }
                    }
                }

                // Weekly Volume Chart
                item {
                    val last7 = workouts.take(7).reversed()
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Volumen reciente" else "Recent Volume", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        WeeklyVolumeBarChart(
                            dayLabels = if (last7.isEmpty()) strings.dayShortNames() else last7.map { it.dateIso.takeLast(2) },
                            valuesKg = if (last7.isEmpty()) List(7) { 0.0 } else last7.map { it.totalVolumeKg },
                            unit = prefs.weightUnit
                        )
                    }
                }

                // Consistency Heatmap
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Mapa de constancia (12 semanas)" else "Consistency Heatmap (12 weeks)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        ConsistencyHeatmap(days = heatmapDays)
                    }
                }

                // Muscle Body Map
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Mapa muscular histórico" else "Muscle Distribution Map", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        MuscleBodyMap(muscleSets = muscleSets)
                    }
                }
            }

            1 -> {
                // Annual PRs
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isEs) "PRs Anuales $currentYear" else "Annual PRs $currentYear", style = MaterialTheme.typography.titleMedium)
                            PillBadge(text = "${annualPrs.size}", containerColor = tokens.prAccent.copy(alpha = 0.2f), contentColor = tokens.prAccent)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (annualPrs.isEmpty()) {
                            Text(
                                if (isEs) "Aún no hay récords en $currentYear. ¡A por el primero!" else "No $currentYear records yet. Go set one!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            annualPrs.take(15).forEach { pr ->
                                val ex = exById[pr.exerciseId]
                                val name = if (isEs) ex?.nameEs ?: pr.exerciseId else ex?.nameEn ?: pr.exerciseId
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = tokens.prAccent, modifier = Modifier.size(16.dp))
                                        Text(name, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                    }
                                    Text(
                                        "${UnitConverter.formatWeight(pr.weightKg, prefs.weightUnit)} × ${pr.reps}",
                                        style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = tokens.prAccent)
                                    )
                                }
                            }
                        }
                    }
                }

                // All-Time Set Records
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Récords de Serie (Histórico)" else "All-Time Set Records", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (personalRecords.isEmpty()) {
                            Text(
                                if (isEs) "Sin récords registrados todavía." else "No records logged yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            personalRecords.take(25).forEach { pr ->
                                val ex = exById[pr.exerciseId]
                                val name = if (isEs) ex?.nameEs ?: pr.exerciseId else ex?.nameEn ?: pr.exerciseId
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text(
                                        "${UnitConverter.formatWeight(pr.oneRmKg, prefs.weightUnit)} 1RM",
                                        style = MonoNumericStyle.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // Body weight entry + trend chart
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Peso corporal" else "Body Weight", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = weightInput,
                                onValueChange = { weightInput = it },
                                label = { Text(prefs.weightUnit.symbol) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                val w = UnitConverter.parseDecimalInput(weightInput)
                                if (w != null) {
                                    val weightKg = UnitConverter.displayToKg(w, prefs.weightUnit)
                                    if (weightKg in 25.0..300.0) {
                                        onSaveBodyWeight(weightKg)
                                        weightInput = ""
                                    }
                                }
                            }) { Text(if (isEs) "Guardar" else "Save") }
                        }
                        if (bodyMeasurements.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            val ordered = bodyMeasurements.take(20).reversed()
                            BodyWeightTrendChart(
                                weightsKg = ordered.mapNotNull { it.weightKg },
                                labels = ordered.map { DateUtil.formatDisplayDate(it.dateIso, prefs.language) },
                                unit = prefs.weightUnit
                            )
                        }
                    }
                }

                // Zero-permission Photo Picker Progress Photos
                item {
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (isEs) "Fotos de progreso" else "Progress Photos", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isEs) "Añadir" else "Add")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (progressPhotos.isEmpty()) {
                            Text(
                                if (isEs) "Añade fotos desde tu galería sin conceder permisos de almacenamiento." else "Add photos privately with Android's zero-permission Photo Picker.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(progressPhotos, key = { it.id }) { photo ->
                                    val thumb = remember(photo.uriString) {
                                        runCatching {
                                            context.contentResolver.openInputStream(Uri.parse(photo.uriString))?.use { stream ->
                                                BitmapFactory.decodeStream(stream)?.asImageBitmap()
                                            }
                                        }.getOrNull()
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (thumb != null) {
                                            Image(
                                                bitmap = thumb,
                                                contentDescription = DateUtil.formatDisplayDate(photo.dateIso, prefs.language),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(110.dp).clip(RoundedCornerShape(12.dp))
                                            )
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = tokens.glass3,
                                                modifier = Modifier.size(110.dp)
                                            ) {}
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(DateUtil.formatDisplayDate(photo.dateIso, prefs.language), style = MaterialTheme.typography.labelSmall)
                                            IconButton(onClick = { onDeleteProgressPhoto(photo.id) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.deleteCd, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}



/**
 * Enmascara el correo para la pantalla de perfil: «franvidal@example.com» →
 * «fr***@example.com». El dominio no es dato personal sensible; la parte
 * local sí (issue #126: «sin exponer el correo completo»).
 */
private fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 1) return email
    return email.take(2) + "***" + email.substring(at)
}
