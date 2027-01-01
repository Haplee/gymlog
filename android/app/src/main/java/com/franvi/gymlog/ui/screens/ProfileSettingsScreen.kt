package com.franvi.gymlog.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.BodyMeasurementEntity
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.AuthSession
import com.franvi.gymlog.domain.BulkWeightParser
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.i18n.LocalAppStrings
import com.franvi.gymlog.ui.components.AstryxAmbientBox
import com.franvi.gymlog.ui.components.AstryxPillChip
import com.franvi.gymlog.ui.components.BodyWeightTrendChart
import com.franvi.gymlog.ui.components.ConfirmDialog
import com.franvi.gymlog.ui.components.GlassTier
import com.franvi.gymlog.ui.components.LanguageTogglePill
import com.franvi.gymlog.ui.components.PageHeader
import com.franvi.gymlog.ui.components.PillBadge
import com.franvi.gymlog.ui.components.SectionTitle
import com.franvi.gymlog.ui.components.StudioCard
import com.franvi.gymlog.ui.theme.LocalGymLogColors
import com.franvi.gymlog.ui.theme.MonoNumericStyle
import com.franvi.gymlog.ui.viewmodel.UiSyncState

@Composable
fun ProfileSettingsScreen(
    prefs: UserPreferences,
    session: AuthSession,
    isSupabaseConfigured: Boolean,
    syncState: UiSyncState,
    outboxCount: Int,
    exerciseCount: Int,
    routineCount: Int,
    workoutCount: Int,
    bodyMeasurements: List<BodyMeasurementEntity>,
    latestWearable: WearableDailyEntity?,
    healthConnectStatus: HealthConnectStatus,
    healthConnectPermissions: Set<String>,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onUnitChange: (WeightUnit) -> Unit,
    onRestTimerChange: (Int) -> Unit,
    onBilboIncrementChange: (Double) -> Unit,
    onBilboDeloadChange: (Boolean) -> Unit,
    onRemindersChange: (Boolean) -> Unit,
    onHealthConsentChange: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSaveBodyMeasurement: (String, Double, Double?, Double?, String) -> Unit,
    onDeleteBodyMeasurement: (String) -> Unit,
    onBulkImportWeights: (String) -> Unit,
    onSyncHealthConnect: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentBottomPadding: Dp = 96.dp
) {
    val strings = LocalAppStrings.current
    val tokens = LocalGymLogColors.current
    val context = LocalContext.current

    var showBodyDialog by remember { mutableStateOf(false) }
    var showBulkImportDialog by remember { mutableStateOf(false) }
    var showHealthRationale by remember { mutableStateOf(false) }
    var measurementPendingDelete by remember { mutableStateOf<BodyMeasurementEntity?>(null) }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(healthConnectPermissions)) {
            onHealthConsentChange(true)
            onSyncHealthConnect()
        } else {
            onShowMessage(strings.healthConnectPermDenied)
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onRemindersChange(true) else onShowMessage(strings.notifDeniedHint)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = tokens.borderStrong,
        focusedContainerColor = tokens.glass1,
        unfocusedContainerColor = tokens.glass1
    )

    AstryxAmbientBox(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PageHeader(
                    title = strings.profileTitle,
                    trailing = { LanguageTogglePill(current = prefs.language, onSelect = onLanguageChange) }
                )
            }

            // Identity + Supabase Cloud Sync Card
            item {
                StudioCard(
                    tier = GlassTier.T2,
                    borderColor = if (session.isSignedIn && isSupabaseConfigured) tokens.success.copy(alpha = 0.35f) else tokens.borderStrong
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(tokens.accentSoft)
                                    .border(1.dp, tokens.accentBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                val initials = (prefs.displayName.ifBlank { session.email.substringBefore("@") })
                                    .take(2).uppercase().ifBlank { "GL" }
                                Text(initials, style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
                            }
                            Column {
                                Text(
                                    text = prefs.displayName.ifBlank { if (session.isSignedIn) session.email.substringBefore("@") else strings.guestModeBadge },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = session.email.ifBlank { strings.cloudSyncTitle },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        PillBadge(
                            text = when {
                                !isSupabaseConfigured -> strings.awaitingConfig
                                session.isSignedIn -> strings.synced
                                else -> strings.offlineMode
                            },
                            containerColor = if (session.isSignedIn && isSupabaseConfigured) tokens.successContainer else tokens.warningContainer,
                            contentColor = if (session.isSignedIn && isSupabaseConfigured) tokens.success else tokens.warning,
                            icon = when {
                                session.isSignedIn && isSupabaseConfigured -> Icons.Default.CloudDone
                                isSupabaseConfigured -> Icons.Default.CloudUpload
                                else -> Icons.Default.CloudOff
                            }
                        )
                    }
                    if (!isSupabaseConfigured) {
                        Spacer(Modifier.height(8.dp))
                        Text(strings.supabaseNotConfiguredHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProfileStatColumn(strings.exercisesCountLabel, "$exerciseCount")
                        ProfileStatColumn(strings.routinesCountLabel, "$routineCount")
                        ProfileStatColumn(strings.workoutsCountLabel, "$workoutCount")
                        ProfileStatColumn(strings.outboxCountLabel, "$outboxCount", highlight = outboxCount > 0)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${strings.lastSyncedLabel}: ${if (prefs.lastSyncedEpochMs > 0) DateUtil.formatTimestamp(prefs.lastSyncedEpochMs) else strings.neverSynced}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.mutedText
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (session.isSignedIn) {
                            Button(
                                onClick = onSyncNow,
                                enabled = syncState !is UiSyncState.Syncing,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("sync_now_button")
                            ) {
                                if (syncState is UiSyncState.Syncing) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.syncNow, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp)) { Text(strings.signOut) }
                        } else {
                            Button(
                                onClick = onOpenSignIn,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_signin_button")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.signInToSync, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    if (syncState is UiSyncState.Error) {
                        Spacer(Modifier.height(6.dp))
                        Text(syncState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Body Measurements Card + Recent Entries
            item {
                StudioCard(tier = GlassTier.T2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.MonitorWeight, contentDescription = null, tint = tokens.cardio, modifier = Modifier.size(18.dp))
                            Text(strings.bodyTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = { showBulkImportDialog = true }, modifier = Modifier.testTag("bulk_import_button")) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.bulkImport)
                        }
                    }
                    if (bodyMeasurements.isEmpty()) {
                        Text(strings.bodyEmptyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val ordered = bodyMeasurements.sortedBy { it.dateIso }
                        val latest = ordered.last()
                        Text(
                            text = UnitConverter.formatWeight(latest.weightKg, prefs.weightUnit) +
                                (latest.bodyFatPct?.let { " · $it ${strings.fatShort}" } ?: "") +
                                (latest.muscleMassKg?.let { " · ${UnitConverter.formatWeight(it, prefs.weightUnit)} ${strings.muscleShort}" } ?: ""),
                            style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold, color = tokens.cardio)
                        )
                        Spacer(Modifier.height(8.dp))
                        BodyWeightTrendChart(weightsKg = ordered.map { it.weightKg }, labels = ordered.map { DateUtil.formatDisplayDate(it.dateIso, prefs.language) }, unit = prefs.weightUnit)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showBodyDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("log_measurement_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.logMeasurement, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (bodyMeasurements.isNotEmpty()) {
                item { SectionTitle(title = strings.measurementsHistoryTitle) }
                items(bodyMeasurements.take(5), key = { "bm_${it.dateIso}" }) { m ->
                    StudioCard(tier = GlassTier.T1, contentPadding = 10.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(UnitConverter.formatWeight(m.weightKg, prefs.weightUnit), style = MonoNumericStyle.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = tokens.cardio))
                                Text(
                                    DateUtil.formatDisplayDate(m.dateIso, prefs.language) + (m.bodyFatPct?.let { " · $it%" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { measurementPendingDelete = m }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(17.dp), tint = tokens.mutedText)
                            }
                        }
                    }
                }
            }

            // Health Connect Card
            item {
                StudioCard(tier = GlassTier.T2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = tokens.cardio, modifier = Modifier.size(18.dp))
                            Text(strings.healthConnectTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        if (latestWearable != null) {
                            PillBadge(text = strings.healthConnectConnected, containerColor = tokens.cardioContainer, contentColor = tokens.cardio)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (healthConnectStatus != HealthConnectStatus.AVAILABLE) {
                        Text(strings.healthConnectUnavailable, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(strings.healthConnectRationale, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (!prefs.healthConsentAccepted) showHealthRationale = true
                                    else hcPermissionLauncher.launch(healthConnectPermissions)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("profile_connect_hc_button")
                            ) { Text(strings.healthConnectConnect) }
                            OutlinedButton(onClick = onSyncHealthConnect, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp).testTag("profile_sync_hc_button")) {
                                Text(strings.healthConnectSync)
                            }
                        }
                    }
                }
            }

            // Preferences Card with Sleek Astryx Pill Chips
            item {
                StudioCard(tier = GlassTier.T2) {
                    Text(strings.settingsTitle, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(strings.unitsSetting, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WeightUnit.entries.forEach { u ->
                            AstryxPillChip(label = u.symbol.uppercase(), selected = prefs.weightUnit == u, onClick = { onUnitChange(u) }, modifier = Modifier.testTag("unit_${u.key}"))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(strings.themeSetting, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            AstryxPillChip(label = strings.themeLabel(mode), selected = prefs.themeMode == mode, onClick = { onThemeChange(mode) }, modifier = Modifier.testTag("theme_${mode.key}"))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(strings.restSetting, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(60, 90, 120, 180).forEach { sec ->
                            AstryxPillChip(label = "${sec}s", selected = prefs.restTimerSeconds == sec, onClick = { onRestTimerChange(sec) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(strings.bilboIncSetting, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1.25, 2.5, 5.0).forEach { inc ->
                            AstryxPillChip(
                                label = "+${UnitConverter.formatDecimalInput(UnitConverter.kgToDisplay(inc, prefs.weightUnit))} ${prefs.weightUnit.symbol}",
                                selected = prefs.bilboIncrementKg == inc,
                                onClick = { onBilboIncrementChange(inc) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(thickness = 1.dp, color = tokens.hairline)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.bilboDeloadSetting, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.bilboDeloadEnabled, onCheckedChange = onBilboDeloadChange)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.remindersSetting, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = prefs.remindersEnabled,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onRemindersChange(true)
                                    else notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else onRemindersChange(enable)
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.consentHealthSetting, style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = prefs.healthConsentAccepted, onCheckedChange = onHealthConsentChange)
                    }
                }
            }
        }
    }

    if (showBodyDialog) {
        var dateIso by remember { mutableStateOf(DateUtil.todayIso()) }
        var weight by remember { mutableStateOf("") }
        var fat by remember { mutableStateOf("") }
        var muscle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBodyDialog = false },
            containerColor = tokens.glass3,
            shape = RoundedCornerShape(14.dp),
            title = { Text(strings.logMeasurement) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text(strings.dateFormatHint) }, singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors)
                    OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("${strings.weightBodyLabel} (${prefs.weightUnit.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors)
                    OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text(strings.bodyFatLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors)
                    OutlinedTextField(value = muscle, onValueChange = { muscle = it }, label = { Text("${strings.muscleMassLabel} (${prefs.weightUnit.symbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, shape = RoundedCornerShape(10.dp), colors = fieldColors)
                }
            },
            confirmButton = {
                Button(
                    shape = RoundedCornerShape(8.dp),
                    onClick = {
                        val w = UnitConverter.parseDecimalInput(weight)
                        if (w != null && w > 0) {
                            val kg = UnitConverter.displayToKg(w, prefs.weightUnit)
                            val mKg = UnitConverter.parseDecimalInput(muscle)?.let { UnitConverter.displayToKg(it, prefs.weightUnit) }
                            onSaveBodyMeasurement(dateIso.trim(), kg, UnitConverter.parseDecimalInput(fat), mKg, "")
                            showBodyDialog = false
                        }
                    }
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showBodyDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showBulkImportDialog) {
        var raw by remember { mutableStateOf("") }
        val existingDates = remember(bodyMeasurements) { bodyMeasurements.map { it.dateIso }.toSet() }
        val previewCount = remember(raw, existingDates) { BulkWeightParser.parseGapsOnly(raw, existingDates).size }
        AlertDialog(
            onDismissRequest = { showBulkImportDialog = false },
            containerColor = tokens.glass3,
            shape = RoundedCornerShape(14.dp),
            title = { Text(strings.bulkImportTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.bulkImportHint, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = raw, onValueChange = { raw = it }, minLines = 4, maxLines = 6, shape = RoundedCornerShape(10.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    Text("$previewCount ${strings.bulkImportPreview}", style = MaterialTheme.typography.labelSmall, color = tokens.cardio)
                }
            },
            confirmButton = {
                Button(shape = RoundedCornerShape(8.dp), onClick = { onBulkImportWeights(raw); showBulkImportDialog = false }, enabled = previewCount > 0) {
                    Text(strings.save)
                }
            },
            dismissButton = { TextButton(onClick = { showBulkImportDialog = false }) { Text(strings.cancel) } }
        )
    }

    measurementPendingDelete?.let { m ->
        ConfirmDialog(
            title = strings.delete,
            body = strings.deleteMeasurementConfirm,
            confirmLabel = strings.delete,
            cancelLabel = strings.cancel,
            isDestructive = true,
            onConfirm = { onDeleteBodyMeasurement(m.dateIso); measurementPendingDelete = null },
            onDismiss = { measurementPendingDelete = null }
        )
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
                        onHealthConsentChange(true)
                        hcPermissionLauncher.launch(healthConnectPermissions)
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showHealthRationale = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun ProfileStatColumn(label: String, value: String, highlight: Boolean = false) {
    val tokens = LocalGymLogColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MonoNumericStyle.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlight) tokens.warning else MaterialTheme.colorScheme.onSurface
            )
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
    }
}
