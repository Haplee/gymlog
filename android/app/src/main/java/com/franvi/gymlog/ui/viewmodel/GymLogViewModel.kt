package com.franvi.gymlog.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.BodyMeasurementEntity
import com.franvi.gymlog.data.local.CardioSessionEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.ExerciseGoalEntity
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.ProgressPhotoEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.data.remote.SupabaseConfig
import com.franvi.gymlog.data.repository.AuthRepository
import com.franvi.gymlog.data.repository.GymLogRepository
import com.franvi.gymlog.data.repository.WorkoutSaveResult
import com.franvi.gymlog.i18n.stringsFor
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.AuthSession
import com.franvi.gymlog.domain.EffortScale
import com.franvi.gymlog.domain.InAppNotification
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.OneRmFormula
import com.franvi.gymlog.domain.QuietHours
import com.franvi.gymlog.domain.ReminderTimes
import com.franvi.gymlog.domain.RoutineTemplate
import com.franvi.gymlog.domain.SetType
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.TrainingPhase
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WeightUnit
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.franvi.gymlog.domain.CardioFatigueInput
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.EffectiveLoadCalculator
import com.franvi.gymlog.domain.PrEvaluationEngine
import com.franvi.gymlog.domain.PrecedingBlockSummary
import com.franvi.gymlog.domain.WearableFatigueInput
import com.franvi.gymlog.domain.WeightSuggestion
import com.franvi.gymlog.domain.WeightSuggestionEngine
import com.franvi.gymlog.ui.components.PrCelebrationEvent
import java.util.UUID

data class DraftSet(
    val id: String = UUID.randomUUID().toString(),
    val exerciseId: String,
    val weightInput: String = "",
    val repsInput: String = "",
    val durationInput: String = "",
    val mode: String = "reps", // "reps" | "time"
    val rirInput: String = "",
    val rpeInput: String = "",
    val isWarmup: Boolean = false,
    val setType: SetType = SetType.NORMAL,
    val completed: Boolean = false,
    val isPr: Boolean = false,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val durationSeconds: Int? = null,
    val perSide: Boolean = false
) {
    val isTimeMode: Boolean get() = mode == "time"
    val estOneRmKg: Double get() = if (!isTimeMode && weightKg > 0 && reps > 0) OneRmCalculator.epley(weightKg, reps) else 0.0
}

data class ActiveExerciseBlock(
    val exerciseId: String,
    val sets: List<DraftSet>,
    val lastSessionSummary: String = "",
    val suggestedLoadKg: Double = 0.0,
    val targetReps: Int = 10,
    val blockType: String = "strength",
    val perSide: Boolean = false,
    val supersetId: String? = null,
    val notes: String = "",
    val restSeconds: Int = 90,
    val weightSuggestion: WeightSuggestion? = null
)

data class ActiveWorkoutDraft(
    val title: String = "",
    val startedAtMs: Long = System.currentTimeMillis(),
    val routineId: String? = null,
    val notes: String = "",
    val rating: Int? = null,
    val blocks: List<ActiveExerciseBlock> = emptyList()
) {
    val totalVolumeKg: Double
        get() = blocks.flatMap { it.sets }
            .filter { it.completed && !it.isWarmup }
            .sumOf { it.weightKg * it.reps }

    val completedCount: Int
        get() = blocks.flatMap { it.sets }.count { it.completed }
}

data class RestTimerState(
    val totalSeconds: Int = 90,
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false,
    val isVisible: Boolean = false,
    val blockIndex: Int? = null,
    /** Momento de arranque de este descanso; 0 si no hay descanso activo.
     *  Sirve de clave única por inicio para efectos de UI (p. ej. permisos
     *  de alarma): isVisible no vuelve a false al terminar el descanso. */
    val startedAtMs: Long = 0L
)

sealed interface UiSyncState {
    data object Idle : UiSyncState
    data object Syncing : UiSyncState
    data class Success(val pushed: Int) : UiSyncState
    data class Error(val message: String) : UiSyncState
}

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data object RecoverySent : AuthUiState
    data class Error(val message: String) : AuthUiState
}

class GymLogViewModel(
    private val repo: GymLogRepository
) : ViewModel() {

    private val authRepository = AuthRepository(repo)

    val preferences: StateFlow<UserPreferences> = repo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val session: StateFlow<AuthSession> = repo.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthSession())

    val exercises: StateFlow<List<ExerciseEntity>> = repo.exercisesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workouts: StateFlow<List<WorkoutEntity>> = repo.workoutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workoutSets: StateFlow<List<WorkoutSetEntity>> = repo.workoutSetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalRecords: StateFlow<List<PersonalRecordEntity>> = repo.personalRecordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val goals: StateFlow<List<ExerciseGoalEntity>> = repo.goalsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bilboCycles: StateFlow<List<BilboCycleEntity>> = repo.bilboCyclesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = repo.routinesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routineBlocks: StateFlow<List<RoutineBlockEntity>> = repo.routineBlocksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cardioSessions: StateFlow<List<CardioSessionEntity>> = repo.cardioFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bodyMeasurements: StateFlow<List<BodyMeasurementEntity>> = repo.bodyMeasurementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wearables: StateFlow<List<WearableDailyEntity>> = repo.wearablesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progressPhotos: StateFlow<List<ProgressPhotoEntity>> = repo.progressPhotosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val outboxCount: StateFlow<Int> = repo.outboxCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _activeWorkout = MutableStateFlow<ActiveWorkoutDraft?>(null)
    val activeWorkout: StateFlow<ActiveWorkoutDraft?> = _activeWorkout.asStateFlow()

    private val _isWorkoutMinimized = MutableStateFlow(false)
    val isWorkoutMinimized: StateFlow<Boolean> = _isWorkoutMinimized.asStateFlow()

    val notificationsInbox: StateFlow<List<InAppNotification>> = repo.notificationsInbox
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _privacySummary = MutableStateFlow<Map<String, Int>>(emptyMap())
    val privacySummary: StateFlow<Map<String, Int>> = _privacySummary.asStateFlow()

    private val _restTimer = MutableStateFlow(RestTimerState())
    val restTimer: StateFlow<RestTimerState> = _restTimer.asStateFlow()

    private val _syncState = MutableStateFlow<UiSyncState>(UiSyncState.Idle)
    val syncState: StateFlow<UiSyncState> = _syncState.asStateFlow()

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _savedSummary = MutableStateFlow<WorkoutSaveResult?>(null)
    val savedSummary: StateFlow<WorkoutSaveResult?> = _savedSummary.asStateFlow()

    private val _prCelebration = MutableStateFlow<PrCelebrationEvent?>(null)
    val prCelebration: StateFlow<PrCelebrationEvent?> = _prCelebration.asStateFlow()

    private val _showAuthModal = MutableStateFlow(false)
    val showAuthModal: StateFlow<Boolean> = _showAuthModal.asStateFlow()

    private val _guestSessionActive = MutableStateFlow(false)
    val guestSessionActive: StateFlow<Boolean> = _guestSessionActive.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _openBrowserEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openBrowserEvents: SharedFlow<String> = _openBrowserEvents.asSharedFlow()

    private val _restAlarmEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val restAlarmEvents: SharedFlow<Unit> = _restAlarmEvents.asSharedFlow()

    private val _recoveredDraftBanner = MutableStateFlow(false)
    val recoveredDraftBanner: StateFlow<Boolean> = _recoveredDraftBanner.asStateFlow()

    fun dismissPrCelebration() { _prCelebration.value = null }
    fun dismissRecoveredDraftBanner() { _recoveredDraftBanner.value = false }
    fun minimizeWorkout() { if (_activeWorkout.value != null) _isWorkoutMinimized.value = true }
    fun resumeWorkout() { if (_activeWorkout.value != null) _isWorkoutMinimized.value = false }

    private var timerJob: Job? = null

    val isSupabaseConfigured: Boolean get() = SupabaseConfig.isConfigured
    val healthConnectPermissions: Set<String> get() = repo.healthConnect.readPermissions
    fun healthConnectStatus(): HealthConnectStatus = repo.healthConnectStatus()

    init {
        viewModelScope.launch {
            repo.ensureSeedExercises()
            // Restore mid-session draft if user left an active workout
            val savedJson = repo.prefs.preferencesFlow.first().activeWorkoutDraftJson
            if (savedJson.isNotBlank() && _activeWorkout.value == null) {
                val restored = decodeDraft(savedJson)
                if (restored != null && restored.blocks.isNotEmpty()) {
                    _activeWorkout.value = restored
                    _recoveredDraftBanner.value = true
                }
            }
        }
        viewModelScope.launch {
            _activeWorkout.collect { draft ->
                val encoded = draft?.let { encodeDraft(it) }.orEmpty()
                repo.setActiveWorkoutDraftJson(encoded)
            }
        }
        // Auto-sync once per launch when signed in: pulls the signed-in user's OWN cloud
        // data (workouts, sets, routines) into local Room so History & stats are current
        // without a manual sync. The repository pull is scoped by p_user_id, so each user
        // only ever loads their own records. Silent: no snackbar, just Syncing -> Idle.
        viewModelScope.launch {
            var didAutoSync = false
            session.collect { s ->
                if (s.isSignedIn && !didAutoSync) {
                    didAutoSync = true
                    _syncState.value = UiSyncState.Syncing
                    runCatching { repo.syncAll() }
                    _syncState.value = UiSyncState.Idle
                }
            }
        }
    }

    private fun encodeDraft(draft: ActiveWorkoutDraft): String = runCatching {
        val root = JSONObject()
        root.put("title", draft.title)
        root.put("startedAtMs", draft.startedAtMs)
        root.put("routineId", draft.routineId ?: JSONObject.NULL)
        root.put("notes", draft.notes)
        root.put("rating", draft.rating ?: JSONObject.NULL)
        val blocksArr = JSONArray()
        draft.blocks.forEach { b ->
            val bo = JSONObject()
            bo.put("exerciseId", b.exerciseId)
            bo.put("targetReps", b.targetReps)
            bo.put("blockType", b.blockType)
            bo.put("perSide", b.perSide)
            bo.put("supersetId", b.supersetId ?: JSONObject.NULL)
            bo.put("restSeconds", b.restSeconds)
            val setsArr = JSONArray()
            b.sets.forEach { s ->
                val so = JSONObject()
                so.put("id", s.id)
                so.put("weightInput", s.weightInput)
                so.put("repsInput", s.repsInput)
                so.put("durationInput", s.durationInput)
                so.put("mode", s.mode)
                so.put("rirInput", s.rirInput)
                so.put("rpeInput", s.rpeInput)
                so.put("isWarmup", s.isWarmup)
                so.put("setType", s.setType.key)
                so.put("completed", s.completed)
                so.put("weightKg", s.weightKg)
                so.put("reps", s.reps)
                so.put("durationSeconds", s.durationSeconds ?: JSONObject.NULL)
                so.put("perSide", s.perSide)
                setsArr.put(so)
            }
            bo.put("sets", setsArr)
            blocksArr.put(bo)
        }
        root.put("blocks", blocksArr)
        root.toString()
    }.getOrDefault("")

    private fun decodeDraft(raw: String): ActiveWorkoutDraft? = runCatching {
        val root = JSONObject(raw)
        val blocksArr = root.optJSONArray("blocks") ?: return null
        val blocks = (0 until blocksArr.length()).map { i ->
            val bo = blocksArr.getJSONObject(i)
            val exId = bo.getString("exerciseId")
            val setsArr = bo.optJSONArray("sets") ?: JSONArray()
            val sets = (0 until setsArr.length()).map { j ->
                val so = setsArr.getJSONObject(j)
                DraftSet(
                    id = so.optString("id", UUID.randomUUID().toString()),
                    exerciseId = exId,
                    weightInput = so.optString("weightInput"),
                    repsInput = so.optString("repsInput"),
                    durationInput = so.optString("durationInput"),
                    mode = so.optString("mode", "reps"),
                    rirInput = so.optString("rirInput"),
                    rpeInput = so.optString("rpeInput"),
                    isWarmup = so.optBoolean("isWarmup", false),
                    setType = SetType.fromKey(so.optString("setType", "normal")),
                    completed = so.optBoolean("completed", false),
                    weightKg = so.optDouble("weightKg", 0.0),
                    reps = so.optInt("reps", 0),
                    durationSeconds = if (so.isNull("durationSeconds")) null else so.optInt("durationSeconds"),
                    perSide = so.optBoolean("perSide", false)
                )
            }
            ActiveExerciseBlock(
                exerciseId = exId,
                sets = sets,
                targetReps = bo.optInt("targetReps", 10),
                blockType = bo.optString("blockType", "strength"),
                perSide = bo.optBoolean("perSide", false),
                supersetId = if (bo.isNull("supersetId")) null else bo.optString("supersetId"),
                restSeconds = bo.optInt("restSeconds", 90).coerceIn(15, 600)
            )
        }
        ActiveWorkoutDraft(
            title = root.optString("title"),
            startedAtMs = root.optLong("startedAtMs", System.currentTimeMillis()),
            routineId = if (root.isNull("routineId")) null else root.optString("routineId"),
            notes = root.optString("notes"),
            rating = if (root.isNull("rating")) null else root.optInt("rating"),
            blocks = blocks
        )
    }.getOrNull()

    // ---- Auth ----
    fun openAuthModal() { _showAuthModal.value = true; _authState.value = AuthUiState.Idle }
    fun closeAuthModal() { _showAuthModal.value = false; _authState.value = AuthUiState.Idle }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthUiState.Loading
            repo.signIn(email, password)
                .onSuccess {
                    _authState.value = AuthUiState.Idle
                    _showAuthModal.value = false
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Sesión iniciada con Supabase" else "Signed in with Supabase")
                }
                .onFailure { err ->
                    _authState.value = AuthUiState.Error(mapAuthError(err.message))
                }
        }
    }

    fun signUp(email: String, password: String, displayName: String, goal: String) {
        viewModelScope.launch {
            _authState.value = AuthUiState.Loading
            repo.signUp(email, password, displayName, goal)
                .onSuccess {
                    _authState.value = AuthUiState.Idle
                    _showAuthModal.value = false
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Cuenta creada en Supabase" else "Supabase account created")
                }
                .onFailure { err ->
                    _authState.value = AuthUiState.Error(mapAuthError(err.message))
                }
        }
    }

    fun continueOffline(displayName: String = "", goal: String = "hypertrophy") {
        viewModelScope.launch {
            repo.continueOffline(displayName, goal)
            _guestSessionActive.value = true
            _showAuthModal.value = false
        }
    }

    fun recoverPassword(email: String) {
        viewModelScope.launch {
            _authState.value = AuthUiState.Loading
            repo.recoverPassword(email)
                .onSuccess {
                    _authState.value = AuthUiState.RecoverySent
                }
                .onFailure { err ->
                    _authState.value = AuthUiState.Error(mapAuthError(err.message))
                }
        }
    }

    fun startGoogleSignIn() {
        val strings = stringsFor(preferences.value.language)
        viewModelScope.launch {
            _authState.value = AuthUiState.Loading
            authRepository.prepareGoogleAuthorizeUrl()
                .onSuccess { authorizeUrl ->
                    _authState.value = AuthUiState.Idle
                    _openBrowserEvents.tryEmit(authorizeUrl)
                }
                .onFailure {
                    _authState.value = AuthUiState.Error(strings.errorGoogleProveedor)
                }
        }
    }

    fun onGoogleAuthCodeReceived(code: String) {
        val strings = stringsFor(preferences.value.language)
        viewModelScope.launch {
            _authState.value = AuthUiState.Loading
            authRepository.signInWithGoogleCode(code)
                .onSuccess {
                    _authState.value = AuthUiState.Idle
                    _showAuthModal.value = false
                    emitMessage(
                        if (preferences.value.language == AppLanguage.ES) "Sesion iniciada con Google"
                        else "Signed in with Google"
                    )
                }
                .onFailure { err ->
                    _authState.value = AuthUiState.Error(
                        when (err.message) {
                            "GOOGLE_AUTH_CANCELLED" -> strings.errorGoogleCancelado
                            "NETWORK_ERROR" -> strings.errorGoogleSinConexion
                            else -> strings.errorGoogleProveedor
                        }
                    )
                }
        }
    }

    fun onGoogleAuthError(error: String) {
        val strings = stringsFor(preferences.value.language)
        val normalized = error.lowercase()
        val message = when {
            normalized.contains("cancel") || normalized.contains("access_denied") -> strings.errorGoogleCancelado
            normalized.contains("network") || normalized.contains("offline") || normalized.contains("connection") -> strings.errorGoogleSinConexion
            else -> strings.errorGoogleProveedor
        }
        _authState.value = AuthUiState.Error(message)
    }

    fun clearAuthState() { _authState.value = AuthUiState.Idle }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _guestSessionActive.value = false
            _showAuthModal.value = false
            _authState.value = AuthUiState.Idle
            _savedSummary.value = null
            _prCelebration.value = null
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Sesión cerrada" else "Signed out")
        }
    }

    private fun mapAuthError(raw: String?): String = when {
        raw == "SUPABASE_NOT_CONFIGURED" ->
            if (preferences.value.language == AppLanguage.ES)
                "Añade SUPABASE_URL y SUPABASE_ANON_KEY en el panel de Secrets."
            else
                "Add SUPABASE_URL and SUPABASE_ANON_KEY in the Secrets panel."
        raw == "CONFIRM_EMAIL" ->
            if (preferences.value.language == AppLanguage.ES)
                "Cuenta creada. Revisa tu correo para confirmar antes de iniciar sesión."
            else
                "Account created. Confirm your email before signing in."
        else -> raw?.take(140) ?: "Error"
    }

    // ---- Sync ----
    fun syncNow() {
        viewModelScope.launch {
            _syncState.value = UiSyncState.Syncing
            val summary = repo.syncAll()
            _syncState.value = when (summary.message) {
                "OK" -> {
                    val es = preferences.value.language == AppLanguage.ES
                        emitMessage(
                            if (es) "Sync OK · ${summary.pulledExercises} ejerc., ${summary.pulledRoutines} rutinas, ${summary.pulledWorkouts} entrenos"
                            else "Synced · ${summary.pulledExercises} exercises, ${summary.pulledRoutines} routines, ${summary.pulledWorkouts} workouts"
                        )
                    UiSyncState.Success(summary.pushed + summary.pulledRoutines + summary.pulledExercises)
                }
                "SUPABASE_NOT_CONFIGURED" -> UiSyncState.Error(
                    if (preferences.value.language == AppLanguage.ES) "Claves Supabase pendientes en Secrets"
                    else "Supabase keys missing in Secrets"
                )
                "NOT_SIGNED_IN" -> UiSyncState.Error(
                    if (preferences.value.language == AppLanguage.ES) "Inicia sesión para sincronizar"
                    else "Sign in to sync"
                )
                else -> UiSyncState.Error(
                    if (preferences.value.language == AppLanguage.ES) "${summary.failed} elementos fallaron"
                    else "${summary.failed} items failed"
                )
            }
            delay(3500)
            if (_syncState.value !is UiSyncState.Syncing) {
                _syncState.value = UiSyncState.Idle
            }
        }
    }

    // ---- Active Workout Flow ----
    fun startFreeWorkout(title: String = "") {
        _activeWorkout.value = ActiveWorkoutDraft(
            title = title,
            startedAtMs = System.currentTimeMillis()
        )
    }

    fun startWorkoutWithExercise(exerciseId: String) {
        val ex = exercises.value.firstOrNull { it.id == exerciseId }
        val title = ex?.displayName(preferences.value.language).orEmpty()
        _activeWorkout.value = ActiveWorkoutDraft(
            title = title,
            startedAtMs = System.currentTimeMillis()
        )
        addExerciseToWorkout(exerciseId)
    }

    fun deleteWorkout(workoutId: String) {
        viewModelScope.launch {
            repo.deleteWorkout(workoutId)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Entrenamiento eliminado" else "Workout deleted")
        }
    }

    fun launchRoutine(
        routine: RoutineEntity,
        blocks: List<RoutineBlockEntity>,
        dayFilter: Int? = null,
        dayLabel: String? = null
    ) {
        viewModelScope.launch {
            val unit = preferences.value.weightUnit
            val selectedBlocks = if (dayFilter != null) {
                blocks.filter { (it.dayOfWeek ?: routine.scheduledDay) == dayFilter }
                    .ifEmpty { blocks }
            } else {
                blocks
            }
            val rawBlocks = selectedBlocks.map { b ->
                // Remote history is keyed by server UUID while routine blocks carry the
                // local catalog id (pub_*/custom-*): resolve before looking up the
                // last session so suggestions and the summary hydrate either way.
                val exerciseId = repo.canonicalExerciseId(b.exerciseId)
                val recent = repo.getRecentSetsForExercise(exerciseId)
                val lastSet = recent.firstOrNull { !it.isWarmup && it.weightKg > 0 && it.reps > 0 }
                val summary = if (lastSet != null) {
                    "${com.franvi.gymlog.domain.UnitConverter.formatWeight(lastSet.weightKg, unit)} × ${lastSet.reps}"
                } else ""
                val initialSetType = when (b.blockType) {
                    "bilbo" -> SetType.BILBO
                    "amrap" -> SetType.AMRAP
                    else -> SetType.NORMAL
                }
                val initialMode = if (b.blockType == "timed_test" || (b.targetDurationSec ?: 0) > 0) "time" else "reps"
                val initialDurationStr = b.targetDurationSec?.takeIf { it > 0 }?.toString().orEmpty()
                ActiveExerciseBlock(
                    exerciseId = exerciseId,
                    sets = (1..b.targetSets.coerceIn(1, 8)).map {
                        DraftSet(
                            exerciseId = exerciseId,
                            setType = initialSetType,
                            mode = initialMode,
                            durationInput = initialDurationStr,
                            durationSeconds = b.targetDurationSec?.takeIf { it > 0 },
                            perSide = b.perSide
                        )
                    },
                    lastSessionSummary = summary,
                    targetReps = WeightSuggestionEngine.parseTargetReps(b.targetReps),
                    blockType = b.blockType,
                    perSide = b.perSide,
                    supersetId = b.supersetId,
                    notes = b.notes,
                    restSeconds = b.restSeconds.coerceIn(15, 600)
                )
            }
            val resolvedTitle = if (!dayLabel.isNullOrBlank()) "${routine.name} · $dayLabel" else routine.name
            val baseDraft = ActiveWorkoutDraft(
                title = resolvedTitle,
                startedAtMs = System.currentTimeMillis(),
                routineId = routine.id,
                blocks = rawBlocks
            )
            _activeWorkout.value = recomputeSuggestions(baseDraft, prefillEmptyWeights = true)
        }
    }

    fun updateWorkoutTitle(title: String) {
        _activeWorkout.update { it?.copy(title = title) }
    }

    fun addExerciseToWorkout(exerciseId: String) = addExercisesToWorkout(listOf(exerciseId))

    fun addExercisesToWorkout(exerciseIds: List<String>) {
        if (exerciseIds.isEmpty()) return
        if (_activeWorkout.value == null) startFreeWorkout()
        viewModelScope.launch {
            val unit = preferences.value.weightUnit
            val newBlocks = exerciseIds.map { rawExerciseId ->
                // Same canonical-id rule as launchRoutine: history, Bilbo cycles and
                // suggestions all key off the server UUID when the catalog has one.
                val exerciseId = repo.canonicalExerciseId(rawExerciseId)
                val recent = repo.getRecentSetsForExercise(exerciseId)
                val bilbo = bilboCycles.value.firstOrNull { it.exerciseId == exerciseId }
                val lastSet = recent.firstOrNull { !it.isWarmup && it.weightKg > 0 && it.reps > 0 }
                val summary = if (lastSet != null) {
                    "${com.franvi.gymlog.domain.UnitConverter.formatWeight(lastSet.weightKg, unit)} × ${lastSet.reps}"
                } else ""
                val initialSets = if (bilbo != null) {
                    listOf(
                        DraftSet(exerciseId = exerciseId, setType = SetType.BILBO),
                        DraftSet(exerciseId = exerciseId, setType = SetType.NORMAL)
                    )
                } else {
                    listOf(
                        DraftSet(exerciseId = exerciseId),
                        DraftSet(exerciseId = exerciseId),
                        DraftSet(exerciseId = exerciseId)
                    )
                }
                ActiveExerciseBlock(
                    exerciseId = exerciseId,
                    sets = initialSets,
                    lastSessionSummary = summary,
                    targetReps = if (bilbo != null) 18 else 10
                )
            }
            _activeWorkout.update { draft ->
                val combined = (draft ?: ActiveWorkoutDraft()).let { it.copy(blocks = it.blocks + newBlocks) }
                recomputeSuggestions(combined, prefillEmptyWeights = true)
            }
        }
    }

    fun applySuggestedWeight(blockIndex: Int) {
        val unit = preferences.value.weightUnit
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val blocks = draft.blocks.toMutableList()
            val target = blocks[blockIndex]
            val kg = target.suggestedLoadKg
            if (kg <= 0.0) return@update draft
            val display = com.franvi.gymlog.domain.UnitConverter.formatWeight(kg, unit, includeUnit = false)
            blocks[blockIndex] = target.copy(
                sets = target.sets.map { s ->
                    if (s.completed || s.isWarmup) s else s.copy(weightInput = display, weightKg = kg)
                }
            )
            draft.copy(blocks = blocks)
        }
        emitMessage(
            if (preferences.value.language == AppLanguage.ES) "Peso sugerido aplicado"
            else "Suggested weight applied"
        )
    }

    fun removeExerciseFromWorkout(blockIndex: Int) {
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            recomputeSuggestions(draft.copy(blocks = draft.blocks.filterIndexed { i, _ -> i != blockIndex }), prefillEmptyWeights = false)
        }
    }

    fun addSetToBlock(blockIndex: Int) {
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val blocks = draft.blocks.toMutableList()
            val target = blocks[blockIndex]
            val prev = target.sets.lastOrNull()
            blocks[blockIndex] = target.copy(
                sets = target.sets + DraftSet(
                    exerciseId = target.exerciseId,
                    weightInput = prev?.weightInput.orEmpty(),
                    weightKg = prev?.weightKg ?: 0.0,
                    mode = prev?.mode ?: "reps",
                    durationInput = if (prev?.isTimeMode == true) prev.durationInput else "",
                    durationSeconds = if (prev?.isTimeMode == true) prev.durationSeconds else null,
                    setType = if (prev?.setType == SetType.BILBO) SetType.NORMAL else (prev?.setType ?: SetType.NORMAL)
                )
            )
            draft.copy(blocks = blocks)
        }
    }

    fun removeSet(blockIndex: Int, setId: String) {
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val blocks = draft.blocks.toMutableList()
            val target = blocks[blockIndex]
            blocks[blockIndex] = target.copy(sets = target.sets.filterNot { it.id == setId })
            recomputeSuggestions(draft.copy(blocks = blocks), prefillEmptyWeights = false)
        }
    }

    fun updateSet(blockIndex: Int, setId: String, updater: (DraftSet) -> DraftSet) {
        val unit = preferences.value.weightUnit
        val restAutoStart = preferences.value.restAutoStart
        val restByExercise = preferences.value.restByExerciseEnabled
        val defaultRestSeconds = preferences.value.restTimerSeconds
        var triggerTimerSeconds: Int? = null
        var shouldRecompute = false
        var prToCelebrate: PrCelebrationEvent? = null
        val userBw = bodyMeasurements.value.firstOrNull()?.weightKg

        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val blocks = draft.blocks.toMutableList()
            val target = blocks[blockIndex]
            val loadType = exercises.value.firstOrNull { it.id == target.exerciseId }?.loadType ?: "external"
            val historicalBest = historicalBestOneRmFor(target.exerciseId, loadType, userBw)
            val otherSessionBest = draft.blocks
                .flatMap { it.sets }
                .filter { it.exerciseId == target.exerciseId && it.id != setId && it.completed && !it.isWarmup && !it.isTimeMode && it.reps > 0 }
                .maxOfOrNull { s ->
                    val eff = EffectiveLoadCalculator.effectiveLoadKg(loadType, s.weightKg, userBw)
                    if (eff > 0.0) OneRmCalculator.epley(eff, s.reps) else 0.0
                } ?: 0.0

            val newSets = target.sets.map { s ->
                if (s.id != setId) s else {
                    val updated = updater(s)
                    val parsedW = com.franvi.gymlog.domain.UnitConverter.parseDecimalInput(updated.weightInput) ?: 0.0
                    val parsedR = updated.repsInput.toIntOrNull() ?: 0
                    val parsedDur = updated.durationInput.toIntOrNull()?.takeIf { it > 0 }
                    val kg = com.franvi.gymlog.domain.UnitConverter.displayToKg(parsedW, unit)
                    val justCompleted = !s.completed && updated.completed
                    val completionChanged = s.completed != updated.completed
                    if (completionChanged) shouldRecompute = true

                    var isPrSet = updated.isPr && updated.completed && !updated.isWarmup && !updated.isTimeMode
                    if (justCompleted) {
                        if (restAutoStart) {
                            triggerTimerSeconds = if (restByExercise) target.restSeconds else defaultRestSeconds
                        }
                        if (!updated.isTimeMode && parsedR > 0) {
                            val effKg = EffectiveLoadCalculator.effectiveLoadKg(loadType, kg, userBw)
                            val eval = PrEvaluationEngine.evaluate(
                                weightKg = effKg,
                                reps = parsedR,
                                isWarmup = updated.isWarmup,
                                historicalBestOneRmKg = historicalBest,
                                currentSessionBestOneRmKg = otherSessionBest,
                                hasPriorHistory = historicalBest > 0.0
                            )
                            isPrSet = eval.isPr
                            if (eval.isPr) {
                                val exName = exercises.value.firstOrNull { it.id == target.exerciseId }
                                    ?.displayName(preferences.value.language) ?: target.exerciseId
                                // El desglose solo tiene sentido cuando la carga
                                // efectiva suma el peso corporal al levantado.
                                val usaCuerpo = userBw != null && userBw > 0.0 &&
                                    loadType != "external"
                                prToCelebrate = PrCelebrationEvent(
                                    exerciseName = exName,
                                    weightKg = effKg,
                                    reps = parsedR,
                                    newOneRmKg = eval.candidateOneRmKg,
                                    deltaKg = eval.deltaKg,
                                    bodyweightKg = if (usaCuerpo) userBw else null,
                                    addedKg = if (usaCuerpo) kg else null
                                )
                            }
                        } else {
                            isPrSet = false
                        }
                    } else if (!updated.completed || updated.isWarmup || updated.isTimeMode) {
                        isPrSet = false
                    }
                    // Warmup sets preserve rpe/rir/F effort inputs; only PR/1RM/volume/progression ignore them.
                    updated.copy(
                        weightKg = kg,
                        reps = if (updated.isTimeMode) 0 else parsedR,
                        durationSeconds = if (updated.isTimeMode) parsedDur else null,
                        isPr = isPrSet
                    )
                }
            }
            blocks[blockIndex] = target.copy(sets = newSets)
            val updatedDraft = draft.copy(blocks = blocks)
            if (shouldRecompute) recomputeSuggestions(updatedDraft, prefillEmptyWeights = false) else updatedDraft
        }
        prToCelebrate?.let { _prCelebration.value = it }
        triggerTimerSeconds?.let { startRestTimer(it, blockIndex) }
    }

    fun dismissWeeklyWeightPrompt() {
        viewModelScope.launch {
            repo.setLastWeightPromptDismissedIso(DateUtil.todayIso())
        }
    }

    fun saveWeeklyBodyWeight(weightKg: Double) {
        viewModelScope.launch {
            repo.upsertBodyMeasurement(DateUtil.todayIso(), weightKg, null, null, "weekly_checkin")
            repo.setLastWeightPromptDismissedIso(DateUtil.todayIso())
            emitMessage(
                if (preferences.value.language == AppLanguage.ES) "Peso corporal actualizado"
                else "Body weight updated"
            )
        }
    }

    private fun historicalBestOneRmFor(exerciseId: String, loadType: String = "external", userBodyWeightKg: Double? = null): Double {
        val prBest = personalRecords.value
            .filter { it.exerciseId == exerciseId }
            .maxOfOrNull { OneRmCalculator.unified(it.oneRmKg, it.recordType, it.valueNum, it.weightKg, it.reps) } ?: 0.0
        val priorSetsBest = workoutSets.value
            .filter { it.exerciseId == exerciseId && !it.isWarmup && it.reps > 0 }
            .maxOfOrNull { s ->
                val eff = EffectiveLoadCalculator.effectiveLoadKg(loadType, s.weightKg, userBodyWeightKg)
                if (PrEvaluationEngine.isValidCandidate(eff, s.reps, false)) OneRmCalculator.epley(eff, s.reps) else 0.0
            } ?: 0.0
        return maxOf(prBest, priorSetsBest)
    }

    private fun recomputeSuggestions(
        draft: ActiveWorkoutDraft,
        prefillEmptyWeights: Boolean
    ): ActiveWorkoutDraft {
        val unit = preferences.value.weightUnit
        val exById = exercises.value.associateBy { it.id }
        val bilboById = bilboCycles.value.associateBy { it.exerciseId }
        val todayDay = DateUtil.parseEpochDay(DateUtil.todayIso()) ?: 0L
        val workoutDateById = workouts.value.associate { it.id to it.dateIso }
        val workoutFinishedById = workouts.value.associate { it.id to it.finishedAtMs }
        val nowMs = System.currentTimeMillis()

        // Weekly muscle volume (last 7 days) & hours since last hard session per muscle
        val weeklySetsByMuscle = mutableMapOf<String, Int>()
        val latestMsByMuscle = mutableMapOf<String, Long>()
        workoutSets.value.filter { !it.isWarmup && it.completed }.forEach { ws ->
            val dateIso = workoutDateById[ws.workoutId] ?: return@forEach
            val ex = exById[ws.exerciseId] ?: return@forEach
            val mg = ex.muscleGroup
            val day = DateUtil.parseEpochDay(dateIso) ?: return@forEach
            if (todayDay - day in 0L..6L) {
                weeklySetsByMuscle[mg] = (weeklySetsByMuscle[mg] ?: 0) + 1
            }
            val finishedMs = workoutFinishedById[ws.workoutId] ?: 0L
            if (finishedMs > (latestMsByMuscle[mg] ?: 0L)) {
                latestMsByMuscle[mg] = finishedMs
            }
        }

        // Recent cardio (last 72h)
        val recentCardio = cardioSessions.value.mapNotNull { c ->
            val day = DateUtil.parseEpochDay(c.dateIso) ?: return@mapNotNull null
            val diff = (todayDay - day).toInt()
            if (diff in 0..3) {
                CardioFatigueInput(
                    modality = c.modality,
                    durationMinutes = c.durationMinutes,
                    caloriesKcal = c.caloriesKcal,
                    daysAgo = diff
                )
            } else null
        }

        val wearableInput = wearables.value.firstOrNull()?.let { w ->
            WearableFatigueInput(sleepMinutes = w.sleepMinutes, restingHr = w.restingHr, avgHr = w.avgHr)
        }

        val precedingSummaries = mutableListOf<PrecedingBlockSummary>()
        val updatedBlocks = draft.blocks.mapIndexed { idx, block ->
            val ex = exById[block.exerciseId]
            val muscleGroup = ex?.muscleGroup ?: "full_body"
            val equipment = ex?.equipment ?: "barbell"
            val loadType = ex?.loadType ?: "external"
            val userBw = bodyMeasurements.value.firstOrNull()?.weightKg
            val bilbo = bilboById[block.exerciseId]
            val hist1Rm = historicalBestOneRmFor(block.exerciseId, loadType, userBw)
            val lastSet = workoutSets.value
                .filter { it.exerciseId == block.exerciseId && !it.isWarmup && it.reps > 0 }
                .lastOrNull()
            val lastEffectiveKg = lastSet?.let {
                EffectiveLoadCalculator.effectiveLoadKg(loadType, it.weightKg, userBw)
            } ?: 0.0
            val hoursAgo = latestMsByMuscle[muscleGroup]?.takeIf { it > 0L }?.let {
                ((nowMs - it) / 3_600_000L).toInt().coerceAtLeast(0)
            }

            val rawSuggestion = WeightSuggestionEngine.compute(
                targetMuscleGroup = muscleGroup,
                equipment = equipment,
                targetReps = block.targetReps,
                positionIndex = idx,
                precedingBlocks = precedingSummaries.toList(),
                historicalOneRmKg = hist1Rm,
                lastWorkingWeightKg = lastEffectiveKg,
                lastWorkingReps = lastSet?.reps ?: 0,
                bilboWeightKg = bilbo?.currentWeightKg,
                weeklyMuscleSets = weeklySetsByMuscle[muscleGroup] ?: 0,
                hoursSinceSameMuscle = hoursAgo,
                recentCardio = recentCardio,
                wearable = wearableInput
            )
            // For bodyweight_loaded exercises, convert suggested total system load back into external ballast!
            val suggestion = if (loadType == "bodyweight_loaded" && rawSuggestion.hasBaseline && !rawSuggestion.isBilboTarget) {
                rawSuggestion.copy(
                    suggestedWeightKg = EffectiveLoadCalculator.ballastFromTotalKg(
                        loadType, rawSuggestion.suggestedWeightKg, userBw
                    ),
                    baseWeightKg = EffectiveLoadCalculator.ballastFromTotalKg(
                        loadType, rawSuggestion.baseWeightKg, userBw
                    )
                )
            } else rawSuggestion

            // Track this block's fatigue contribution for subsequent exercises
            val completedWorking = block.sets.filter { it.completed && !it.isWarmup }
            val avgRpe = completedWorking.mapNotNull { parseRpeNumeric(it.rpeInput) }
                .takeIf { it.isNotEmpty() }?.average()
            precedingSummaries.add(
                PrecedingBlockSummary(
                    muscleGroup = muscleGroup,
                    completedWorkingSets = completedWorking.size,
                    avgRpe = avgRpe
                )
            )

            val newSets = if (prefillEmptyWeights && suggestion.hasBaseline && suggestion.suggestedWeightKg > 0.0) {
                val displayW = com.franvi.gymlog.domain.UnitConverter.formatWeight(suggestion.suggestedWeightKg, unit, includeUnit = false)
                block.sets.map { s ->
                    if (s.weightInput.isBlank() && !s.completed && !s.isWarmup) {
                        s.copy(weightInput = displayW, weightKg = suggestion.suggestedWeightKg)
                    } else s
                }
            } else block.sets

            block.copy(
                sets = newSets,
                suggestedLoadKg = suggestion.suggestedWeightKg,
                weightSuggestion = suggestion
            )
        }
        return draft.copy(blocks = updatedBlocks)
    }

    fun updateWorkoutNotes(notes: String) {
        _activeWorkout.update { it?.copy(notes = notes) }
    }

    fun updateWorkoutRating(rating: Int?) {
        _activeWorkout.update { it?.copy(rating = rating) }
    }

    fun updateBlockMeta(blockIndex: Int, blockType: String? = null, perSide: Boolean? = null, supersetId: String? = null) {
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val list = draft.blocks.toMutableList()
            val cur = list[blockIndex]
            list[blockIndex] = cur.copy(
                blockType = blockType ?: cur.blockType,
                perSide = perSide ?: cur.perSide,
                supersetId = supersetId ?: cur.supersetId
            )
            draft.copy(blocks = list)
        }
    }

    fun toggleBlockSuperset(blockIndex: Int) {
        _activeWorkout.update { draft ->
            if (draft == null || blockIndex !in draft.blocks.indices) return@update draft
            val list = draft.blocks.toMutableList()
            val cur = list[blockIndex]
            list[blockIndex] = cur.copy(supersetId = if (cur.supersetId == null) "SS-${(blockIndex / 2) + 1}" else null)
            draft.copy(blocks = list)
        }
    }

    fun finishAndSaveWorkout() {
        val draft = _activeWorkout.value ?: return
        val entities = draft.blocks.flatMap { block ->
            block.sets.mapIndexed { idx, s ->
                WorkoutSetEntity(
                    id = s.id,
                    workoutId = "",
                    exerciseId = block.exerciseId,
                    setOrder = idx,
                    weightKg = s.weightKg,
                    reps = if (s.isTimeMode) 0 else s.reps,
                    rir = s.rirInput.replace(',', '.').toDoubleOrNull(),
                    rpe = parseRpeNumeric(s.rpeInput),
                    isWarmup = s.isWarmup,
                    setType = if (s.isWarmup) "normal" else s.setType.key,
                    blockType = block.blockType,
                    perSide = block.perSide || s.perSide,
                    supersetId = block.supersetId,
                    durationSeconds = if (s.isTimeMode) s.durationSeconds else null,
                    completed = s.completed && (if (s.isTimeMode) (s.durationSeconds ?: 0) > 0 else s.reps > 0)
                )
            }
        }
        if (entities.none { it.completed }) {
            emitMessage(
                if (preferences.value.language == AppLanguage.ES) "Marca al menos una serie con repeticiones o tiempo para guardar"
                else "Check off at least one set with reps or time to save"
            )
            return
        }
        viewModelScope.launch {
            val result = repo.saveCompletedWorkout(
                title = draft.title,
                startedAtMs = draft.startedAtMs,
                routineId = draft.routineId,
                notes = draft.notes,
                sets = entities,
                rating = draft.rating
            )
            _activeWorkout.value = null
            _recoveredDraftBanner.value = false
            dismissRestTimer()
            _savedSummary.value = result
        }
    }

    fun dismissSavedSummary() { _savedSummary.value = null }
    fun discardWorkout() { _activeWorkout.value = null; _recoveredDraftBanner.value = false; dismissRestTimer() }

    internal fun parseRpeNumeric(raw: String): Double? =
        if (raw.equals("F", ignoreCase = true)) 10.0 else raw.replace(',', '.').toDoubleOrNull()

    // ---- Rest Timer ----
    // La alarma de fin de descanso la dispara AlarmManager (RestAlarmScheduler →
    // RestAlarmReceiver → RestAlarmActivity), no este bucle: así el aviso sale
    // con la app en segundo plano, la pantalla bloqueada o el proceso muerto.
    // El bucle solo mantiene la cuenta atrás visible en la UI.
    fun startRestTimer(seconds: Int, blockIndex: Int? = null) {
        timerJob?.cancel()
        val clamped = seconds.coerceAtLeast(15)
        _restTimer.value = RestTimerState(
            totalSeconds = clamped,
            remainingSeconds = clamped,
            isRunning = true,
            isVisible = true,
            blockIndex = blockIndex,
            startedAtMs = System.currentTimeMillis()
        )
        repo.scheduleRestAlarm(clamped)
        runTimerLoop()
    }

    fun switchRestTimerPreset(seconds: Int) {
        val clamped = seconds.coerceIn(15, 600)
        val cur = _restTimer.value
        if (!cur.isVisible) {
            startRestTimer(clamped, cur.blockIndex)
            return
        }
        val elapsed = (cur.totalSeconds - cur.remainingSeconds).coerceAtLeast(0)
        val nextRemaining = (clamped - elapsed).coerceIn(5, clamped)
        _restTimer.value = cur.copy(
            totalSeconds = clamped,
            remainingSeconds = nextRemaining
        )
        if (cur.isRunning) repo.scheduleRestAlarm(nextRemaining)
    }

    fun toggleRestTimerPause() {
        val cur = _restTimer.value
        if (!cur.isVisible) return
        if (cur.isRunning) {
            timerJob?.cancel()
            _restTimer.value = cur.copy(isRunning = false)
            repo.cancelRestAlarm()
        } else {
            _restTimer.value = cur.copy(isRunning = true)
            repo.scheduleRestAlarm(cur.remainingSeconds)
            runTimerLoop()
        }
    }

    fun adjustRestTimer(deltaSec: Int) {
        _restTimer.update {
            val next = (it.remainingSeconds + deltaSec).coerceIn(5, 600)
            it.copy(remainingSeconds = next, totalSeconds = maxOf(it.totalSeconds, next))
        }
        val cur = _restTimer.value
        if (cur.isVisible && cur.isRunning) repo.scheduleRestAlarm(cur.remainingSeconds)
    }

    fun dismissRestTimer() {
        timerJob?.cancel()
        repo.cancelRestAlarm()
        _restTimer.value = RestTimerState(isVisible = false)
    }

    private fun runTimerLoop() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_restTimer.value.remainingSeconds > 0 && _restTimer.value.isRunning) {
                delay(1000L)
                _restTimer.update { it.copy(remainingSeconds = (it.remainingSeconds - 1).coerceAtLeast(0)) }
            }
            if (_restTimer.value.remainingSeconds == 0 && _restTimer.value.isVisible) {
                _restTimer.update { it.copy(isRunning = false) }
                // Sin toast ni sonido aquí: la alerta a pantalla completa la lanza
                // RestAlarmReceiver (AlarmManager) para que funcione también con la
                // pantalla bloqueada. El evento se mantiene por compatibilidad.
                _restAlarmEvents.tryEmit(Unit)
            }
        }
    }

    // ---- Bilbo, Library, Routines, Cardio, Body, Health ----
    fun enableOrResetBilbo(exerciseId: String, startWeightKg: Double) {
        viewModelScope.launch {
            repo.enableOrResetBilbo(exerciseId, startWeightKg)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Ciclo Bilbo actualizado" else "Bilbo cycle updated")
        }
    }

    fun toggleFavorite(exerciseId: String, current: Boolean) {
        viewModelScope.launch { repo.toggleFavorite(exerciseId, !current) }
    }

    fun saveExerciseNote(exerciseId: String, note: String) {
        viewModelScope.launch { repo.saveExerciseNote(exerciseId, note) }
    }

    fun saveExerciseGoal(exerciseId: String, targetKg: Double) {
        viewModelScope.launch { repo.saveExerciseGoal(exerciseId, targetKg) }
    }

    fun createExercise(
        nameEs: String, nameEn: String, muscleGroup: String,
        equipment: String, movement: String, loadType: String,
        bilateral: Boolean, notes: String
    ) {
        viewModelScope.launch {
            repo.createCustomExercise(nameEs, nameEn, muscleGroup, equipment, movement, loadType, bilateral, notes)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Ejercicio creado" else "Exercise created")
        }
    }

    fun deleteCustomExercise(id: String) {
        viewModelScope.launch {
            repo.deleteCustomExercise(id)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Ejercicio eliminado" else "Exercise deleted")
        }
    }

    fun saveRoutine(name: String, scheduledDay: Int?, notes: String, blocks: List<RoutineBlockEntity>, existingId: String? = null) {
        viewModelScope.launch {
            repo.saveRoutine(name, scheduledDay, notes, blocks, existingId)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Rutina guardada" else "Routine saved")
        }
    }

    fun deleteRoutine(id: String) {
        viewModelScope.launch {
            repo.deleteRoutine(id)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Rutina eliminada" else "Routine deleted")
        }
    }

    fun setActiveRoutine(routineId: String) {
        viewModelScope.launch {
            repo.setActiveRoutine(routineId)
        }
    }

    fun resetRoutineToTemplate(routineOrTemplateId: String) {
        viewModelScope.launch {
            val resetOk = repo.resetRoutineToTemplate(routineOrTemplateId, preferences.value.language)
            emitMessage(
                if (resetOk) {
                    if (preferences.value.language == AppLanguage.ES) "Plantilla restablecida con días limpios"
                    else "Template reset with clean day split"
                } else {
                    if (preferences.value.language == AppLanguage.ES) "No se encontró plantilla coincidente"
                    else "No matching template found"
                }
            )
        }
    }

    fun saveCardio(
        modality: String, durationMin: Int, distanceKm: Double,
        calories: Int, avgHr: Int?, maxHr: Int?, notes: String,
        source: String = "manual", gpsPointsJson: String = ""
    ) {
        viewModelScope.launch {
            repo.saveCardioSession(modality, durationMin, distanceKm, calories, avgHr, maxHr, notes, source, gpsPointsJson)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Sesión de cardio guardada" else "Cardio session saved")
        }
    }

    fun deleteCardio(id: String) {
        viewModelScope.launch { repo.deleteCardioSession(id) }
    }

    // ---- Editable History ----
    fun updateWorkoutMeta(workoutId: String, title: String, notes: String, rating: Int?) {
        viewModelScope.launch {
            repo.updateWorkoutMeta(workoutId, title, notes, rating)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Entreno actualizado" else "Workout updated")
        }
    }

    fun editWorkoutSet(setId: String, weightKg: Double, reps: Int, durationSeconds: Int?) {
        viewModelScope.launch { repo.editWorkoutSet(setId, weightKg, reps, durationSeconds) }
    }

    fun deleteWorkoutSet(setId: String, workoutId: String) {
        viewModelScope.launch { repo.deleteWorkoutSet(setId, workoutId) }
    }

    // ---- Account Security ----
    fun changePassword(newPassword: String) {
        viewModelScope.launch {
            repo.changePassword(newPassword)
                .onSuccess {
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Contraseña actualizada" else "Password updated")
                }
                .onFailure {
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "No se pudo cambiar la contraseña" else "Could not update password")
                }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            repo.deleteAccount()
                .onSuccess {
                    _guestSessionActive.value = false
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Cuenta eliminada" else "Account deleted")
                }
                .onFailure {
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Error al borrar cuenta" else "Account deletion failed")
                }
        }
    }

    // ---- Photos, Templates, Export & Import ----
    fun saveProgressPhoto(dateIso: String, uriString: String, weightKg: Double?, note: String) {
        viewModelScope.launch {
            repo.saveProgressPhoto(dateIso, uriString, weightKg, note)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Foto de progreso guardada" else "Progress photo saved")
        }
    }

    fun deleteProgressPhoto(id: String) {
        viewModelScope.launch { repo.deleteProgressPhoto(id) }
    }

    fun installRoutineTemplate(template: RoutineTemplate) {
        viewModelScope.launch {
            repo.installRoutineTemplate(template, preferences.value.language)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Rutina añadida" else "Template added")
        }
    }

    suspend fun exportRoutineJson(routineId: String): String = repo.exportRoutineJson(routineId)

    fun importRoutineJson(rawJson: String) {
        viewModelScope.launch {
            repo.importRoutineJson(rawJson)
                .onSuccess { name ->
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "Rutina importada: $name" else "Imported routine: $name")
                }
                .onFailure {
                    emitMessage(if (preferences.value.language == AppLanguage.ES) "JSON de rutina no válido" else "Invalid routine JSON")
                }
        }
    }

    suspend fun exportWorkoutsCsv(): String = repo.exportWorkoutsCsv()
    suspend fun exportWorkoutsExcelXml(): String = repo.exportWorkoutsExcelXml()
    suspend fun exportAllDataJson(): String = repo.exportAllDataJson()

    fun importWorkoutsCsv(rawCsv: String) {
        viewModelScope.launch {
            val count = repo.importWorkoutsCsv(rawCsv)
            emitMessage(
                if (preferences.value.language == AppLanguage.ES) "$count series importadas desde CSV"
                else "$count sets imported from CSV"
            )
        }
    }

    fun saveBodyMeasurement(
        dateIso: String, weightKg: Double, bodyFatPct: Double?,
        muscleMassKg: Double?, notes: String
    ) {
        viewModelScope.launch {
            repo.upsertBodyMeasurement(dateIso, weightKg, bodyFatPct, muscleMassKg, notes)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Medida registrada" else "Measurement saved")
        }
    }

    fun bulkImportWeights(raw: String) {
        viewModelScope.launch {
            val count = repo.bulkImportMissingWeights(raw)
            emitMessage(
                if (preferences.value.language == AppLanguage.ES) "$count nuevas entradas importadas"
                else "$count new entries imported"
            )
        }
    }

    fun deleteBodyMeasurement(dateIso: String) {
        viewModelScope.launch {
            repo.deleteBodyMeasurement(dateIso)
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Medida eliminada" else "Measurement deleted")
        }
    }

    fun syncHealthConnect() {
        viewModelScope.launch {
            repo.syncHealthConnectToday()
                .onSuccess {
                    emitMessage(
                        if (preferences.value.language == AppLanguage.ES) "Health Connect sincronizado"
                        else "Health Connect synced"
                    )
                }
                .onFailure {
                    emitMessage(
                        if (preferences.value.language == AppLanguage.ES) "No se pudo leer Health Connect"
                        else "Could not read Health Connect"
                    )
                }
        }
    }

    fun updateBlockNotes(exerciseId: String, notes: String) {
        _activeWorkout.update { d ->
            d?.copy(blocks = d.blocks.map { b -> if (b.exerciseId == exerciseId) b.copy(notes = notes) else b })
        }
    }

    fun finishOnboardingSetup(
        weeklyFrequency: Int,
        unit: WeightUnit,
        availablePlatesKg: String,
        dumbbellStepKg: Double,
        machineStepKg: Double,
        installTemplates: List<RoutineTemplate> = emptyList()
    ) {
        viewModelScope.launch {
            repo.setWeeklyFrequency(weeklyFrequency)
            repo.setWeightUnit(unit)
            repo.setAvailablePlatesKg(availablePlatesKg)
            repo.setDumbbellStepKg(dumbbellStepKg)
            repo.setMachineStepKg(machineStepKg)
            repo.setOnboardingCompleted(true)
            installTemplates.forEach { tpl ->
                repo.installRoutineTemplate(tpl, preferences.value.language)
            }
            emitMessage(
                if (preferences.value.language == AppLanguage.ES) "Plan configurado ($weeklyFrequency días/sem)"
                else "Plan ready ($weeklyFrequency days/wk)"
            )
        }
    }

    /**
     * Cierra el onboarding sin instalar nada ni tocar rutinas. Se usa cuando la
     * bandera se pierde (reinstalación, reset) pero el usuario ya tiene historial:
     * el onboarding nunca debe volver a aparecer por encima de datos reales.
     */
    fun completeOnboardingSilently() {
        viewModelScope.launch { repo.setOnboardingCompleted(true) }
    }

    // ---- Notification Inbox ----
    fun addInAppNotification(title: String, body: String, category: String = "info") {
        viewModelScope.launch {
            repo.addNotification(
                InAppNotification(id = UUID.randomUUID().toString(), title = title, body = body, category = category)
            )
        }
    }
    fun markNotificationRead(id: String) { viewModelScope.launch { repo.markNotificationRead(id) } }
    fun markAllNotificationsRead() { viewModelScope.launch { repo.markAllNotificationsRead() } }
    fun removeNotification(id: String) { viewModelScope.launch { repo.removeNotification(id) } }
    fun clearNotifications() { viewModelScope.launch { repo.clearNotifications() } }

    // ---- GDPR Privacy Center ----
    fun refreshPrivacySummary() {
        viewModelScope.launch { _privacySummary.value = repo.fetchPrivacySummary() }
    }

    fun deleteDataCategory(category: String) {
        viewModelScope.launch {
            repo.deleteDataCategory(category)
            _privacySummary.value = repo.fetchPrivacySummary()
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Categoría eliminada" else "Category deleted")
        }
    }

    fun discardPendingOutbox() {
        viewModelScope.launch {
            repo.discardPendingOutbox()
            _privacySummary.value = repo.fetchPrivacySummary()
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Cola pendiente descartada" else "Pending queue discarded")
        }
    }

    fun revokeHealthConsent() {
        viewModelScope.launch {
            repo.revokeHealthConsent()
            _privacySummary.value = repo.fetchPrivacySummary()
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Consentimiento de salud revocado" else "Health consent revoked")
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repo.clearLocalCache()
            _privacySummary.value = repo.fetchPrivacySummary()
            emitMessage(if (preferences.value.language == AppLanguage.ES) "Caché local limpiada" else "Local cache cleared")
        }
    }

    // ---- Preferences (No biometrics) ----
    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { repo.setLanguage(lang) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { repo.setThemeMode(mode) } }
    fun setAccentPalette(palette: AccentPalette) { viewModelScope.launch { repo.setAccentPalette(palette) } }
    fun setSoundChimeEnabled(enabled: Boolean) { viewModelScope.launch { repo.setSoundChimeEnabled(enabled) } }
    fun setWeightUnit(unit: WeightUnit) { viewModelScope.launch { repo.setWeightUnit(unit) } }
    fun setShowWarmupSets(show: Boolean) { viewModelScope.launch { repo.setShowWarmupSets(show) } }
    fun setRestTimerSeconds(sec: Int) { viewModelScope.launch { repo.setRestTimerSeconds(sec) } }
    fun setRestAutoStart(enabled: Boolean) { viewModelScope.launch { repo.setRestAutoStart(enabled) } }
    fun setRestByExerciseEnabled(enabled: Boolean) { viewModelScope.launch { repo.setRestByExerciseEnabled(enabled) } }
    fun setRestBySetEnabled(enabled: Boolean) { viewModelScope.launch { repo.setRestBySetEnabled(enabled) } }
    fun setAutoFillWeights(enabled: Boolean) { viewModelScope.launch { repo.setAutoFillWeights(enabled) } }
    fun setAvailablePlatesKg(csv: String) { viewModelScope.launch { repo.setAvailablePlatesKg(csv) } }
    fun setDumbbellStepKg(step: Double) { viewModelScope.launch { repo.setDumbbellStepKg(step) } }
    fun setMachineStepKg(step: Double) { viewModelScope.launch { repo.setMachineStepKg(step) } }
    fun setOneRmFormula(formula: OneRmFormula) { viewModelScope.launch { repo.setOneRmFormula(formula) } }
    fun setEffortScale(scale: EffortScale) { viewModelScope.launch { repo.setEffortScale(scale) } }
    fun setTrainingPhase(phase: TrainingPhase) { viewModelScope.launch { repo.setTrainingPhase(phase) } }
    fun setWeeklyFrequency(days: Int) { viewModelScope.launch { repo.setWeeklyFrequency(days) } }
    fun setWearablesSyncOnOpen(enabled: Boolean) { viewModelScope.launch { repo.setWearablesSyncOnOpen(enabled) } }
    fun setKeepScreenAwake(enabled: Boolean) { viewModelScope.launch { repo.setKeepScreenAwake(enabled) } }
    fun setGuideSeen(seen: Boolean) { viewModelScope.launch { repo.setGuideSeen(seen) } }
    fun setBilboIncrementKg(inc: Double) { viewModelScope.launch { repo.setBilboIncrementKg(inc) } }
    fun setBilboDeloadEnabled(enabled: Boolean) { viewModelScope.launch { repo.setBilboDeloadEnabled(enabled) } }
    fun setNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { repo.setNotificationsEnabled(enabled) } }
    fun setRemindersEnabled(enabled: Boolean) { viewModelScope.launch { repo.setRemindersEnabled(enabled) } }
    fun setReminderTime(hour: Int, minute: Int) { viewModelScope.launch { repo.setReminderTime(hour, minute) } }
    fun setReminderTimes(times: ReminderTimes) { viewModelScope.launch { repo.setReminderTimes(times) } }
    fun setQuietHours(quietHours: QuietHours) { viewModelScope.launch { repo.setQuietHours(quietHours) } }
    fun setHealthConsentAccepted(accepted: Boolean) { viewModelScope.launch { repo.setHealthConsentAccepted(accepted) } }
    fun setPrivacyAnalyticsEnabled(enabled: Boolean) { viewModelScope.launch { repo.setPrivacyAnalyticsEnabled(enabled) } }
    fun setAvatarUri(uri: String) { viewModelScope.launch { repo.setAvatarUri(uri) } }
    fun setAppIconStyle(style: String) { viewModelScope.launch { repo.setAppIconStyle(style) } }

    fun emitMessage(msg: String) { _events.tryEmit(msg) }

    class Factory(private val repo: GymLogRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = GymLogViewModel(repo) as T
    }
}


