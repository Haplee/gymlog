package com.franvi.gymlog.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.AuthSession
import com.franvi.gymlog.domain.EffortScale
import com.franvi.gymlog.domain.InAppNotification
import com.franvi.gymlog.domain.OneRmFormula
import com.franvi.gymlog.domain.QuietHours
import com.franvi.gymlog.domain.ReminderTimes
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.TrainingPhase
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.gymLogDataStore: DataStore<Preferences> by preferencesDataStore(name = "gymlog_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val language = stringPreferencesKey("language")
        val themeMode = stringPreferencesKey("theme_mode")
        val accentPalette = stringPreferencesKey("accent_palette")
        val soundChimeEnabled = booleanPreferencesKey("sound_chime_enabled")
        val weightUnit = stringPreferencesKey("weight_unit")
        val showWarmupSets = booleanPreferencesKey("show_warmup_sets")
        val restTimerSeconds = intPreferencesKey("rest_timer_seconds")
        val restAutoStart = booleanPreferencesKey("rest_auto_start")
        val restByExerciseEnabled = booleanPreferencesKey("rest_by_exercise_enabled")
        val restBySetEnabled = booleanPreferencesKey("rest_by_set_enabled")
        val autoFillWeights = booleanPreferencesKey("auto_fill_weights")
        val availablePlatesKg = stringPreferencesKey("available_plates_kg")
        val dumbbellStepKg = doublePreferencesKey("dumbbell_step_kg")
        val machineStepKg = doublePreferencesKey("machine_step_kg")
        val oneRmFormula = stringPreferencesKey("one_rm_formula")
        val effortScale = stringPreferencesKey("effort_scale")
        val trainingPhase = stringPreferencesKey("training_phase")
        val weeklyFrequency = intPreferencesKey("weekly_frequency")
        val wearablesSyncOnOpen = booleanPreferencesKey("wearables_sync_on_open")
        val keepScreenAwake = booleanPreferencesKey("keep_screen_awake")
        val guideSeen = booleanPreferencesKey("guide_seen")
        val bilboIncrementKg = doublePreferencesKey("bilbo_increment_kg")
        val bilboDeloadEnabled = booleanPreferencesKey("bilbo_deload_enabled")
        val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
        val remindersEnabled = booleanPreferencesKey("reminders_enabled")
        val reminderHour = intPreferencesKey("reminder_hour")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val streakHour = intPreferencesKey("streak_reminder_hour")
        val streakMinute = intPreferencesKey("streak_reminder_minute")
        val summaryHour = intPreferencesKey("summary_reminder_hour")
        val summaryMinute = intPreferencesKey("summary_reminder_minute")
        val summaryWeekday = intPreferencesKey("summary_weekday")
        val quietEnabled = booleanPreferencesKey("quiet_hours_enabled")
        val quietStartHour = intPreferencesKey("quiet_start_hour")
        val quietStartMinute = intPreferencesKey("quiet_start_minute")
        val quietEndHour = intPreferencesKey("quiet_end_hour")
        val quietEndMinute = intPreferencesKey("quiet_end_minute")
        val healthConsentAccepted = booleanPreferencesKey("health_consent_accepted")
        val onboardingCompleted = booleanPreferencesKey("onboarding_completed")
        val isOfflineGuest = booleanPreferencesKey("is_offline_guest")
        val privacyAnalyticsEnabled = booleanPreferencesKey("privacy_analytics_enabled")
        val displayName = stringPreferencesKey("display_name")
        val avatarUri = stringPreferencesKey("avatar_uri")
        val trainingGoal = stringPreferencesKey("training_goal")
        val appIconStyle = stringPreferencesKey("app_icon_style")
        val lastSyncedMs = longPreferencesKey("last_synced_ms")
        val lastWeightPromptDismissedIso = stringPreferencesKey("last_weight_prompt_dismissed_iso")
        val activeWorkoutDraftJson = stringPreferencesKey("active_workout_draft_json")
        val activeRoutineId = stringPreferencesKey("active_routine_id")
        val activeRoutineSelectedAtMs = longPreferencesKey("active_routine_selected_at_ms")
        val inAppNotificationsJson = stringPreferencesKey("in_app_notifications_json")

        val authUserId = stringPreferencesKey("auth_user_id")
        val authEmail = stringPreferencesKey("auth_email")
        val authAccessToken = stringPreferencesKey("auth_access_token")
        val authRefreshToken = stringPreferencesKey("auth_refresh_token")
        val authExpiresAt = longPreferencesKey("auth_expires_at")
        val pkceCodeVerifier = stringPreferencesKey("auth_pkce_code_verifier")
    }

    val preferencesFlow: Flow<UserPreferences> = context.gymLogDataStore.data.map { p ->
        val rHour = p[Keys.reminderHour] ?: 18
        val rMin = p[Keys.reminderMinute] ?: 0
        UserPreferences(
            language = AppLanguage.fromCode(p[Keys.language]),
            themeMode = ThemeMode.fromKey(p[Keys.themeMode]),
            accentPalette = AccentPalette.fromKey(p[Keys.accentPalette]),
            soundChimeEnabled = p[Keys.soundChimeEnabled] ?: true,
            weightUnit = WeightUnit.fromKey(p[Keys.weightUnit]),
            showWarmupSets = p[Keys.showWarmupSets] ?: true,
            restTimerSeconds = p[Keys.restTimerSeconds] ?: 90,
            restAutoStart = p[Keys.restAutoStart] ?: true,
            restByExerciseEnabled = p[Keys.restByExerciseEnabled] ?: true,
            restBySetEnabled = p[Keys.restBySetEnabled] ?: false,
            autoFillWeights = p[Keys.autoFillWeights] ?: true,
            availablePlatesKg = p[Keys.availablePlatesKg] ?: "25,20,15,10,5,2.5,1.25",
            dumbbellStepKg = p[Keys.dumbbellStepKg] ?: 2.0,
            machineStepKg = p[Keys.machineStepKg] ?: 5.0,
            oneRmFormula = OneRmFormula.fromKey(p[Keys.oneRmFormula]),
            effortScale = EffortScale.fromKey(p[Keys.effortScale]),
            trainingPhase = TrainingPhase.fromKey(p[Keys.trainingPhase]),
            weeklyFrequency = (p[Keys.weeklyFrequency] ?: 4).coerceIn(1, 7),
            wearablesSyncOnOpen = p[Keys.wearablesSyncOnOpen] ?: false,
            keepScreenAwake = p[Keys.keepScreenAwake] ?: true,
            guideSeen = p[Keys.guideSeen] ?: false,
            bilboIncrementKg = p[Keys.bilboIncrementKg] ?: 2.5,
            bilboDeloadEnabled = p[Keys.bilboDeloadEnabled] ?: true,
            notificationsEnabled = p[Keys.notificationsEnabled] ?: false,
            remindersEnabled = p[Keys.remindersEnabled] ?: false,
            reminderHour = rHour,
            reminderMinute = rMin,
            reminderTimes = ReminderTimes(
                routineHour = rHour,
                routineMinute = rMin,
                streakHour = p[Keys.streakHour] ?: 20,
                streakMinute = p[Keys.streakMinute] ?: 30,
                summaryHour = p[Keys.summaryHour] ?: 19,
                summaryMinute = p[Keys.summaryMinute] ?: 0,
                summaryWeekday = (p[Keys.summaryWeekday] ?: 7).coerceIn(1, 7)
            ),
            quietHours = QuietHours(
                enabled = p[Keys.quietEnabled] ?: true,
                startHour = p[Keys.quietStartHour] ?: 22,
                startMinute = p[Keys.quietStartMinute] ?: 30,
                endHour = p[Keys.quietEndHour] ?: 7,
                endMinute = p[Keys.quietEndMinute] ?: 30
            ),
            healthConsentAccepted = p[Keys.healthConsentAccepted] ?: false,
            onboardingCompleted = p[Keys.onboardingCompleted] ?: false,
            isOfflineGuest = p[Keys.isOfflineGuest] ?: false,
            privacyAnalyticsEnabled = p[Keys.privacyAnalyticsEnabled] ?: false,
            displayName = p[Keys.displayName] ?: "",
            avatarUri = p[Keys.avatarUri] ?: "",
            trainingGoal = p[Keys.trainingGoal] ?: "hypertrophy",
            appIconStyle = p[Keys.appIconStyle] ?: "default",
            lastSyncedEpochMs = p[Keys.lastSyncedMs] ?: 0L,
            lastWeightPromptDismissedIso = p[Keys.lastWeightPromptDismissedIso] ?: "",
            activeWorkoutDraftJson = p[Keys.activeWorkoutDraftJson] ?: "",
            activeRoutineId = p[Keys.activeRoutineId] ?: "",
            activeRoutineSelectedAtMs = p[Keys.activeRoutineSelectedAtMs] ?: 0L
        )
    }

    val notificationsInboxFlow: Flow<List<InAppNotification>> = context.gymLogDataStore.data.map { p ->
        decodeNotifications(p[Keys.inAppNotificationsJson].orEmpty())
    }

    val sessionFlow: Flow<AuthSession> = context.gymLogDataStore.data.map { p ->
        AuthSession(
            userId = p[Keys.authUserId] ?: "",
            email = p[Keys.authEmail] ?: "",
            accessToken = TokenCipher.decrypt(p[Keys.authAccessToken] ?: ""),
            refreshToken = TokenCipher.decrypt(p[Keys.authRefreshToken] ?: ""),
            expiresAtEpochSec = p[Keys.authExpiresAt] ?: 0L
        )
    }

    suspend fun setLanguage(language: AppLanguage) { context.gymLogDataStore.edit { it[Keys.language] = language.code } }
    suspend fun setThemeMode(mode: ThemeMode) { context.gymLogDataStore.edit { it[Keys.themeMode] = mode.key } }
    suspend fun setAccentPalette(palette: AccentPalette) { context.gymLogDataStore.edit { it[Keys.accentPalette] = palette.key } }
    suspend fun setSoundChimeEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.soundChimeEnabled] = enabled } }
    suspend fun setWeightUnit(unit: WeightUnit) { context.gymLogDataStore.edit { it[Keys.weightUnit] = unit.key } }
    suspend fun setShowWarmupSets(show: Boolean) { context.gymLogDataStore.edit { it[Keys.showWarmupSets] = show } }
    suspend fun setRestTimerSeconds(seconds: Int) { context.gymLogDataStore.edit { it[Keys.restTimerSeconds] = seconds.coerceIn(15, 600) } }
    suspend fun setRestAutoStart(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.restAutoStart] = enabled } }
    suspend fun setRestByExerciseEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.restByExerciseEnabled] = enabled } }
    suspend fun setRestBySetEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.restBySetEnabled] = enabled } }
    suspend fun setAutoFillWeights(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.autoFillWeights] = enabled } }
    suspend fun setAvailablePlatesKg(csv: String) { context.gymLogDataStore.edit { it[Keys.availablePlatesKg] = csv.trim() } }
    suspend fun setDumbbellStepKg(step: Double) { context.gymLogDataStore.edit { it[Keys.dumbbellStepKg] = step.coerceIn(0.5, 10.0) } }
    suspend fun setMachineStepKg(step: Double) { context.gymLogDataStore.edit { it[Keys.machineStepKg] = step.coerceIn(0.5, 20.0) } }
    suspend fun setOneRmFormula(formula: OneRmFormula) { context.gymLogDataStore.edit { it[Keys.oneRmFormula] = formula.key } }
    suspend fun setEffortScale(scale: EffortScale) { context.gymLogDataStore.edit { it[Keys.effortScale] = scale.key } }
    suspend fun setTrainingPhase(phase: TrainingPhase) { context.gymLogDataStore.edit { it[Keys.trainingPhase] = phase.key } }
    suspend fun setWeeklyFrequency(days: Int) { context.gymLogDataStore.edit { it[Keys.weeklyFrequency] = days.coerceIn(1, 7) } }
    suspend fun setWearablesSyncOnOpen(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.wearablesSyncOnOpen] = enabled } }
    suspend fun setKeepScreenAwake(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.keepScreenAwake] = enabled } }
    suspend fun setGuideSeen(seen: Boolean) { context.gymLogDataStore.edit { it[Keys.guideSeen] = seen } }
    suspend fun setBilboIncrementKg(inc: Double) { context.gymLogDataStore.edit { it[Keys.bilboIncrementKg] = inc.coerceIn(1.0, 10.0) } }
    suspend fun setBilboDeloadEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.bilboDeloadEnabled] = enabled } }
    suspend fun setNotificationsEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.notificationsEnabled] = enabled } }
    suspend fun setRemindersEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.remindersEnabled] = enabled } }
    suspend fun setAppIconStyle(style: String) { context.gymLogDataStore.edit { it[Keys.appIconStyle] = style } }
    suspend fun setHealthConsentAccepted(accepted: Boolean) { context.gymLogDataStore.edit { it[Keys.healthConsentAccepted] = accepted } }
    suspend fun setPrivacyAnalyticsEnabled(enabled: Boolean) { context.gymLogDataStore.edit { it[Keys.privacyAnalyticsEnabled] = enabled } }
    suspend fun setAvatarUri(uri: String) { context.gymLogDataStore.edit { it[Keys.avatarUri] = uri } }
    suspend fun setLastWeightPromptDismissedIso(dateIso: String) { context.gymLogDataStore.edit { it[Keys.lastWeightPromptDismissedIso] = dateIso } }
    suspend fun setActiveWorkoutDraftJson(json: String) { context.gymLogDataStore.edit { it[Keys.activeWorkoutDraftJson] = json } }
    suspend fun setActiveRoutineId(routineId: String, selectedAtMs: Long = System.currentTimeMillis()) {
        context.gymLogDataStore.edit {
            it[Keys.activeRoutineId] = routineId.trim()
            it[Keys.activeRoutineSelectedAtMs] = if (routineId.isBlank()) 0L else selectedAtMs
        }
    }
    suspend fun updateLastSynced(epochMs: Long) { context.gymLogDataStore.edit { it[Keys.lastSyncedMs] = epochMs } }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.gymLogDataStore.edit {
            it[Keys.reminderHour] = hour.coerceIn(0, 23)
            it[Keys.reminderMinute] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setReminderTimes(times: ReminderTimes) {
        context.gymLogDataStore.edit {
            it[Keys.reminderHour] = times.routineHour.coerceIn(0, 23)
            it[Keys.reminderMinute] = times.routineMinute.coerceIn(0, 59)
            it[Keys.streakHour] = times.streakHour.coerceIn(0, 23)
            it[Keys.streakMinute] = times.streakMinute.coerceIn(0, 59)
            it[Keys.summaryHour] = times.summaryHour.coerceIn(0, 23)
            it[Keys.summaryMinute] = times.summaryMinute.coerceIn(0, 59)
            it[Keys.summaryWeekday] = times.summaryWeekday.coerceIn(1, 7)
        }
    }

    suspend fun setQuietHours(quietHours: QuietHours) {
        context.gymLogDataStore.edit {
            it[Keys.quietEnabled] = quietHours.enabled
            it[Keys.quietStartHour] = quietHours.startHour.coerceIn(0, 23)
            it[Keys.quietStartMinute] = quietHours.startMinute.coerceIn(0, 59)
            it[Keys.quietEndHour] = quietHours.endHour.coerceIn(0, 23)
            it[Keys.quietEndMinute] = quietHours.endMinute.coerceIn(0, 59)
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.gymLogDataStore.edit { it[Keys.onboardingCompleted] = completed }
    }

    suspend fun continueOffline(displayName: String = "", goal: String = "hypertrophy") {
        context.gymLogDataStore.edit {
            it[Keys.onboardingCompleted] = true
            it[Keys.isOfflineGuest] = true
            if (displayName.isNotBlank()) it[Keys.displayName] = displayName.trim()
            if (goal.isNotBlank()) it[Keys.trainingGoal] = goal.trim()
        }
    }

    suspend fun saveSession(session: AuthSession, displayName: String? = null, goal: String? = null) {
        context.gymLogDataStore.edit {
            it[Keys.authUserId] = session.userId
            it[Keys.authEmail] = session.email
            it[Keys.authAccessToken] = TokenCipher.encrypt(session.accessToken)
            it[Keys.authRefreshToken] = TokenCipher.encrypt(session.refreshToken)
            it[Keys.authExpiresAt] = session.expiresAtEpochSec
            it[Keys.onboardingCompleted] = true
            it[Keys.isOfflineGuest] = false
            if (!displayName.isNullOrBlank()) it[Keys.displayName] = displayName.trim()
            if (!goal.isNullOrBlank()) it[Keys.trainingGoal] = goal.trim()
        }
    }

    suspend fun clearSession() {
        context.gymLogDataStore.edit {
            it[Keys.authUserId] = ""
            it[Keys.authEmail] = ""
            it[Keys.authAccessToken] = ""
            it[Keys.authRefreshToken] = ""
            it[Keys.authExpiresAt] = 0L
            it[Keys.pkceCodeVerifier] = ""
            it[Keys.isOfflineGuest] = false
        }
    }

    suspend fun setPkceCodeVerifier(verifier: String) {
        context.gymLogDataStore.edit {
            it[Keys.pkceCodeVerifier] = if (verifier.isBlank()) "" else TokenCipher.encrypt(verifier)
        }
    }

    suspend fun getPkceCodeVerifier(): String {
        val raw = context.gymLogDataStore.data.first()[Keys.pkceCodeVerifier].orEmpty()
        if (raw.isBlank()) return ""
        return TokenCipher.decrypt(raw)
    }

    suspend fun clearPkceCodeVerifier() {
        context.gymLogDataStore.edit { it[Keys.pkceCodeVerifier] = "" }
    }

    suspend fun updateProfileMeta(displayName: String, goal: String) {
        context.gymLogDataStore.edit {
            it[Keys.displayName] = displayName.trim()
            it[Keys.trainingGoal] = goal.trim()
        }
    }

    suspend fun addNotification(item: InAppNotification) {
        context.gymLogDataStore.edit { p ->
            val current = decodeNotifications(p[Keys.inAppNotificationsJson].orEmpty()).toMutableList()
            current.add(0, item)
            p[Keys.inAppNotificationsJson] = encodeNotifications(current.take(60))
        }
    }

    suspend fun markNotificationRead(id: String) {
        context.gymLogDataStore.edit { p ->
            val updated = decodeNotifications(p[Keys.inAppNotificationsJson].orEmpty())
                .map { if (it.id == id) it.copy(isRead = true) else it }
            p[Keys.inAppNotificationsJson] = encodeNotifications(updated)
        }
    }

    suspend fun markAllNotificationsRead() {
        context.gymLogDataStore.edit { p ->
            val updated = decodeNotifications(p[Keys.inAppNotificationsJson].orEmpty())
                .map { it.copy(isRead = true) }
            p[Keys.inAppNotificationsJson] = encodeNotifications(updated)
        }
    }

    suspend fun removeNotification(id: String) {
        context.gymLogDataStore.edit { p ->
            val updated = decodeNotifications(p[Keys.inAppNotificationsJson].orEmpty()).filterNot { it.id == id }
            p[Keys.inAppNotificationsJson] = encodeNotifications(updated)
        }
    }

    suspend fun clearNotifications() {
        context.gymLogDataStore.edit { it[Keys.inAppNotificationsJson] = "[]" }
    }

    private fun encodeNotifications(items: List<InAppNotification>): String {
        val arr = JSONArray()
        items.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("body", n.body)
                put("category", n.category)
                put("ts", n.timestampMs)
                put("read", n.isRead)
            })
        }
        return arr.toString()
    }

    private fun decodeNotifications(raw: String): List<InAppNotification> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                InAppNotification(
                    id = obj.optString("id"),
                    title = obj.optString("title"),
                    body = obj.optString("body"),
                    category = obj.optString("category", "info"),
                    timestampMs = obj.optLong("ts", System.currentTimeMillis()),
                    isRead = obj.optBoolean("read", false)
                )
            }
        }.getOrDefault(emptyList())
    }
}

