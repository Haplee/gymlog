package com.franvi.gymlog.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.EffortScale
import com.franvi.gymlog.domain.InAppNotification
import com.franvi.gymlog.domain.OneRmFormula
import com.franvi.gymlog.domain.QuietHours
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.domain.ReminderTimes
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.TrainingPhase
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.ui.components.AccentPaletteSelectorRow
import com.franvi.gymlog.ui.components.AstryxSegmentedControl
import com.franvi.gymlog.ui.components.AstryxStepper
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle

@Composable
private fun DrawerSubHeader(title: String, subtitle: String? = null, onBack: () -> Unit) {
    val tokens = LocalGymLogColors.current
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("drawer_sub_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backCd)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(color = tokens.hairline)
    }
}

@Composable
private fun PrefSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

/**
 * Full Settings panel (strictly ZERO biometric settings).
 */
@Composable
fun DrawerSettingsScreen(
    prefs: UserPreferences,
    inbox: List<InAppNotification>,
    onBack: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccent: (com.franvi.gymlog.domain.AccentPalette) -> Unit,
    onSetWeightUnit: (WeightUnit) -> Unit,
    onSetSoundChime: (Boolean) -> Unit,
    onSetShowWarmups: (Boolean) -> Unit,
    onSetRestSeconds: (Int) -> Unit,
    onSetRestAutoStart: (Boolean) -> Unit,
    onSetRestByExercise: (Boolean) -> Unit,
    onSetRestBySet: (Boolean) -> Unit,
    onSetAutoFillWeights: (Boolean) -> Unit,
    onSetAvailablePlates: (String) -> Unit,
    onSetDumbbellStep: (Double) -> Unit,
    onSetMachineStep: (Double) -> Unit,
    onSetOneRmFormula: (OneRmFormula) -> Unit,
    onSetEffortScale: (EffortScale) -> Unit,
    onSetTrainingPhase: (TrainingPhase) -> Unit,
    onSetWearablesSyncOnOpen: (Boolean) -> Unit,
    onSetKeepScreenAwake: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onSetReminderTimes: (ReminderTimes) -> Unit,
    onSetQuietHours: (QuietHours) -> Unit,
    onSetBilboIncrement: (Double) -> Unit,
    onSetBilboDeload: (Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onRemoveNotification: (String) -> Unit,
    onClearInbox: () -> Unit,
    onRelaunchOnboarding: () -> Unit,
    onOpenGuide: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    isSignedIn: Boolean = false,
    userEmail: String = "",
    outboxCount: Int = 0,
    onSignOut: () -> Unit = {}
) {
    val isEs = prefs.language == AppLanguage.ES
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val context = LocalContext.current
    var platesDraft by remember(prefs.availablePlatesKg) { mutableStateOf(prefs.availablePlatesKg) }
    var pendingNotifTarget by remember { mutableStateOf<String?>(null) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingNotifTarget == "notifications") onSetNotificationsEnabled(true)
            else if (pendingNotifTarget == "reminders") onSetRemindersEnabled(true)
        } else {
            onShowMessage(strings.notifDeniedHint)
        }
        pendingNotifTarget = null
    }
    fun requestOrEnableNotifications(target: String, enable: Boolean, onEnable: (Boolean) -> Unit) {
        if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onEnable(true)
            } else {
                pendingNotifTarget = target
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onEnable(enable)
        }
    }
    val conflictText = remember(prefs.quietHours, prefs.reminderTimes, prefs.language) {
        prefs.quietHours.conflictDesc(prefs.reminderTimes, prefs.language)
    }
    var showAdvancedSettings by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    fun openTimePicker(initialHour: Int, initialMinute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(h, m) },
            initialHour.coerceIn(0, 23),
            initialMinute.coerceIn(0, 59),
            true
        ).show()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DrawerSubHeader(
            title = if (isEs) "Ajustes" else "Settings",
            subtitle = if (isEs) "Lo esencial arriba · opciones avanzadas abajo" else "Essentials on top · advanced options below",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // === BÁSICO ===
            // Cuenta / Cerrar sesión (visible solo si hay sesión iniciada)
            if (isSignedIn) {
                StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                    Text(strings.accountSectionTitle, style = MaterialTheme.typography.titleMedium)
                    if (userEmail.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showSignOutConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOutAction)
                    }
                }
            }

            if (showSignOutConfirm) {
                val bodyText = buildString {
                    append(strings.signOutConfirmBody)
                    if (outboxCount > 0) {
                        append("\n\n")
                        append(strings.signOutPendingWarning)
                        append(" ($outboxCount)")
                    }
                }
                AlertDialog(
                    onDismissRequest = { showSignOutConfirm = false },
                    title = { Text(strings.signOutConfirmTitle) },
                    text = { Text(bodyText) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showSignOutConfirm = false
                                onSignOut()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_confirm_button")
                        ) {
                            Text(strings.signOutAction)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showSignOutConfirm = false },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(strings.cancel)
                        }
                    }
                )
            }

            // 1. Idioma, Tema y Unidades
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Text(if (isEs) "Idioma, tema y unidades" else "Language, theme & units", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                AstryxSegmentedControl(
                    options = listOf("ES", "EN"),
                    selectedIndex = if (prefs.language == AppLanguage.ES) 0 else 1,
                    onSelect = { onSetLanguage(if (it == 0) AppLanguage.ES else AppLanguage.EN) },
                    tagPrefix = "set_lang"
                )
                Spacer(Modifier.height(8.dp))
                AstryxSegmentedControl(
                    options = listOf(if (isEs) "Sistema" else "System", if (isEs) "Oscuro" else "Dark", if (isEs) "Claro" else "Light"),
                    selectedIndex = when (prefs.themeMode) {
                        ThemeMode.SYSTEM -> 0
                        ThemeMode.DARK -> 1
                        ThemeMode.LIGHT -> 2
                    },
                    onSelect = { onSetThemeMode(when (it) { 0 -> ThemeMode.SYSTEM; 1 -> ThemeMode.DARK; else -> ThemeMode.LIGHT }) },
                    tagPrefix = "set_theme"
                )
                Spacer(Modifier.height(8.dp))
                AstryxSegmentedControl(
                    options = listOf("kg", "lbs"),
                    selectedIndex = if (prefs.weightUnit == WeightUnit.KG) 0 else 1,
                    onSelect = { onSetWeightUnit(if (it == 0) WeightUnit.KG else WeightUnit.LBS) },
                    tagPrefix = "set_unit"
                )
                Spacer(Modifier.height(6.dp))
                PrefSwitchRow(
                    title = if (isEs) "Sonido al terminar descanso" else "Rest completion sound",
                    checked = prefs.soundChimeEnabled,
                    onCheckedChange = onSetSoundChime
                )
                PrefSwitchRow(
                    title = if (isEs) "Mantener pantalla encendida al entrenar" else "Keep screen awake during workout",
                    checked = prefs.keepScreenAwake,
                    onCheckedChange = onSetKeepScreenAwake
                )
            }

            // 2. Descanso entre series
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Text(if (isEs) "Descanso entre series" else "Rest between sets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isEs) "Tiempo por defecto" else "Default time", style = MaterialTheme.typography.bodyMedium)
                    AstryxStepper(
                        value = prefs.restTimerSeconds,
                        suffix = "s",
                        onDecrement = { onSetRestSeconds((prefs.restTimerSeconds - 15).coerceAtLeast(15)) },
                        onIncrement = { onSetRestSeconds((prefs.restTimerSeconds + 15).coerceAtMost(600)) }
                    )
                }
                Spacer(Modifier.height(6.dp))
                PrefSwitchRow(
                    title = if (isEs) "Iniciar automáticamente al marcar una serie" else "Auto-start when checking a set",
                    checked = prefs.restAutoStart,
                    onCheckedChange = onSetRestAutoStart
                )
            }

            // 3. Recordatorios con selector de hora real
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(if (isEs) "Recordatorios" else "Reminders", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                PrefSwitchRow(
                    title = if (isEs) "Notificaciones activas" else "Notifications enabled",
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = { requestOrEnableNotifications("notifications", it, onSetNotificationsEnabled) },
                    testTag = "switch_notifications_enabled"
                )
                PrefSwitchRow(
                    title = if (isEs) "Recordatorios de entreno" else "Training reminders",
                    checked = prefs.remindersEnabled,
                    onCheckedChange = { requestOrEnableNotifications("reminders", it, onSetRemindersEnabled) },
                    testTag = "switch_reminders_enabled"
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openTimePicker(prefs.reminderTimes.routineHour, prefs.reminderTimes.routineMinute) { h, m ->
                                onSetReminderTimes(prefs.reminderTimes.copy(routineHour = h, routineMinute = m))
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("pick_routine_time_btn")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isEs) "Entreno ${prefs.reminderTimes.formatRoutine()}" else "Workout ${prefs.reminderTimes.formatRoutine()}",
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            openTimePicker(prefs.reminderTimes.streakHour, prefs.reminderTimes.streakMinute) { h, m ->
                                onSetReminderTimes(prefs.reminderTimes.copy(streakHour = h, streakMinute = m))
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("pick_streak_time_btn")
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isEs) "Racha ${prefs.reminderTimes.formatStreak()}" else "Streak ${prefs.reminderTimes.formatStreak()}",
                            maxLines = 1
                        )
                    }
                }
                if (conflictText != null) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.warningContainer,
                        border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.5f))
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = tokens.warning, modifier = Modifier.size(16.dp))
                            Text(conflictText, style = MaterialTheme.typography.labelSmall, color = tokens.warning)
                        }
                    }
                }
            }

            // === OPCIONES AVANZADAS (DESPLEGABLE) ===
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvancedSettings = !showAdvancedSettings }
                    .testTag("toggle_advanced_settings"),
                shape = RoundedCornerShape(14.dp),
                color = tokens.glass2,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                if (isEs) "Opciones avanzadas" else "Advanced options",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (isEs) "Color, 1RM, RPE/RIR, discos, Bilbo y horario silencioso" else "Colors, 1RM, RPE/RIR, plates, Bilbo & quiet hours",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        if (showAdvancedSettings) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = showAdvancedSettings) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Color de acento
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(
                            if (isEs) "Color de acento (${prefs.accentPalette.labelEs})" else "Accent color (${prefs.accentPalette.labelEn})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(8.dp))
                        AccentPaletteSelectorRow(selected = prefs.accentPalette, onSelect = onSetAccent)
                    }

                    // Entreno avanzado (fase, 1RM, esfuerzo, descansos granulares)
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Entreno avanzado" else "Advanced workout", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(if (isEs) "Fase de entrenamiento" else "Training phase", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        AstryxSegmentedControl(
                            options = TrainingPhase.entries.map { if (isEs) it.labelEs else it.labelEn },
                            selectedIndex = TrainingPhase.entries.indexOf(prefs.trainingPhase),
                            onSelect = { onSetTrainingPhase(TrainingPhase.entries[it]) },
                            tagPrefix = "set_phase"
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isEs) "Fórmula 1RM" else "1RM formula", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (isEs) "Estima tu peso máximo para 1 rep" else "Estimates your 1-rep max",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.mutedText
                                )
                                Spacer(Modifier.height(4.dp))
                                AstryxSegmentedControl(
                                    options = listOf("Epley", "Brzycki"),
                                    selectedIndex = if (prefs.oneRmFormula == OneRmFormula.EPLEY) 0 else 1,
                                    onSelect = { onSetOneRmFormula(if (it == 0) OneRmFormula.EPLEY else OneRmFormula.BRZYCKI) }
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isEs) "Escala de esfuerzo" else "Effort scale", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (isEs) "RPE: dureza 1–10 · RIR: reps en recámara" else "RPE: 1–10 effort · RIR: reps left",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.mutedText
                                )
                                Spacer(Modifier.height(4.dp))
                                AstryxSegmentedControl(
                                    options = listOf("RPE", "RIR"),
                                    selectedIndex = if (prefs.effortScale == EffortScale.RPE) 0 else 1,
                                    onSelect = { onSetEffortScale(if (it == 0) EffortScale.RPE else EffortScale.RIR) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PrefSwitchRow(
                            title = if (isEs) "Mostrar series de calentamiento" else "Show warm-up sets",
                            checked = prefs.showWarmupSets,
                            onCheckedChange = onSetShowWarmups
                        )
                        PrefSwitchRow(
                            title = if (isEs) "Autorrellenar pesos sugeridos" else "Auto-fill suggested weights",
                            checked = prefs.autoFillWeights,
                            onCheckedChange = onSetAutoFillWeights
                        )
                        PrefSwitchRow(
                            title = if (isEs) "Descanso por ejercicio" else "Rest per exercise",
                            checked = prefs.restByExerciseEnabled,
                            onCheckedChange = onSetRestByExercise
                        )
                        PrefSwitchRow(
                            title = if (isEs) "Descanso por serie" else "Rest per set",
                            checked = prefs.restBySetEnabled,
                            onCheckedChange = onSetRestBySet
                        )
                    }

                    // Inventario de equipo y Bilbo (con decimales exactos)
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        Text(if (isEs) "Equipo y método Bilbo" else "Equipment & Bilbo method", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (isEs) "Ajusta el salto mínimo de peso de tus mancuernas o máquinas (acepta decimales como 1.25 o 2.5 kg)."
                            else "Set minimum weight increments for your dumbbells or machines (supports decimals like 1.25 or 2.5 kg).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = platesDraft,
                            onValueChange = { platesDraft = it },
                            label = { Text(if (isEs) "Discos disponibles (kg, separados por comas)" else "Available plates (kg, comma-separated)") },
                            singleLine = true,
                            trailingIcon = {
                                TextButton(onClick = { onSetAvailablePlates(platesDraft) }) { Text(if (isEs) "Guardar" else "Save") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isEs) "Salto mancuerna" else "Dumbbell step", style = MaterialTheme.typography.bodySmall)
                            AstryxStepper(
                                value = prefs.dumbbellStepKg.toInt(),
                                displayValue = "${UnitConverter.formatDecimalInput(UnitConverter.kgToDisplay(prefs.dumbbellStepKg, prefs.weightUnit))} ${prefs.weightUnit.symbol}",
                                onDecrement = {
                                    val next = when {
                                        prefs.dumbbellStepKg <= 0.25 -> 0.1
                                        else -> (prefs.dumbbellStepKg - 0.25).coerceAtLeast(0.1)
                                    }
                                    onSetDumbbellStep(next)
                                },
                                onIncrement = {
                                    val next = when {
                                        prefs.dumbbellStepKg < 0.25 -> 0.25
                                        else -> (prefs.dumbbellStepKg + 0.25).coerceAtMost(10.0)
                                    }
                                    onSetDumbbellStep(next)
                                },
                                modifier = Modifier.testTag("dumbbell_step_stepper")
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isEs) "Salto máquina/polea" else "Machine/cable step", style = MaterialTheme.typography.bodySmall)
                            AstryxStepper(
                                value = prefs.machineStepKg.toInt(),
                                displayValue = "${UnitConverter.formatDecimalInput(UnitConverter.kgToDisplay(prefs.machineStepKg, prefs.weightUnit))} ${prefs.weightUnit.symbol}",
                                onDecrement = {
                                    val next = when {
                                        prefs.machineStepKg <= 0.25 -> 0.1
                                        prefs.machineStepKg <= 0.5 -> 0.25
                                        prefs.machineStepKg <= 2.5 -> (prefs.machineStepKg - 0.5).coerceAtLeast(0.1)
                                        else -> (prefs.machineStepKg - 2.5).coerceAtLeast(0.1)
                                    }
                                    onSetMachineStep(next)
                                },
                                onIncrement = {
                                    val next = when {
                                        prefs.machineStepKg < 0.25 -> 0.25
                                        prefs.machineStepKg < 0.5 -> 0.5
                                        prefs.machineStepKg < 2.5 -> (prefs.machineStepKg + 0.5).coerceAtMost(20.0)
                                        else -> (prefs.machineStepKg + 2.5).coerceAtMost(20.0)
                                    }
                                    onSetMachineStep(next)
                                },
                                modifier = Modifier.testTag("machine_step_stepper")
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        PrefSwitchRow(
                            title = "${strings.bilboAutoDeloadLabel} (−${UnitConverter.formatDecimalInput(UnitConverter.kgToDisplay(prefs.bilboIncrementKg, prefs.weightUnit))} ${prefs.weightUnit.symbol})",
                            subtitle = if (isEs) "Reinicia el ciclo automáticamente al bajar de 15 reps" else "Automatically resets the cycle when reps drop below 15",
                            checked = prefs.bilboDeloadEnabled,
                            onCheckedChange = onSetBilboDeload
                        )
                    }

                    // Horario silencioso con selector de hora real
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        PrefSwitchRow(
                            title = if (isEs) "Horario silencioso (${prefs.quietHours.formatRange()})" else "Quiet hours (${prefs.quietHours.formatRange()})",
                            subtitle = if (isEs) "No enviar recordatorios en esta franja" else "Silence reminders during this window",
                            checked = prefs.quietHours.enabled,
                            onCheckedChange = { onSetQuietHours(prefs.quietHours.copy(enabled = it)) }
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    openTimePicker(prefs.quietHours.startHour, prefs.quietHours.startMinute) { h, m ->
                                        onSetQuietHours(prefs.quietHours.copy(startHour = h, startMinute = m))
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("pick_quiet_start_btn")
                            ) {
                                Text(if (isEs) "Inicio ${"%02d:%02d".format(prefs.quietHours.startHour, prefs.quietHours.startMinute)}" else "Start ${"%02d:%02d".format(prefs.quietHours.startHour, prefs.quietHours.startMinute)}")
                            }
                            OutlinedButton(
                                onClick = {
                                    openTimePicker(prefs.quietHours.endHour, prefs.quietHours.endMinute) { h, m ->
                                        onSetQuietHours(prefs.quietHours.copy(endHour = h, endMinute = m))
                                    }
                                },
                                modifier = Modifier.weight(1f).testTag("pick_quiet_end_btn")
                            ) {
                                Text(if (isEs) "Fin ${"%02d:%02d".format(prefs.quietHours.endHour, prefs.quietHours.endMinute)}" else "End ${"%02d:%02d".format(prefs.quietHours.endHour, prefs.quietHours.endMinute)}")
                            }
                        }
                    }

                    // Reloj/Salud sync
                    StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                        PrefSwitchRow(
                            title = if (isEs) "Sincronizar reloj/salud al abrir" else "Sync watch/health on open",
                            checked = prefs.wearablesSyncOnOpen,
                            onCheckedChange = onSetWearablesSyncOnOpen
                        )
                    }
                }
            }

            // 4. Bandeja de notificaciones in-app
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isEs) "Bandeja (${inbox.count { !it.isRead }} sin leer)" else "Inbox (${inbox.count { !it.isRead }} unread)", style = MaterialTheme.typography.titleMedium)
                    Row {
                        TextButton(onClick = onMarkAllRead) { Text(if (isEs) "Leer todo" else "Read all") }
                        TextButton(onClick = onClearInbox) { Text(if (isEs) "Vaciar" else "Clear") }
                    }
                }
                if (inbox.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = tokens.mutedText, modifier = Modifier.size(16.dp))
                        Text(if (isEs) "Sin notificaciones recientes." else "No recent notifications.", style = MaterialTheme.typography.bodySmall, color = tokens.mutedText)
                    }
                } else {
                    inbox.take(10).forEach { n ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (n.isRead) FontWeight.Normal else FontWeight.Bold))
                                Text(n.body, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = { onRemoveNotification(n.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = strings.deleteCd, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // 5. Ayuda y asistente inicial
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onRelaunchOnboarding, modifier = Modifier.weight(1f).testTag("relaunch_onboarding_btn")) {
                        Text(if (isEs) "Configurar plan" else "Setup plan")
                    }
                    OutlinedButton(onClick = onOpenGuide, modifier = Modifier.weight(1f)) {
                        Text(if (isEs) "Guía rápida" else "Quick guide")
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * GDPR Privacy & Data Center with all 8 operations.
 */
@Composable
fun DrawerPrivacyCenterScreen(
    language: AppLanguage,
    privacySummary: Map<String, Int>,
    onRefreshSummary: () -> Unit,
    onFlushOutbox: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteCategory: (String) -> Unit,
    onDiscardOutbox: () -> Unit,
    onClearCache: () -> Unit,
    onRevokeHealthConsent: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    val strings = LocalAppStrings.current
    var pendingConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    LaunchedEffect(Unit) { onRefreshSummary() }

    Column(modifier = Modifier.fillMaxSize()) {
        DrawerSubHeader(
            title = if (isEs) "Centro de Privacidad (RGPD)" else "Privacy Center (GDPR)",
            subtitle = if (isEs) "Control total de tus datos locales y en la nube" else "Full control over local & cloud data",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isEs) "Resumen de datos almacenados" else "Stored data summary", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = onRefreshSummary) { Icon(Icons.Default.Refresh, contentDescription = strings.refreshCd) }
                }
                Spacer(Modifier.height(6.dp))
                val items = listOf(
                    "workouts" to (if (isEs) "Entrenos" else "Workouts"),
                    "routines" to (if (isEs) "Rutinas" else "Routines"),
                    "cardio" to (if (isEs) "Cardio" else "Cardio"),
                    "measurements" to (if (isEs) "Medidas" else "Measurements"),
                    "photos" to (if (isEs) "Fotos progreso" else "Progress photos"),
                    "wearables" to (if (isEs) "Health Connect" else "Health Connect"),
                    "outbox_pending" to (if (isEs) "Cola offline pendiente" else "Pending offline queue")
                )
                items.forEach { (key, label) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${privacySummary[key] ?: 0}", style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }

            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Text(if (isEs) "Sincronización y Exportación" else "Sync & Export", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onFlushOutbox, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Volcar cola offline ahora" else "Flush offline queue now")
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON")
                    }
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV (Hevy)")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (isEs) "El JSON exportado omite/redacta push_tokens y credenciales. El CSV incluye UTF-8 BOM."
                    else "Exported JSON omits/redacts push_tokens & credentials. CSV includes UTF-8 BOM.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Text(if (isEs) "Borrado por categoría" else "Delete by category", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                listOf(
                    "workouts" to (if (isEs) "Entrenos y PRs" else "Workouts & PRs"),
                    "routines" to (if (isEs) "Rutinas" else "Routines"),
                    "cardio" to (if (isEs) "Cardio" else "Cardio"),
                    "measurements" to (if (isEs) "Medidas corporales" else "Body measurements"),
                    "photos" to (if (isEs) "Fotos de progreso" else "Progress photos")
                ).forEach { (cat, label) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { pendingConfirm = label to { onDeleteCategory(cat) } }) {
                            Text(if (isEs) "Borrar" else "Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = LocalGymLogColors.current.hairline)
                OutlinedButton(onClick = { pendingConfirm = (if (isEs) "Cola pendiente" else "Pending queue") to onDiscardOutbox }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isEs) "Descartar cola pendiente" else "Discard pending outbox")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { pendingConfirm = (if (isEs) "Caché local" else "Local cache") to onClearCache }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isEs) "Limpiar caché local" else "Clear local cache")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { pendingConfirm = (if (isEs) "Consentimiento Health Connect" else "Health Connect consent") to onRevokeHealthConsent }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Revocar consentimiento de salud (Art. 9 RGPD)" else "Revoke health consent (GDPR Art. 9)")
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { pendingConfirm = (if (isEs) "Cuenta completa" else "Full account") to onDeleteAccount },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isEs) "Eliminar cuenta permanentemente" else "Permanently delete account")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    pendingConfirm?.let { (label, action) ->
        ConfirmDialog(
            title = if (isEs) "Confirmar borrado" else "Confirm deletion",
            body = if (isEs) "¿Seguro que deseas eliminar: $label? Esta acción no se puede deshacer." else "Delete $label? This cannot be undone.",
            confirmLabel = if (isEs) "Eliminar" else "Delete",
            cancelLabel = if (isEs) "Cancelar" else "Cancel",
            isDestructive = true,
            onConfirm = { action(); pendingConfirm = null },
            onDismiss = { pendingConfirm = null }
        )
    }
}

@Composable
fun DrawerWearablesScreen(
    language: AppLanguage,
    wearables: List<WearableDailyEntity>,
    healthConsentAccepted: Boolean,
    healthConnectStatus: HealthConnectStatus = HealthConnectStatus.UNAVAILABLE,
    healthConnectPermissions: Set<String> = emptySet(),
    lastSyncedEpochMs: Long = 0L,
    onSetConsent: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val context = LocalContext.current
    val latest = wearables.firstOrNull()
    var showHealthRationale by remember { mutableStateOf(false) }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(healthConnectPermissions)) {
            onSetConsent(true)
            onSyncNow()
        } else {
            onShowMessage(strings.healthConnectPermDenied)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DrawerSubHeader(
            title = if (isEs) "Wearables y Health Connect" else "Wearables & Health Connect",
            subtitle = if (isEs) "Recuperación, sueño, pasos y FC" else "Recovery, sleep, steps & HR",
            onBack = onBack
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(if (isEs) "Estado de conexión" else "Connection status", style = MaterialTheme.typography.titleMedium)
                    }
                    when (healthConnectStatus) {
                        // «Conectado» solo con datos de verdad: tener el
                        // consentimiento marcado y seguir ofreciendo «Conectar
                        // permisos» era la incoherencia que se veía en pantalla.
                        HealthConnectStatus.AVAILABLE -> if (latest != null) {
                            PillBadge(
                                text = strings.healthConnectConnected,
                                containerColor = tokens.cardioContainer,
                                contentColor = tokens.cardio
                            )
                        }
                        HealthConnectStatus.UPDATE_REQUIRED -> PillBadge(
                            text = if (isEs) "Actualizar" else "Update",
                            containerColor = tokens.warningContainer,
                            contentColor = tokens.warning
                        )
                        HealthConnectStatus.UNAVAILABLE -> PillBadge(
                            text = if (isEs) "No disponible" else "Unavailable",
                            containerColor = tokens.glass3,
                            contentColor = tokens.mutedText
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                PrefSwitchRow(
                    title = if (isEs) "Consentimiento explícito Health Connect (RGPD Art. 9)" else "Explicit Health Connect consent (GDPR Art. 9)",
                    checked = healthConsentAccepted,
                    onCheckedChange = onSetConsent,
                    testTag = "hc_consent_switch"
                )
                Spacer(Modifier.height(8.dp))
                when (healthConnectStatus) {
                    HealthConnectStatus.UNAVAILABLE -> {
                        Text(
                            strings.healthConnectUnavailable,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("hc_unavailable_text")
                        )
                    }
                    HealthConnectStatus.UPDATE_REQUIRED -> {
                        Text(
                            strings.healthConnectUpdateRequired,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                if (runCatching { context.startActivity(market) }.isFailure) {
                                    runCatching { context.startActivity(web) }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("update_hc_button")
                        ) {
                            Text(if (isEs) "Actualizar Health Connect" else "Update Health Connect")
                        }
                    }
                    HealthConnectStatus.AVAILABLE -> {
                        Text(
                            strings.healthConnectRationale,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            // Sin consentimiento no hay nada que sincronizar: el
                            // único camino es conceder permisos. Con él, el botón
                            // pasa a ser «Sincronizar» y no se ofrecen los dos.
                            if (!healthConsentAccepted) {
                                Button(
                                    onClick = { showHealthRationale = true },
                                    modifier = Modifier.weight(1f).testTag("connect_hc_button")
                                ) {
                                    Text(strings.healthConnectConnect)
                                }
                            } else if (healthConnectPermissions.isNotEmpty()) {
                                Button(
                                    onClick = { hcPermissionLauncher.launch(healthConnectPermissions) },
                                    modifier = Modifier.weight(1f).testTag("connect_hc_button")
                                ) {
                                    Text(strings.healthConnectConnect)
                                }
                            }
                            OutlinedButton(
                                onClick = onSyncNow,
                                enabled = healthConsentAccepted,
                                modifier = Modifier.weight(1f).testTag("sync_hc_button")
                            ) {
                                Text(strings.healthConnectSync)
                            }
                        }
                    }
                }
            }
            if (latest != null) {
                StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                    Text(DateUtil.formatDisplayDate(latest.dateIso, language), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text("${if (isEs) "Pasos" else "Steps"}: ${latest.steps}", style = MonoNumericStyle)
                    // «487 min» se lee como un dato roto; en horas y minutos se
                    // lee como lo que es (8 h 7 min).
                    Text("${if (isEs) "Sueño" else "Sleep"}: ${DateUtil.formatMinutesAsHours(latest.sleepMinutes ?: 0, language)}", style = MonoNumericStyle)
                    Text("${if (isEs) "FC reposo" else "Resting HR"}: ${latest.restingHr ?: 0} bpm", style = MonoNumericStyle)
                    Spacer(Modifier.height(6.dp))
                    // Hora de la última sincronización: sin ella, «ayer sin hora»
                    // no permitía saber si los datos estaban frescos (issue #126).
                    Text(
                        "${strings.lastSyncedLabel}: ${if (lastSyncedEpochMs > 0) DateUtil.formatTimestamp(lastSyncedEpochMs) else strings.neverSynced}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("hc_last_synced")
                    )
                }
            }
        }
    }

    if (showHealthRationale) {
        AlertDialog(
            onDismissRequest = { showHealthRationale = false },
            containerColor = tokens.glass3,
            shape = RoundedCornerShape(14.dp),
            title = { Text(strings.healthConnectTitle) },
            text = { Text(strings.healthConnectRationale) },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        showHealthRationale = false
                        onSetConsent(true)
                        if (healthConnectPermissions.isNotEmpty()) {
                            hcPermissionLauncher.launch(healthConnectPermissions)
                        }
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showHealthRationale = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun DrawerUsageGuideScreen(
    language: AppLanguage,
    onMarkSeen: () -> Unit,
    onBack: () -> Unit
) {
    val isEs = language == AppLanguage.ES
    LaunchedEffect(Unit) { onMarkSeen() }
    val sections = if (isEs) listOf(
        "Offline-First y Sincronización" to "Cada serie, rutina y medida se guarda primero en Room local y se encola en la outbox para subirse al recuperar red, sin perder datos.",
        "Rutinas Separadas por Días" to "Organiza tu semana con pestañas Día 1, Día 2... La app resalta el próximo día según tu historial y siempre te permite iniciar un entreno libre.",
        "Método Bilbo vs Doble Progresión" to "En Bilbo haces 1 serie explosiva (si superas 15 reps sube la carga). En Doble Progresión subes reps hasta el tope del rango y solo subes peso si RPE < 9,5.",
        "Motor de Sugerencia de Peso Segura" to "Ajusta la carga según orden en sesión, fatiga muscular semanal, cardio en 72h, fase (Sobrecarga/Mantenimiento/Descarga -12,5%) y los discos reales de tu equipo.",
        "Superseries y Smart Scrolling" to "Agrupa ejercicios en superserie y registra series ágilmente con notas por ejercicio y nota global de sesión.",
        "Calculadoras y Récords Reales" to "Usa la calculadora de discos por lado. Los PRs exigen referencia previa, descartan calentamientos y superan el umbral mínimo antes de lanzar el confeti.",
        "Privacidad RGPD Art. 9" to "Tus datos de salud son tuyos: puedes exportar en JSON/CSV (Hevy), borrar categorías sueltas, revocar Health Connect o eliminar tu cuenta cuando quieras."
    ) else listOf(
        "Offline-First & Sync" to "Every set, routine and body log saves locally to Room first and queues in the outbox until connectivity returns.",
        "Day-Split Routines" to "Organize training with Day 1, Day 2 tabs. The next due day highlights automatically, with free workout always one tap away.",
        "Bilbo vs Double Progression" to "Bilbo uses 1 explosive set (>15 reps increases load). Double Progression pushes reps to the ceiling and only adds weight when RPE < 9.5.",
        "Safe Weight Engine" to "Scales load using exercise order, weekly muscle fatigue, 72h cardio, training phase (Overload/Maintenance/Deload -12.5%) and real gym plates.",
        "Supersets & Notes" to "Group exercises into supersets and log both per-exercise notes and overall session notes seamlessly.",
        "Calculators & Strict PRs" to "Calculate exact plates per side. PRs require prior baseline, ignore warmups and beat the noise threshold before triggering confetti.",
        "GDPR Art. 9 Privacy" to "Your health data stays yours: export JSON/CSV (Hevy), delete individual categories, revoke Health Connect or delete your account anytime."
    )

    Column(modifier = Modifier.fillMaxSize()) {
        DrawerSubHeader(
            title = if (isEs) "Guía de uso" else "Usage Guide",
            subtitle = if (isEs) "Cómo sacar el máximo partido a GymLog" else "Getting the most out of GymLog",
            onBack = onBack
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            sections.forEach { (title, body) ->
                StudioCard(tier = GlassTier.T2, contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}


