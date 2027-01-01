package com.franvi.gymlog.data.repository

import android.content.Context
import com.franvi.gymlog.data.health.HealthConnectManager
import com.franvi.gymlog.data.health.HealthConnectStatus
import com.franvi.gymlog.data.local.BilboCycleEntity
import com.franvi.gymlog.data.local.BodyMeasurementEntity
import com.franvi.gymlog.data.local.CardioSessionEntity
import com.franvi.gymlog.data.local.ExerciseEntity
import com.franvi.gymlog.data.local.ExerciseGoalEntity
import com.franvi.gymlog.data.local.GymLogDatabase
import com.franvi.gymlog.data.local.PersonalRecordEntity
import com.franvi.gymlog.data.local.PreferencesStore
import com.franvi.gymlog.data.local.PrepopulateExercises
import com.franvi.gymlog.data.local.ProgressLogEntity
import com.franvi.gymlog.data.local.ProgressPhotoEntity
import com.franvi.gymlog.data.local.RoutineBlockEntity
import com.franvi.gymlog.data.local.RoutineEntity
import com.franvi.gymlog.data.local.SyncOutboxEntity
import com.franvi.gymlog.data.local.UserRoutineStateEntity
import com.franvi.gymlog.data.local.WearableDailyEntity
import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity
import com.franvi.gymlog.data.remote.AuthCredentialsRequest
import com.franvi.gymlog.data.remote.BilboRpcPayload
import com.franvi.gymlog.data.remote.BodyMeasurementRemoteDto
import com.franvi.gymlog.data.remote.CardioPayloadBuilder
import com.franvi.gymlog.data.remote.ExerciseFavoriteRemoteDto
import com.franvi.gymlog.data.remote.ExerciseRemoteDto
import com.franvi.gymlog.data.remote.OutboxAction
import com.franvi.gymlog.data.remote.OutboxErrorClassifier
import com.franvi.gymlog.data.remote.RecoverPasswordRequest
import com.franvi.gymlog.data.remote.RefreshTokenRequest
import com.franvi.gymlog.data.remote.RemoteWorkoutParser
import com.franvi.gymlog.data.remote.SupabaseClient
import com.franvi.gymlog.data.remote.SupabaseConfig
import com.franvi.gymlog.data.remote.SupabaseContractConstants
import com.franvi.gymlog.data.remote.UpdatePasswordRequest
import com.franvi.gymlog.data.remote.UserRoutineRowDto
import com.franvi.gymlog.data.remote.UserRoutinesMerger
import com.franvi.gymlog.data.remote.WORKOUT_UPLOAD_ENABLED
import com.franvi.gymlog.data.remote.WorkoutPayloadBuilder
import com.franvi.gymlog.data.remote.WorkoutSetRpcInput
import com.franvi.gymlog.domain.AccentPalette
import com.franvi.gymlog.domain.AppLanguage
import com.franvi.gymlog.domain.AuthSession
import com.franvi.gymlog.domain.BilboCalculator
import com.franvi.gymlog.domain.BulkWeightParser
import com.franvi.gymlog.domain.CsvExcelExporter
import com.franvi.gymlog.domain.CsvWorkoutRow
import com.franvi.gymlog.domain.DateUtil
import com.franvi.gymlog.domain.EffectiveLoadCalculator
import com.franvi.gymlog.domain.EffortScale
import com.franvi.gymlog.domain.InAppNotification
import com.franvi.gymlog.domain.OneRmCalculator
import com.franvi.gymlog.domain.OneRmFormula
import com.franvi.gymlog.domain.PrEvaluationEngine
import com.franvi.gymlog.domain.PrepopulateRoutines
import com.franvi.gymlog.domain.ProgressionCalculator
import com.franvi.gymlog.domain.QuietHours
import com.franvi.gymlog.domain.ReminderTimes
import com.franvi.gymlog.domain.RepBand
import com.franvi.gymlog.domain.RoutineTemplate
import com.franvi.gymlog.domain.ThemeMode
import com.franvi.gymlog.domain.TrainingPhase
import com.franvi.gymlog.domain.UnitConverter
import com.franvi.gymlog.domain.UserPreferences
import com.franvi.gymlog.domain.WeightUnit
import com.franvi.gymlog.platform.GymLogWidgetStore
import com.franvi.gymlog.platform.ReminderScheduler
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

data class SyncResultSummary(
    val pushed: Int,
    val pulledExercises: Int,
    val pulledRoutines: Int,
    val pulledWorkouts: Int,
    val failed: Int,
    val message: String,
    val heldWorkouts: Int = 0
)

data class WorkoutSaveResult(
    val workout: WorkoutEntity,
    val newPrCount: Int,
    val updatedBilboExercises: List<String>
)

class GymLogRepository(
    private val db: GymLogDatabase,
    val prefs: PreferencesStore,
    val healthConnect: HealthConnectManager,
    private val appContext: Context? = null
) {
    @Volatile
    private var cachedAccessToken: String? = null

    private val refreshMutex = Mutex()
    private val supabaseClient = SupabaseClient { cachedAccessToken }
    private val mapAdapter = supabaseClient.moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    val preferencesFlow: Flow<UserPreferences> = prefs.preferencesFlow
    val sessionFlow: Flow<AuthSession> = prefs.sessionFlow
    val exercisesFlow: Flow<List<ExerciseEntity>> = db.exerciseDao().observeAll()
    val workoutsFlow: Flow<List<WorkoutEntity>> = db.workoutDao().observeWorkouts()
    val workoutSetsFlow: Flow<List<WorkoutSetEntity>> = db.workoutDao().observeAllSets()
    val personalRecordsFlow: Flow<List<PersonalRecordEntity>> = db.personalRecordDao().observeAll()
    val goalsFlow: Flow<List<ExerciseGoalEntity>> = db.personalRecordDao().observeGoals()
    val bilboCyclesFlow: Flow<List<BilboCycleEntity>> = db.bilboDao().observeAll()
    val routinesFlow: Flow<List<RoutineEntity>> = db.routineDao().observeRoutines()
    val routineBlocksFlow: Flow<List<RoutineBlockEntity>> = db.routineDao().observeBlocks()
    val cardioFlow: Flow<List<CardioSessionEntity>> = db.cardioDao().observeAll()
    val bodyMeasurementsFlow: Flow<List<BodyMeasurementEntity>> = db.bodyDao().observeMeasurements()
    val progressLogFlow: Flow<List<ProgressLogEntity>> = db.bodyDao().observeProgressLog()
    val progressPhotosFlow: Flow<List<ProgressPhotoEntity>> = db.progressPhotoDao().observeAll()
    val wearablesFlow: Flow<List<WearableDailyEntity>> = db.wearableDao().observeDaily()
    val outboxCountFlow: Flow<Int> = db.outboxDao().observeCount()

    suspend fun ensureSeedExercises() = withContext(Dispatchers.IO) {
        val existing = db.exerciseDao().getAllOnce()
        val existingIds = existing.map { it.id }.toSet()
        val existingNames = existing.flatMap {
            listOf(
                SupabaseContractConstants.normalizeExerciseKey(it.nameEs),
                SupabaseContractConstants.normalizeExerciseKey(it.nameEn)
            )
        }.filter { it.isNotBlank() }.toSet()
        val missing = PrepopulateExercises.publicCatalog.filter { seed ->
            seed.id !in existingIds &&
                SupabaseContractConstants.normalizeExerciseKey(seed.nameEs) !in existingNames &&
                SupabaseContractConstants.normalizeExerciseKey(seed.nameEn) !in existingNames
        }
        if (missing.isNotEmpty()) {
            db.exerciseDao().upsertAll(missing)
        }
        val session = prefs.sessionFlow.first()
        cachedAccessToken = session.accessToken.takeIf { it.isNotBlank() }
        if (SupabaseConfig.isConfigured && session.isSignedIn) {
            runCatching { pullRemoteData(session.userId) }
        }
    }

    // ---- Account Isolation ----

    private suspend fun clearUserScopedData() {
        db.workoutDao().clearAllSets()
        db.workoutDao().clearAllWorkouts()
        db.personalRecordDao().clearAll()
        db.personalRecordDao().clearGoals()
        db.bilboDao().clearAll()
        db.routineDao().clearAllBlocks()
        db.routineDao().clearAllRoutines()
        db.routineDao().clearUserRoutineState()
        db.cardioDao().clearAll()
        db.bodyDao().clearMeasurements()
        db.bodyDao().clearProgressLogs()
        db.progressPhotoDao().clearAll()
        db.outboxDao().clearAll()
        db.exerciseDao().clearCustomExercises()
        db.exerciseDao().resetPublicUserState()
    }

    private suspend fun prepareAccountTransition(newUserId: String) {
        val previousUserId = prefs.sessionFlow.first().userId
        when {
            previousUserId.isNotBlank() && previousUserId != newUserId -> clearUserScopedData()
            previousUserId.isBlank() && newUserId.isNotBlank() -> db.outboxDao().claimOrphanRows(newUserId)
        }
    }

    // ---- Auth (Supabase GoTrue) ----

    suspend fun signIn(email: String, password: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        runCatching {
            val response = supabaseClient.api.signInWithPassword(
                AuthCredentialsRequest(email.trim(), password)
            )
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    response.errorBody()?.string()?.take(180) ?: "Auth failed (${response.code()})"
                )
            }
            val body = response.body() ?: throw IllegalStateException("Empty auth response")
            val session = AuthSession(
                userId = body.user?.id.orEmpty(),
                email = body.user?.email ?: email.trim(),
                accessToken = body.accessToken.orEmpty(),
                refreshToken = body.refreshToken.orEmpty(),
                expiresAtEpochSec = body.expiresAt ?: 0L
            )
            prepareAccountTransition(session.userId)
            cachedAccessToken = session.accessToken
            prefs.saveSession(
                session = session,
                displayName = body.user?.userMetadata?.get("display_name")?.toString(),
                goal = body.user?.userMetadata?.get("goal")?.toString()
            )
            syncAll()
            session
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        goal: String
    ): Result<AuthSession> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        runCatching {
            val meta = mapOf("display_name" to displayName.trim(), "goal" to goal.trim())
            val response = supabaseClient.api.signUp(
                AuthCredentialsRequest(email.trim(), password, meta)
            )
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    response.errorBody()?.string()?.take(180) ?: "Sign up failed (${response.code()})"
                )
            }
            val body = response.body() ?: throw IllegalStateException("Empty sign up response")
            val token = body.accessToken.orEmpty()
            val session = AuthSession(
                userId = body.user?.id.orEmpty(),
                email = body.user?.email ?: email.trim(),
                accessToken = token,
                refreshToken = body.refreshToken.orEmpty(),
                expiresAtEpochSec = body.expiresAt ?: 0L
            )
            if (token.isNotBlank()) {
                prepareAccountTransition(session.userId)
                cachedAccessToken = token
                prefs.saveSession(session, displayName, goal)
                pullRemoteData(session.userId)
            } else {
                throw IllegalStateException("CONFIRM_EMAIL")
            }
            session
        }
    }

    suspend fun completeExternalSignIn(
        session: AuthSession,
        displayName: String? = null,
        goal: String? = null
    ): AuthSession = withContext(Dispatchers.IO) {
        prepareAccountTransition(session.userId)
        cachedAccessToken = session.accessToken
        prefs.saveSession(
            session = session,
            displayName = displayName,
            goal = goal
        )
        runCatching { syncAll() }
        session
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        if (SupabaseConfig.isConfigured && !cachedAccessToken.isNullOrBlank()) {
            runCatching { supabaseClient.api.logout() }
        }
        cachedAccessToken = null
        clearUserScopedData()
        prefs.clearSession()
    }

    suspend fun recoverPassword(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        runCatching {
            val response = supabaseClient.api.recoverPassword(RecoverPasswordRequest(email.trim()))
            if (!response.isSuccessful) {
                throw IllegalStateException(response.errorBody()?.string()?.take(180) ?: "HTTP ${response.code()}")
            }
        }
    }

    suspend fun changePassword(newPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext Result.failure(IllegalStateException("SUPABASE_NOT_CONFIGURED"))
        }
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("PASSWORD_TOO_SHORT"))
        }
        runCatching {
            val response = supabaseClient.api.updatePassword(UpdatePasswordRequest(newPassword))
            if (!response.isSuccessful) {
                throw IllegalStateException(response.errorBody()?.string()?.take(180) ?: "HTTP ${response.code()}")
            }
        }
    }

    suspend fun deleteAccount(): Result<Unit> = withContext(Dispatchers.IO) {
        if (SupabaseConfig.isConfigured && !cachedAccessToken.isNullOrBlank()) {
            val res = runCatching { supabaseClient.api.deleteAccount() }
            val failure = res.exceptionOrNull()
            if (failure != null) return@withContext Result.failure(failure)
            val http = res.getOrNull()
            if (http != null && !http.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException(http.errorBody()?.string()?.take(180) ?: "HTTP ${http.code()}")
                )
            }
        }
        cachedAccessToken = null
        clearUserScopedData()
        prefs.clearSession()
        Result.success(Unit)
    }

    suspend fun deleteWorkout(workoutId: String) = withContext(Dispatchers.IO) {
        db.workoutDao().deleteSetsForWorkout(workoutId)
        db.workoutDao().deleteWorkout(workoutId)
        enqueue("workout", workoutId, "delete", mapOf("id" to workoutId))
        refreshWidgetSummary()
        if (canSyncNow()) syncAll()
    }

    suspend fun updateWorkoutMeta(workoutId: String, title: String, notes: String, rating: Int?) =
        withContext(Dispatchers.IO) {
            val existing = db.workoutDao().observeWorkouts().first().firstOrNull { it.id == workoutId } ?: return@withContext
            db.workoutDao().upsertWorkout(
                existing.copy(
                    title = title.trim().ifBlank { existing.title },
                    notes = notes.trim(),
                    rating = rating?.coerceIn(1, 5),
                    syncState = "pending"
                )
            )
        }

    suspend fun editWorkoutSet(setId: String, weightKg: Double, reps: Int, durationSeconds: Int?) =
        withContext(Dispatchers.IO) {
            val allSets = db.workoutDao().observeAllSets().first()
            val target = allSets.firstOrNull { it.id == setId } ?: return@withContext
            val est1rm = if (reps > 0 && weightKg > 0.0) OneRmCalculator.epley(weightKg, reps) else 0.0
            db.workoutDao().upsertSet(
                target.copy(
                    weightKg = weightKg.coerceAtLeast(0.0),
                    reps = reps.coerceAtLeast(0),
                    durationSeconds = durationSeconds?.takeIf { it > 0 },
                    estimatedOneRmKg = est1rm
                )
            )
            val updatedSets = db.workoutDao().getSetsForWorkout(target.workoutId)
            val workout = db.workoutDao().observeWorkouts().first().firstOrNull { it.id == target.workoutId }
            if (workout != null) {
                val vol = updatedSets.filter { !it.isWarmup && it.reps > 0 }.sumOf { it.weightKg * it.reps }
                db.workoutDao().upsertWorkout(
                    workout.copy(totalVolumeKg = vol, completedSets = updatedSets.size, syncState = "pending")
                )
            }
        }

    suspend fun deleteWorkoutSet(setId: String, workoutId: String) = withContext(Dispatchers.IO) {
        db.workoutDao().deleteSet(setId)
        val updatedSets = db.workoutDao().getSetsForWorkout(workoutId)
        val workout = db.workoutDao().observeWorkouts().first().firstOrNull { it.id == workoutId }
        if (workout != null) {
            val vol = updatedSets.filter { !it.isWarmup && it.reps > 0 }.sumOf { it.weightKg * it.reps }
            db.workoutDao().upsertWorkout(
                workout.copy(totalVolumeKg = vol, completedSets = updatedSets.size, syncState = "pending")
            )
        }
    }

    // ---- Workouts, Sets, Read-Only PRs & Bilbo ----

    suspend fun getRecentSetsForExercise(exerciseId: String): List<WorkoutSetEntity> =
        withContext(Dispatchers.IO) {
            // Remote history is keyed by server UUID while routines and the seeded
            // catalog use local ids (pub_*/custom-*). Query both so the per-exercise
            // history hydrates whichever id the caller holds.
            val canonical = resolveServerExerciseId(exerciseId)
            if (canonical == exerciseId) {
                db.workoutDao().getRecentSetsForExercise(exerciseId)
            } else {
                db.workoutDao().getRecentSetsForExercises(listOf(exerciseId, canonical))
            }
        }

    /**
     * Canonical id for an exercise reference: the server-UUID row matching by
     * normalized name when it exists, so drafts, PRs and history all key off
     * the same id remote workout_sets use. Falls back to the given id.
     */
    suspend fun canonicalExerciseId(exerciseId: String): String =
        withContext(Dispatchers.IO) { resolveServerExerciseId(exerciseId) }

    suspend fun saveCompletedWorkout(
        title: String,
        startedAtMs: Long,
        routineId: String?,
        notes: String,
        sets: List<WorkoutSetEntity>,
        rating: Int? = null
    ): WorkoutSaveResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val durationMin = (((now - startedAtMs) / 60_000L).toInt()).coerceAtLeast(1)
        val completed = sets.filter { it.completed && (it.reps > 0 || (it.durationSeconds ?: 0) > 0) }
        val exById = db.exerciseDao().getAllOnce().associateBy { it.id }
        val userBodyWeightKg = db.bodyDao().observeMeasurements().first().firstOrNull()?.weightKg

        fun effectiveLoad(s: WorkoutSetEntity): Double {
            val loadType = exById[s.exerciseId]?.loadType ?: "external"
            return EffectiveLoadCalculator.effectiveLoadKg(loadType, s.weightKg, userBodyWeightKg)
        }

        val totalVolume = completed
            .filter { !it.isWarmup && it.reps > 0 }
            .sumOf { effectiveLoad(it) * it.reps }
        val workoutId = UUID.randomUUID().toString()
        val clientId = UUID.randomUUID().toString()
        val userPrefs = prefs.preferencesFlow.first()
        val session = prefs.sessionFlow.first()

        // Enforce contract #2: warmup sets always use set_type="normal".
        // Warmup sets preserve rpe/rir effort values for athlete tracking, while remaining
        // excluded from 1RM estimates, PR evaluation, volume totals, and progression rules.
        // Enforce contract #9: client 1RM uses Epley formula (skip 1RM extrapolation for time-only sets).
        val normalizedSets = completed.mapIndexed { idx, s ->
            val effKg = effectiveLoad(s)
            val est1rm = if (s.reps > 0 && effKg > 0.0) OneRmCalculator.epley(effKg, s.reps) else 0.0
            val safeSetType = if (s.isWarmup) "normal" else s.setType
            s.copy(
                id = s.id.ifBlank { UUID.randomUUID().toString() },
                workoutId = workoutId,
                setOrder = idx,
                setType = safeSetType,
                estimatedOneRmKg = est1rm
            )
        }
        val workout = WorkoutEntity(
            id = workoutId,
            clientId = clientId,
            title = title.ifBlank { if (userPrefs.language == AppLanguage.ES) "Entrenamiento libre" else "Free Workout" },
            dateIso = DateUtil.todayIso(),
            startedAtMs = startedAtMs,
            finishedAtMs = now,
            durationMinutes = durationMin,
            totalVolumeKg = totalVolume,
            completedSets = normalizedSets.size,
            status = "completed",
            workoutType = if (normalizedSets.any { it.setType == "bilbo" }) "bilbo" else "strength",
            routineId = routineId,
            notes = notes.trim(),
            rating = rating?.coerceIn(1, 5),
            syncState = "pending"
        )
        db.workoutDao().saveWorkoutWithSets(workout, normalizedSets)

        var newPrs = 0
        val bilboUpdated = mutableListOf<String>()
        val byExercise = normalizedSets.filter { !it.isWarmup }.groupBy { it.exerciseId }

        for ((exerciseId, exSets) in byExercise) {
            db.exerciseDao().incrementUsage(exerciseId)
            val loadType = exById[exerciseId]?.loadType ?: "external"

            // Contract #4: personal_records is strictly read-only (server-generated).
            // Evaluate genuine PRs in memory only using effective load (BW + ballast when applicable) and skip time-only sets.
            val existingPrs = db.personalRecordDao().getForExercise(exerciseId)
            val prBestOneRm = existingPrs.maxOfOrNull {
                OneRmCalculator.unified(it.oneRmKg, it.recordType, it.valueNum, it.weightKg, it.reps)
            } ?: 0.0
            val priorSetsBest = db.workoutDao().getRecentSetsForExercise(exerciseId)
                .filter { it.workoutId != workoutId && !it.isWarmup && it.reps > 0 }
                .map { s ->
                    val eff = EffectiveLoadCalculator.effectiveLoadKg(loadType, s.weightKg, userBodyWeightKg)
                    if (PrEvaluationEngine.isValidCandidate(eff, s.reps, false)) OneRmCalculator.epley(eff, s.reps) else 0.0
                }
                .maxOrNull() ?: 0.0
            val historicalBestOneRm = maxOf(prBestOneRm, priorSetsBest)

            var sessionBestOneRm = 0.0
            var exerciseHadNewPr = false
            exSets.filter { it.reps > 0 }.forEach { candidateSet ->
                val effKg = EffectiveLoadCalculator.effectiveLoadKg(loadType, candidateSet.weightKg, userBodyWeightKg)
                val eval = PrEvaluationEngine.evaluate(
                    weightKg = effKg,
                    reps = candidateSet.reps,
                    isWarmup = candidateSet.isWarmup,
                    historicalBestOneRmKg = historicalBestOneRm,
                    currentSessionBestOneRmKg = sessionBestOneRm,
                    hasPriorHistory = historicalBestOneRm > 0.0
                )
                if (eval.isPr) exerciseHadNewPr = true
                if (eval.candidateOneRmKg > sessionBestOneRm) sessionBestOneRm = eval.candidateOneRmKg
            }
            if (exerciseHadNewPr) newPrs++
            val bestOneRm = maxOf(historicalBestOneRm, sessionBestOneRm)

            // Contract #9: Bilbo rule (>15 advances, <=15 closes cycle; initial load = 47.5% 1RM).
            // bilbo_cycles is written exclusively by RPCs, never direct table writes.
            val existingCycle = db.bilboDao().getByExercise(exerciseId)
            val bilboSets = exSets.filter { it.setType == "bilbo" }
            if (existingCycle != null || bilboSets.isNotEmpty()) {
                val topSet = (bilboSets.ifEmpty { exSets }).maxByOrNull { it.reps }!!
                val inc = existingCycle?.incrementKg ?: userPrefs.bilboIncrementKg
                val referenceOneRm = maxOf(bestOneRm, OneRmCalculator.epley(topSet.weightKg, topSet.reps))
                val proposal = BilboCalculator.proposeNext(
                    currentWeightKg = topSet.weightKg,
                    achievedReps = topSet.reps,
                    incrementKg = inc,
                    oneRmKg = referenceOneRm
                )
                val nextCycleNumber = if (proposal.closesCycle) {
                    (existingCycle?.cycleNumber ?: 1) + 1
                } else {
                    existingCycle?.cycleNumber ?: 1
                }
                val updated = BilboCycleEntity(
                    exerciseId = exerciseId,
                    cycleNumber = nextCycleNumber,
                    currentWeightKg = proposal.nextWeightKg,
                    incrementKg = inc,
                    bestRepsInCycle = if (proposal.closesCycle) 0 else maxOf(existingCycle?.bestRepsInCycle ?: 0, topSet.reps),
                    lastDecision = proposal.decision.key,
                    lastNoteEs = proposal.noteEs,
                    lastNoteEn = proposal.noteEn,
                    updatedAtMs = now,
                    syncState = "pending"
                )
                db.bilboDao().upsert(updated)
                bilboUpdated.add(exerciseId)

                val resolvedExId = resolveServerExerciseId(exerciseId)
                enqueue(
                    entityType = "bilbo_rpc",
                    entityId = exerciseId,
                    operation = "propose",
                    payload = mapOf(
                        "p_exercise_id" to resolvedExId,
                        "p_reps" to topSet.reps,
                        "p_increment_kg" to inc
                    )
                )
            }
        }

        // Contract #2: Build exact save_workout_with_sets RPC payload omitting null/""
        val uuidMap = buildExerciseUuidMap()
        val primaryExId = normalizedSets.firstOrNull()?.exerciseId?.let { uuidMap[it] ?: it }.orEmpty()
        val rpcSets = normalizedSets.mapIndexed { idx, s ->
            val isTimedOnly = (s.durationSeconds ?: 0) > 0 && s.reps <= 0
            WorkoutSetRpcInput(
                exerciseId = uuidMap[s.exerciseId] ?: s.exerciseId,
                setNum = idx + 1,
                reps = s.reps.takeIf { it > 0 },
                weight = s.weightKg.takeIf { it > 0.0 || !isTimedOnly },
                isWarmup = s.isWarmup,
                notes = s.notes.takeIf { it.isNotBlank() },
                rpe = s.rpe,
                rir = s.rir,
                setType = s.setType,
                blockType = when {
                    s.setType == "bilbo" -> "bilbo"
                    isTimedOnly -> "timed_test"
                    s.blockType.isNotBlank() -> s.blockType
                    else -> "strength"
                },
                durationSeconds = s.durationSeconds?.takeIf { it > 0 }
            )
        }
        val rpcPayload = WorkoutPayloadBuilder.buildSaveWorkoutPayload(
            userId = session.userId,
            primaryExerciseId = primaryExId,
            startedAtIso = SupabaseContractConstants.toIsoUtc(startedAtMs),
            finishedAtIso = SupabaseContractConstants.toIsoUtc(now),
            clientId = clientId,
            sets = rpcSets,
            notes = notes.trim().takeIf { it.isNotBlank() },
            rating = rating?.coerceIn(1, 5),
            // El título viaja al remoto (migración 20261231120000): antes name quedaba
            // NULL y el historial mostrado en cualquier dispositivo decía «Entreno».
            name = workout.title
        )
        enqueue("workout", workout.id, "upsert", rpcPayload)
        refreshWidgetSummary()

        if (canSyncNow()) syncAll()
        WorkoutSaveResult(workout, newPrs, bilboUpdated)
    }

    private suspend fun refreshWidgetSummary() {
        val ctx = appContext ?: return
        runCatching {
            val allWorkouts = db.workoutDao().observeWorkouts().first()
            val userPrefs = prefs.preferencesFlow.first()
            val (_, longestStreak) = ProgressionCalculator.calculateStreaks(allWorkouts.map { it.dateIso })
            val (currentStreak, _) = ProgressionCalculator.calculateStreaks(allWorkouts.map { it.dateIso })
            val weekDates = DateUtil.currentWeekDates().toSet()
            val weeklyVolKg = allWorkouts.filter { it.dateIso in weekDates }.sumOf { it.totalVolumeKg }
            GymLogWidgetStore.updateSummary(
                context = ctx,
                streakDays = maxOf(currentStreak, longestStreak),
                weeklyVolumeLabel = UnitConverter.formatVolume(weeklyVolKg, userPrefs.weightUnit),
                workoutsCount = allWorkouts.size,
                langCode = userPrefs.language.code
            )
        }
    }

    suspend fun enableOrResetBilbo(exerciseId: String, startWeightKg: Double) = withContext(Dispatchers.IO) {
        val inc = prefs.preferencesFlow.first().bilboIncrementKg
        val bestPr = db.personalRecordDao().getForExercise(exerciseId).maxOfOrNull {
            OneRmCalculator.unified(it.oneRmKg, it.recordType, it.valueNum, it.weightKg, it.reps)
        } ?: 0.0
        val effectiveStart = when {
            startWeightKg > 0.0 -> startWeightKg.coerceAtLeast(10.0)
            bestPr > 0.0 -> BilboCalculator.initialWeightFromOneRm(bestPr)
            else -> 20.0
        }
        val cycle = BilboCycleEntity(
            exerciseId = exerciseId,
            cycleNumber = 1,
            currentWeightKg = effectiveStart,
            incrementKg = inc,
            bestRepsInCycle = 0,
            lastDecision = "hold",
            lastNoteEs = "Ciclo listo (inicio sugerido 47,5% 1RM). Busca máximas reps explosivas (>15 para subir).",
            lastNoteEn = "Cycle ready (suggested 47.5% 1RM start). Aim for max explosive reps (>15 to advance).",
            updatedAtMs = System.currentTimeMillis(),
            syncState = "pending"
        )
        db.bilboDao().upsert(cycle)

        val resolvedExId = resolveServerExerciseId(exerciseId)
        enqueue(
            entityType = "bilbo_rpc",
            entityId = exerciseId,
            operation = "init",
            payload = mapOf(
                "p_exercise_id" to resolvedExId,
                "p_increment_kg" to inc
            )
        )
        if (canSyncNow()) syncAll()
    }

    // ---- Exercises & Favorites ----

    suspend fun toggleFavorite(exerciseId: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        db.exerciseDao().setFavorite(exerciseId, favorite)
        enqueue(
            "exercise_favorite",
            exerciseId,
            if (favorite) "upsert" else "delete",
            mapOf("exercise_id" to resolveServerExerciseId(exerciseId))
        )
        if (canSyncNow()) syncAll()
    }

    suspend fun saveExerciseNote(exerciseId: String, note: String) = withContext(Dispatchers.IO) {
        db.exerciseDao().updateNote(exerciseId, note.trim())
    }

    suspend fun saveExerciseGoal(exerciseId: String, targetOneRmKg: Double) = withContext(Dispatchers.IO) {
        // Local-only: exercise_goals table does NOT exist on backend.
        db.personalRecordDao().upsertGoal(
            ExerciseGoalEntity(exerciseId, targetOneRmKg, System.currentTimeMillis(), "synced")
        )
    }

    suspend fun createCustomExercise(
        nameEs: String,
        nameEn: String,
        muscleGroup: String,
        equipment: String,
        movement: String,
        loadType: String,
        bilateral: Boolean,
        notes: String
    ) = withContext(Dispatchers.IO) {
        val session = prefs.sessionFlow.first()
        val item = ExerciseEntity(
            id = UUID.randomUUID().toString(),
            nameEs = nameEs.trim().ifBlank { nameEn.trim() },
            nameEn = nameEn.trim().ifBlank { nameEs.trim() },
            muscleGroup = muscleGroup,
            equipment = equipment,
            movement = movement,
            loadType = loadType,
            bilateral = bilateral,
            personalNote = notes.trim(),
            isPublic = false,
            userId = session.userId.takeIf { it.isNotBlank() },
            syncState = "pending"
        )
        db.exerciseDao().upsert(item)
        enqueue(
            "exercise",
            item.id,
            "upsert",
            mapOf(
                "id" to item.id,
                "name" to item.nameEs,
                "muscle_group" to item.muscleGroup,
                "equipment" to item.equipment,
                "movement" to item.movement,
                "load_type" to item.loadType,
                "bilateral" to item.bilateral,
                "is_public" to false
            )
        )
        if (canSyncNow()) syncAll()
    }

    suspend fun deleteCustomExercise(id: String) = withContext(Dispatchers.IO) {
        db.exerciseDao().deleteCustom(id)
        enqueue("exercise", id, "delete", mapOf("id" to id))
        if (canSyncNow()) syncAll()
    }

    // ---- Routines (Contract #1: user_routines JSONB envelope, timestamp merge) ----

    suspend fun saveRoutine(
        name: String,
        scheduledDay: Int?,
        notes: String,
        blocks: List<RoutineBlockEntity>,
        existingId: String? = null,
        templateId: String? = null
    ) = withContext(Dispatchers.IO) {
        val existingRoutine = existingId?.takeIf { it.isNotBlank() }?.let { id ->
            db.routineDao().getRoutinesOnce().firstOrNull { it.id == id }
        }
        val id = existingId?.takeIf { it.isNotBlank() } ?: "custom-${System.currentTimeMillis()}"
        val now = System.currentTimeMillis()
        val distinctDays = blocks.mapNotNull { it.dayOfWeek ?: scheduledDay }.distinct().sorted()
        val resolvedPrimaryDay = scheduledDay ?: distinctDays.firstOrNull()
        val routine = RoutineEntity(
            id = id,
            name = name.trim(),
            scheduledDay = resolvedPrimaryDay,
            notes = notes.trim(),
            createdAtMs = existingRoutine?.createdAtMs ?: now,
            syncState = "pending",
            templateId = templateId ?: existingRoutine?.templateId
        )
        val normalized = blocks.mapIndexed { i, b ->
            b.copy(
                id = b.id.ifBlank { UUID.randomUUID().toString() },
                routineId = id,
                blockOrder = i,
                dayOfWeek = b.dayOfWeek ?: resolvedPrimaryDay
            )
        }
        db.routineDao().saveRoutineWithBlocks(routine, normalized)

        val userId = currentStorageUserId()
        val envelope = buildAndPersistLocalRoutineEnvelope(userId, updatedAtMs = now)
        enqueue(
            entityType = "user_routines",
            entityId = userId,
            operation = "upsert",
            payload = mapOf("routine" to envelope, "updated_at_ms" to now)
        )
        if (canSyncNow()) syncAll()
    }

    suspend fun deleteRoutine(id: String) = withContext(Dispatchers.IO) {
        db.routineDao().deleteBlocksForRoutine(id)
        db.routineDao().deleteRoutine(id)
        val now = System.currentTimeMillis()
        val isoNow = SupabaseContractConstants.toIsoUtc(now)
        val userId = currentStorageUserId()
        val existingJson = db.routineDao().getUserRoutineState(userId)?.routineJson
        val existingEnvelope = existingJson?.let { runCatching { mapAdapter.fromJson(it) }.getOrNull() }.orEmpty()
        @Suppress("UNCHECKED_CAST")
        val existingList = (existingEnvelope["routines"] as? List<Map<String, Any?>>).orEmpty()
            .filter { it["id"]?.toString() != id }
        val existingDeleted = (existingEnvelope["deletedRoutineIds"] as? List<*>)
            .orEmpty()
            .mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
        val updatedDeleted = (existingDeleted + id).distinct()

        val updatedEnvelope = LinkedHashMap(existingEnvelope)
        updatedEnvelope["routines"] = existingList
        updatedEnvelope["deletedRoutineIds"] = updatedDeleted
        updatedEnvelope["deletedRoutinesUpdatedAt"] = isoNow
        if (updatedEnvelope["activeRoutineId"]?.toString() == id) {
            val fallbackId = existingList.firstOrNull()?.get("id")?.toString().orEmpty()
            updatedEnvelope["activeRoutineId"] = fallbackId.ifBlank { null }
            updatedEnvelope["activeRoutineUpdatedAt"] = isoNow
            prefs.setActiveRoutineId(fallbackId, now)
        }
        @Suppress("UNCHECKED_CAST")
        val weekPlan = (updatedEnvelope["weekPlan"] as? Map<String, Any?>).orEmpty()
            .filterValues { it?.toString() != id }
        updatedEnvelope["weekPlan"] = weekPlan
        updatedEnvelope["weekPlanUpdatedAt"] = isoNow

        db.routineDao().upsertUserRoutineState(
            UserRoutineStateEntity(
                userId = userId,
                routineJson = mapAdapter.toJson(updatedEnvelope),
                updatedAtMs = now,
                syncState = "pending"
            )
        )
        enqueue(
            entityType = "user_routines",
            entityId = userId,
            operation = "upsert",
            payload = mapOf("routine" to updatedEnvelope, "updated_at_ms" to now)
        )
        if (canSyncNow()) syncAll()
    }

    suspend fun setActiveRoutine(routineId: String) = withContext(Dispatchers.IO) {
        val cleanId = routineId.trim()
        val now = System.currentTimeMillis()
        val isoNow = SupabaseContractConstants.toIsoUtc(now)
        prefs.setActiveRoutineId(cleanId, now)
        val userId = currentStorageUserId()
        val existingJson = db.routineDao().getUserRoutineState(userId)?.routineJson
        val existingEnvelope = existingJson?.let { runCatching { mapAdapter.fromJson(it) }.getOrNull() }.orEmpty()
        val updatedEnvelope = LinkedHashMap<String, Any?>(existingEnvelope)
        updatedEnvelope["activeRoutineId"] = cleanId.ifBlank { null }
        updatedEnvelope["activeRoutineUpdatedAt"] = isoNow
        db.routineDao().upsertUserRoutineState(
            UserRoutineStateEntity(
                userId = userId,
                routineJson = mapAdapter.toJson(updatedEnvelope),
                updatedAtMs = now,
                syncState = "pending"
            )
        )
        enqueue(
            entityType = "user_routines",
            entityId = userId,
            operation = "upsert",
            payload = mapOf("routine" to updatedEnvelope, "updated_at_ms" to now)
        )
        if (canSyncNow()) syncAll()
    }

    private suspend fun currentStorageUserId(): String =
        prefs.sessionFlow.first().userId.ifBlank { "local" }

    private suspend fun buildAndPersistLocalRoutineEnvelope(
        userId: String,
        updatedAtMs: Long
    ): Map<String, Any?> {
        val prevState = db.routineDao().getUserRoutineState(userId)
        val baseEnvelope = prevState?.routineJson
            ?.let { runCatching { mapAdapter.fromJson(it) }.getOrNull() }
            .orEmpty()
        val exercisesById = db.exerciseDao().getAllOnce().associateBy { it.id }
        val routines = db.routineDao().getRoutinesOnce()
        val isoNow = SupabaseContractConstants.toIsoUtc(updatedAtMs)

        // Preserve unknown keys on both envelope and existing routine maps
        @Suppress("UNCHECKED_CAST")
        val prevRoutinesById = (baseEnvelope["routines"] as? List<Map<String, Any?>>)
            .orEmpty()
            .mapNotNull { r -> r["id"]?.toString()?.let { it to r } }
            .toMap()

        val encodedRoutines = routines.map { r ->
            val blocks = db.routineDao().getBlocksForRoutine(r.id)
            val prevRoutine = prevRoutinesById[r.id].orEmpty()
            val mergedRoutine = LinkedHashMap<String, Any?>(prevRoutine)
            mergedRoutine["id"] = r.id
            mergedRoutine["name"] = r.name
            mergedRoutine["description"] = r.notes
            if (!r.templateId.isNullOrBlank()) {
                mergedRoutine["templateId"] = r.templateId
            }
            mergedRoutine["isCustom"] = (prevRoutine["isCustom"] as? Boolean) ?: true
            mergedRoutine["createdAt"] = prevRoutine["createdAt"] ?: SupabaseContractConstants.toIsoUtc(r.createdAtMs)
            mergedRoutine["updatedAt"] = isoNow

            @Suppress("UNCHECKED_CAST")
            val prevDays = (prevRoutine["days"] as? Map<String, Any?>).orEmpty()
            val blocksByDay = blocks.groupBy { (it.dayOfWeek ?: r.scheduledDay ?: 0).coerceIn(0, 6) }
            val newDays = LinkedHashMap<String, Any?>()

            SupabaseContractConstants.WEEKDAY_KEYS.forEachIndexed { dayIdx, dayKey ->
                @Suppress("UNCHECKED_CAST")
                val prevDayObj = prevDays[dayKey] as? Map<String, Any?>
                val dayBlocks = blocksByDay[dayIdx].orEmpty().sortedBy { it.blockOrder }
                val encodedExercises = dayBlocks.map { b ->
                    val ex = exercisesById[b.exerciseId]
                    val item = linkedMapOf<String, Any?>()
                    item["name"] = ex?.nameEs ?: b.exerciseId
                    item["sets"] = b.targetSets
                    if (b.targetReps.isNotBlank()) item["reps"] = b.targetReps
                    if (b.targetDurationSec != null && b.targetDurationSec > 0) {
                        item["mode"] = "time"
                        item["durationSeconds"] = b.targetDurationSec
                    } else {
                        item["mode"] = "reps"
                    }
                    item["blockType"] = b.blockType
                    item["restSeconds"] = b.restSeconds
                    if (b.perSide) item["perSide"] = true
                    if (!b.supersetId.isNullOrBlank()) item["supersetId"] = b.supersetId
                    if (b.notes.isNotBlank()) item["notes"] = b.notes
                    if (ex != null && ex.loadType.isNotBlank()) item["load_type"] = ex.loadType
                    item
                }
                val dayName = prevDayObj?.get("name")?.toString()?.takeIf { it.isNotBlank() }
                    ?: if (dayBlocks.isNotEmpty() && blocksByDay.size == 1) r.name else ""
                val dayEntry = linkedMapOf<String, Any?>()
                if (prevDayObj != null) {
                    prevDayObj.forEach { (k, v) ->
                        if (k != "name" && k != "exercises") dayEntry[k] = v
                    }
                }
                dayEntry["name"] = dayName
                dayEntry["exercises"] = encodedExercises
                newDays[dayKey] = dayEntry
            }
            mergedRoutine["days"] = newDays
            mergedRoutine
        }

        val weekPlan = LinkedHashMap<String, Any?>()
        routines.forEach { r ->
            val blocks = db.routineDao().getBlocksForRoutine(r.id)
            val activeDays = blocks.mapNotNull { it.dayOfWeek }.distinct()
            if (activeDays.size <= 1) {
                val dayKey = UserRoutinesMerger.weekdayKeyForIndex(activeDays.firstOrNull() ?: r.scheduledDay)
                if (dayKey != null) weekPlan[dayKey] = r.id
            } else {
                activeDays.forEach { dayIdx ->
                    val dayKey = UserRoutinesMerger.weekdayKeyForIndex(dayIdx)
                    if (dayKey != null && !weekPlan.containsKey(dayKey)) {
                        weekPlan[dayKey] = r.id
                    }
                }
            }
        }

        val envelope = LinkedHashMap<String, Any?>(baseEnvelope)
        envelope["routines"] = encodedRoutines
        if (routines.isNotEmpty() && envelope["activeRoutineId"] == null) {
            val preferredActive = prefs.preferencesFlow.first().activeRoutineId
                .takeIf { id -> id.isNotBlank() && routines.any { it.id == id } }
                ?: routines.first().id
            envelope["activeRoutineId"] = preferredActive
            envelope["activeRoutineUpdatedAt"] = isoNow
            prefs.setActiveRoutineId(preferredActive, updatedAtMs)
        }
        envelope["weekPlan"] = weekPlan
        envelope["weekPlanUpdatedAt"] = isoNow

        db.routineDao().upsertUserRoutineState(
            UserRoutineStateEntity(
                userId = userId,
                routineJson = mapAdapter.toJson(envelope),
                updatedAtMs = updatedAtMs,
                syncState = "pending"
            )
        )
        return envelope
    }

    internal suspend fun projectRemoteEnvelopeToLocalTables(envelope: Map<String, Any?>) {
        val exercises = db.exerciseDao().getAllOnce()
        val exIdByNormName = buildMap {
            exercises.forEach { ex ->
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEs), ex.id)
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEn), ex.id)
            }
        }
        val deletedIds = (envelope["deletedRoutineIds"] as? List<*>)
            .orEmpty()
            .mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            .toSet()
        val deletedAtMs = UserRoutinesMerger.parseTimestamp(envelope["deletedRoutinesUpdatedAt"])

        deletedIds.forEach { delId ->
            db.routineDao().deleteBlocksForRoutine(delId)
            db.routineDao().deleteRoutine(delId)
        }

        @Suppress("UNCHECKED_CAST")
        val remoteRoutines = (envelope["routines"] as? List<Map<String, Any?>>).orEmpty()
        @Suppress("UNCHECKED_CAST")
        val weekPlan = (envelope["weekPlan"] as? Map<String, Any?>).orEmpty()
        val dayIndexByRoutineId = weekPlan.entries.mapNotNull { (dayKey, rId) ->
            val idx = UserRoutinesMerger.indexForWeekdayKey(dayKey)
            val idStr = rId?.toString()
            if (idx != null && !idStr.isNullOrBlank()) idStr to idx else null
        }.toMap()

        remoteRoutines.forEach { r ->
            val rId = r["id"]?.toString() ?: return@forEach
            val updatedMs = maxOf(
                UserRoutinesMerger.parseTimestamp(r["updatedAt"]),
                UserRoutinesMerger.parseTimestamp(r["createdAt"])
            )
            if (rId in deletedIds && (deletedAtMs == 0L || deletedAtMs >= updatedMs)) {
                db.routineDao().deleteBlocksForRoutine(rId)
                db.routineDao().deleteRoutine(rId)
                return@forEach
            }

            val rName = r["name"]?.toString().orEmpty().ifBlank { "Rutina" }
            val rDesc = r["description"]?.toString().orEmpty()
            val tplId = r["templateId"]?.toString()?.takeIf { it.isNotBlank() }
            val createdMs = UserRoutinesMerger.parseTimestamp(r["createdAt"]).takeIf { it > 0L }
                ?: System.currentTimeMillis()
            @Suppress("UNCHECKED_CAST")
            val days = (r["days"] as? Map<String, Any?>).orEmpty()
            var firstNonEmptyDay: Int? = null
            val blockEntities = mutableListOf<RoutineBlockEntity>()

            SupabaseContractConstants.WEEKDAY_KEYS.forEachIndexed { dayIdx, dayKey ->
                @Suppress("UNCHECKED_CAST")
                val dayObj = days[dayKey] as? Map<String, Any?> ?: return@forEachIndexed
                @Suppress("UNCHECKED_CAST")
                val dayExercises = (dayObj["exercises"] as? List<Map<String, Any?>>).orEmpty()
                if (dayExercises.isNotEmpty() && firstNonEmptyDay == null) firstNonEmptyDay = dayIdx
                dayExercises.forEach { exMap ->
                    val rawName = exMap["name"]?.toString().orEmpty()
                    if (rawName.isBlank()) return@forEach
                    val resolvedId = exIdByNormName[SupabaseContractConstants.normalizeExerciseKey(rawName)] ?: rawName
                    val mode = exMap["mode"]?.toString()
                    val durationSec = (exMap["durationSeconds"] as? Number)?.toInt()
                    val sets = (exMap["sets"] as? Number)?.toInt() ?: 3
                    val reps = exMap["reps"]?.toString()?.takeIf { it.isNotBlank() } ?: "8-12"
                    val restSec = (exMap["restSeconds"] as? Number)?.toInt()?.coerceIn(15, 600) ?: 90
                    val blockType = exMap["blockType"]?.toString()?.takeIf { it.isNotBlank() }
                        ?: if (mode == "time" && durationSec != null) "timed_test" else "strength"
                    blockEntities.add(
                        RoutineBlockEntity(
                            id = "${rId}_${dayKey}_${blockEntities.size}",
                            routineId = rId,
                            exerciseId = resolvedId,
                            blockOrder = blockEntities.size,
                            blockType = blockType,
                            targetSets = sets.coerceAtLeast(1),
                            targetReps = reps,
                            targetDurationSec = durationSec,
                            restSeconds = restSec,
                            perSide = exMap["perSide"] as? Boolean ?: false,
                            supersetId = exMap["supersetId"]?.toString(),
                            notes = exMap["notes"]?.toString().orEmpty(),
                            dayOfWeek = dayIdx
                        )
                    )
                }
            }

            val detectedDay = firstNonEmptyDay ?: dayIndexByRoutineId[rId]
            db.routineDao().saveRoutineWithBlocks(
                RoutineEntity(
                    id = rId,
                    name = rName,
                    scheduledDay = detectedDay,
                    notes = rDesc,
                    createdAtMs = createdMs,
                    syncState = "synced",
                    templateId = tplId
                ),
                blockEntities
            )
        }

        val remoteActiveId = envelope["activeRoutineId"]?.toString()?.takeIf { it.isNotBlank() }
        val remoteActiveTs = UserRoutinesMerger.parseTimestamp(envelope["activeRoutineUpdatedAt"])
        val localPrefs = prefs.preferencesFlow.first()
        if (remoteActiveId != null && (localPrefs.activeRoutineId.isBlank() || remoteActiveTs >= localPrefs.activeRoutineSelectedAtMs)) {
            prefs.setActiveRoutineId(remoteActiveId, maxOf(remoteActiveTs, System.currentTimeMillis()))
        }
    }

    // ---- Cardio (Contract #7: save_cardio_session RPC) ----

    suspend fun saveCardioSession(
        modality: String,
        durationMinutes: Int,
        distanceKm: Double,
        caloriesKcal: Int,
        avgHr: Int?,
        maxHr: Int?,
        notes: String,
        source: String = "manual",
        gpsPointsJson: String = ""
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val session = prefs.sessionFlow.first()
        val id = UUID.randomUUID().toString()
        val item = CardioSessionEntity(
            id = id,
            clientId = id,
            modality = modality,
            dateIso = DateUtil.todayIso(),
            durationMinutes = durationMinutes.coerceAtLeast(1),
            distanceKm = distanceKm.coerceAtLeast(0.0),
            caloriesKcal = caloriesKcal.coerceAtLeast(0),
            avgHr = avgHr,
            maxHr = maxHr,
            source = source,
            notes = notes.trim(),
            gpsPointsJson = gpsPointsJson,
            createdAtMs = now,
            syncState = "pending"
        )
        db.cardioDao().upsert(item)
        // Note: cardio_sessions table has no client_id column — omit clientId from remote payload
        val payload = CardioPayloadBuilder.buildSaveCardioPayload(
            userId = session.userId,
            clientId = null,
            type = item.modality,
            startedAtIso = SupabaseContractConstants.toIsoUtc(now),
            duration = item.durationMinutes,
            distance = item.distanceKm.takeIf { it > 0.0 },
            calories = item.caloriesKcal.takeIf { it > 0 },
            notes = item.notes.takeIf { it.isNotBlank() }
        )
        enqueue("cardio", item.id, "upsert", payload)
        if (canSyncNow()) syncAll()
    }

    suspend fun deleteCardioSession(id: String) = withContext(Dispatchers.IO) {
        db.cardioDao().delete(id)
        enqueue("cardio", id, "delete", mapOf("id" to id))
        if (canSyncNow()) syncAll()
    }

    // ---- Body Measurements (Contract #6: date, on_conflict=user_id,date) ----

    suspend fun upsertBodyMeasurement(
        dateIso: String,
        weightKg: Double,
        bodyFatPct: Double?,
        muscleMassKg: Double?,
        notes: String
    ) = withContext(Dispatchers.IO) {
        val entry = BodyMeasurementEntity(
            dateIso = dateIso,
            weightKg = weightKg,
            bodyFatPct = bodyFatPct,
            muscleMassKg = muscleMassKg,
            notes = notes.trim(),
            updatedAtMs = System.currentTimeMillis(),
            syncState = "pending"
        )
        db.bodyDao().upsertMeasurement(entry)
        db.bodyDao().insertProgressLog(
            ProgressLogEntity(dateIso = dateIso, eventType = "body_weight", valueKg = weightKg, note = notes.trim())
        )
        // Note: muscle_mass_kg does NOT exist on backend body_measurements — kept strictly local.
        enqueue(
            "body_measurement",
            dateIso,
            "upsert",
            mapOf(
                "date" to dateIso,
                "weight_kg" to weightKg,
                "body_fat_pct" to bodyFatPct,
                "notes" to notes.trim().takeIf { it.isNotBlank() }
            )
        )
        if (canSyncNow()) syncAll()
    }

    suspend fun bulkImportMissingWeights(raw: String): Int = withContext(Dispatchers.IO) {
        val existing = db.bodyDao().getAllDates().toSet()
        val parsed = BulkWeightParser.parseGapsOnly(raw, existing)
        if (parsed.isEmpty()) return@withContext 0
        val entities = parsed.map {
            BodyMeasurementEntity(
                dateIso = it.dateIso,
                weightKg = it.weightKg,
                notes = "import",
                syncState = "pending"
            )
        }
        db.bodyDao().insertMissingMeasurements(entities)
        entities.forEach {
            enqueue(
                "body_measurement",
                it.dateIso,
                "upsert",
                mapOf("date" to it.dateIso, "weight_kg" to it.weightKg, "notes" to "import")
            )
        }
        if (canSyncNow()) syncAll()
        entities.size
    }

    suspend fun deleteBodyMeasurement(dateIso: String) = withContext(Dispatchers.IO) {
        db.bodyDao().deleteMeasurement(dateIso)
        enqueue("body_measurement", dateIso, "delete", mapOf("date" to dateIso))
        if (canSyncNow()) syncAll()
    }

    // ---- Health Connect ----

    fun healthConnectStatus(): HealthConnectStatus = healthConnect.getStatus()

    suspend fun syncHealthConnectToday(): Result<WearableDailyEntity> = withContext(Dispatchers.IO) {
        healthConnect.readDailySummary(daysAgo = 0).onSuccess { daily ->
            db.wearableDao().upsertDaily(daily)
        }
    }

    // ---- Exercise UUID Mapping ----

    private suspend fun buildExerciseUuidMap(): Map<String, String> {
        val all = db.exerciseDao().getAllOnce()
        val uuidByNormName = buildMap {
            all.filter { SupabaseContractConstants.isServerUuid(it.id) }.forEach { ex ->
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEs), ex.id)
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEn), ex.id)
            }
        }
        return all.associate { ex ->
            val mapped = if (SupabaseContractConstants.isServerUuid(ex.id)) {
                ex.id
            } else {
                uuidByNormName[SupabaseContractConstants.normalizeExerciseKey(ex.nameEs)]
                    ?: uuidByNormName[SupabaseContractConstants.normalizeExerciseKey(ex.nameEn)]
                    ?: ex.id
            }
            ex.id to mapped
        }
    }

    private suspend fun resolveServerExerciseId(localId: String): String {
        if (SupabaseContractConstants.isServerUuid(localId)) return localId
        val local = db.exerciseDao().getById(localId) ?: return localId
        val all = db.exerciseDao().getAllOnce().filter { SupabaseContractConstants.isServerUuid(it.id) }
        val keyEs = SupabaseContractConstants.normalizeExerciseKey(local.nameEs)
        val keyEn = SupabaseContractConstants.normalizeExerciseKey(local.nameEn)
        return all.firstOrNull {
            SupabaseContractConstants.normalizeExerciseKey(it.nameEs) == keyEs ||
                SupabaseContractConstants.normalizeExerciseKey(it.nameEn) == keyEn
        }?.id ?: localId
    }

    // ---- Outbox & Sync Engine (Phase 3: single-flight 401 refresh, no permanent loops, account isolation) ----

    private suspend fun enqueue(
        entityType: String,
        entityId: String,
        operation: String,
        payload: Map<String, Any?>
    ) {
        val userId = prefs.sessionFlow.first().userId
        val sanitized = WorkoutPayloadBuilder.sanitizeOmitBlanks(payload)
        val json = mapAdapter.toJson(sanitized)
        db.outboxDao().enqueue(
            SyncOutboxEntity(
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = json,
                ownerUserId = userId,
                status = "pending"
            )
        )
    }

    private suspend fun canSyncNow(): Boolean {
        if (!SupabaseConfig.isConfigured) return false
        return prefs.sessionFlow.first().isSignedIn
    }

    suspend fun syncAll(manualForceRetry: Boolean = false): SyncResultSummary = withContext(Dispatchers.IO) {
        if (!SupabaseConfig.isConfigured) {
            return@withContext SyncResultSummary(0, 0, 0, 0, 0, "SUPABASE_NOT_CONFIGURED")
        }
        var session = prefs.sessionFlow.first()
        if (!session.isSignedIn) {
            return@withContext SyncResultSummary(0, 0, 0, 0, 0, "NOT_SIGNED_IN")
        }
        cachedAccessToken = session.accessToken

        // 1. Push pending outbox items scoped to current user only
        val pending = db.outboxDao().getPendingForUser(session.userId)
        var pushed = 0
        var failed = 0
        var heldWorkouts = 0
        var authExpired = false

        for (item in pending) {
            if (authExpired) break

            // Contract #2: hold workout upserts untouched when WORKOUT_UPLOAD_ENABLED = false
            if (item.entityType == "workout" && item.operation == "upsert" && !WORKOUT_UPLOAD_ENABLED) {
                heldWorkouts++
                continue
            }

            if (!manualForceRetry && item.retryCount >= SupabaseContractConstants.MAX_AUTO_RETRIES) {
                continue
            }

            val payload = runCatching { mapAdapter.fromJson(item.payloadJson) }.getOrNull() ?: emptyMap()
            var code = executeOutboxItem(item.entityType, item.operation, session.userId, payload)
            var action = OutboxErrorClassifier.classify(code, item.entityType, item.operation, item.retryCount)

            if (action is OutboxAction.RefreshAndRetryOnce) {
                val failedToken = cachedAccessToken
                val refreshed = refreshSessionSingleFlight(failedToken)
                if (refreshed != null) {
                    session = refreshed
                    cachedAccessToken = session.accessToken
                    code = executeOutboxItem(item.entityType, item.operation, session.userId, payload)
                    action = OutboxErrorClassifier.classify(code, item.entityType, item.operation, item.retryCount)
                    if (action is OutboxAction.RefreshAndRetryOnce) {
                        authExpired = true
                        failed++
                        continue
                    }
                } else {
                    authExpired = true
                    failed++
                    continue
                }
            }

            when (action) {
                OutboxAction.MarkSynced -> {
                    db.outboxDao().remove(item.id)
                    when (item.entityType) {
                        "workout" -> db.workoutDao().updateSyncState(item.entityId, "synced")
                        "cardio" -> db.cardioDao().updateSyncState(item.entityId, "synced")
                        "exercise" -> db.exerciseDao().updateSyncState(item.entityId, "synced")
                        "exercise_goal" -> db.personalRecordDao().updateGoalSyncState(item.entityId, "synced")
                        "user_routines" -> {
                            db.routineDao().getUserRoutineState(item.entityId)?.let { st ->
                                db.routineDao().upsertUserRoutineState(st.copy(syncState = "synced"))
                            }
                        }
                    }
                    pushed++
                }
                OutboxAction.HoldWorkoutUpload -> {
                    heldWorkouts++
                }
                is OutboxAction.PermanentFailure -> {
                    db.outboxDao().markPermanentError(item.id, "HTTP ${action.code}")
                    failed++
                }
                is OutboxAction.TransientFailure -> {
                    db.outboxDao().markRetry(item.id, "HTTP ${action.code}")
                    failed++
                }
                OutboxAction.RefreshAndRetryOnce -> {
                    authExpired = true
                    failed++
                }
            }
        }

        if (authExpired) {
            return@withContext SyncResultSummary(
                pushed = pushed,
                pulledExercises = 0,
                pulledRoutines = 0,
                pulledWorkouts = 0,
                failed = failed,
                message = "AUTH_EXPIRED",
                heldWorkouts = heldWorkouts
            )
        }

        // 2. Pull remote data (exercises, user_routines, paginated workouts, bilbo, PRs, goals, cardio, body, progression_log)
        val (pulledEx, pulledRout, pulledWorkouts) = pullRemoteData(session.userId)
        if (failed == 0) {
            prefs.updateLastSynced(System.currentTimeMillis())
        }
        val statusMsg = when {
            failed > 0 -> "PARTIAL"
            heldWorkouts > 0 -> "WORKOUT_UPLOAD_PAUSED"
            else -> "OK"
        }
        SyncResultSummary(
            pushed = pushed,
            pulledExercises = pulledEx,
            pulledRoutines = pulledRout,
            pulledWorkouts = pulledWorkouts,
            failed = failed,
            message = statusMsg,
            heldWorkouts = heldWorkouts
        )
    }

    private suspend fun pullRemoteData(userId: String): Triple<Int, Int, Int> {
        var exCount = 0
        var routineCount = 0
        var workoutCount = 0

        // Exercises & favorites (match local pub_* entries by normalized ES/EN name so local prefs survive)
        val pendingExIds = db.exerciseDao().getPendingIds().toSet()
        val existingList = db.exerciseDao().getAllOnce()
        val existingById = existingList.associateBy { it.id }
        val existingByNormName = buildMap {
            existingList.forEach { ex ->
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEs), ex)
                put(SupabaseContractConstants.normalizeExerciseKey(ex.nameEn), ex)
            }
        }
        val favIds = runCatching {
            val favRes = supabaseClient.api.getExerciseFavorites()
            if (favRes.isSuccessful) favRes.body().orEmpty().map { it.exerciseId }.toSet() else emptySet()
        }.getOrDefault(emptySet())

        val remoteExercises = runCatching {
            val rpcRes = supabaseClient.api.getExercisesWithUsage()
            if (rpcRes.isSuccessful && !rpcRes.body().isNullOrEmpty()) rpcRes.body()!!
            else supabaseClient.api.getExercises().body().orEmpty()
        }.getOrDefault(emptyList())

        if (remoteExercises.isNotEmpty()) {
            val merged = remoteExercises.filter { it.id !in pendingExIds }.map { dto ->
                val local = existingById[dto.id]
                    ?: existingByNormName[SupabaseContractConstants.normalizeExerciseKey(dto.name)]
                    ?: dto.nameEn?.let { existingByNormName[SupabaseContractConstants.normalizeExerciseKey(it)] }
                ExerciseEntity(
                    id = dto.id,
                    nameEs = dto.name,
                    nameEn = dto.nameEn ?: local?.nameEn ?: dto.name,
                    muscleGroup = dto.muscleGroup,
                    muscleDetail = dto.muscleDetail ?: local?.muscleDetail.orEmpty(),
                    equipment = dto.equipment,
                    movement = dto.movement ?: local?.movement ?: "compound",
                    loadType = dto.loadType ?: local?.loadType ?: "external",
                    bilateral = dto.bilateral ?: local?.bilateral ?: true,
                    descriptionEs = dto.description ?: local?.descriptionEs.orEmpty(),
                    descriptionEn = local?.descriptionEn ?: dto.description.orEmpty(),
                    isPublic = dto.isPublic,
                    isFavorite = dto.id in favIds || (local?.isFavorite == true),
                    personalNote = local?.personalNote.orEmpty(),
                    usageCount = dto.usageCount ?: local?.usageCount ?: 0,
                    userId = dto.userId ?: userId.takeIf { !dto.isPublic },
                    syncState = "synced"
                )
            }
            db.exerciseDao().upsertAll(merged)
            exCount = merged.size
        }

        // Contract #1: Pull user_routines JSONB and merge without dropping unknown keys
        runCatching {
            val rowRes = supabaseClient.api.getUserRoutines("eq.$userId")
            if (rowRes.isSuccessful) {
                val remoteEnvelope = rowRes.body().orEmpty().firstOrNull()?.routine.orEmpty()
                val localState = db.routineDao().getUserRoutineState(userId)
                val localEnvelope = localState?.routineJson
                    ?.let { runCatching { mapAdapter.fromJson(it) }.getOrNull() }
                    .orEmpty()
                if (remoteEnvelope.isNotEmpty() || localEnvelope.isNotEmpty()) {
                    val merged = UserRoutinesMerger.mergeEnvelopes(remoteEnvelope, localEnvelope)
                    db.routineDao().upsertUserRoutineState(
                        UserRoutineStateEntity(
                            userId = userId,
                            routineJson = mapAdapter.toJson(merged),
                            updatedAtMs = System.currentTimeMillis(),
                            syncState = "synced"
                        )
                    )
                    projectRemoteEnvelopeToLocalTables(merged)
                    @Suppress("UNCHECKED_CAST")
                    routineCount = (merged["routines"] as? List<Map<String, Any?>>)?.size ?: 0
                }
            }
        }

        // Contract #3: Paginate get_workouts_with_sets where p_limit counts SERIES, merging without cutting workouts.
        // The RPC serves flat rows (one per set) since migration 20261210120000_bilbo_method;
        // RemoteWorkoutParser regroups them and still accepts the legacy nested shape.
        runCatching {
            val localWorkouts = db.workoutDao().observeWorkouts().first()
            val existingWorkoutsById = localWorkouts.associateBy { it.id }
            // Workouts saved on this device keep their local id after upload; the server
            // copy arrives with the same client_id. Skipping it keeps the same workout
            // from appearing twice in history (local row + server row).
            val localClientIds = localWorkouts.map { it.clientId }.filter { it.isNotBlank() }.toSet()
            // Red de seguridad adicional: el id servidor difiere del id local de los
            // entrenos guardados en este dispositivo (la RPC se genera su propio uuid)
            // y las filas antiguas ni siquiera traen client_id. Emparejar también por
            // hora de inicio (±3 s) evita que cada pull duplique la misma sesión.
            val localStartedMsSorted = localWorkouts.map { it.startedAtMs }.filter { it > 0L }.sorted()
            fun hasLocalWorkoutStartingAt(iso: String?): Boolean {
                val ms = UserRoutinesMerger.parseTimestamp(iso)
                if (ms <= 0L || localStartedMsSorted.isEmpty()) return false
                return localStartedMsSorted.any { kotlin.math.abs(it - ms) <= 3_000L }
            }
            var cursor: String? = null
            var pages = 0
            val seenWorkouts = mutableSetOf<String>()
            while (pages < 25) {
                val params = linkedMapOf<String, Any>(
                    "p_user_id" to userId,
                    "p_limit" to SupabaseContractConstants.DEFAULT_WORKOUT_PAGE_LIMIT
                )
                if (!cursor.isNullOrBlank()) params["p_cursor"] = cursor
                val wRes = supabaseClient.api.getWorkoutsWithSets(params)
                if (!wRes.isSuccessful) break
                val rawRows = wRes.body().orEmpty()
                if (rawRows.isEmpty()) break
                val page = RemoteWorkoutParser.parse(rawRows)
                if (page.workouts.isEmpty()) break

                page.workouts.forEach { w ->
                    val clientId = w.clientId?.takeIf { it.isNotBlank() }
                    if (clientId != null && clientId in localClientIds && existingWorkoutsById[w.id] == null) {
                        return@forEach
                    }
                    if (existingWorkoutsById[w.id] == null && hasLocalWorkoutStartingAt(w.startedAt)) {
                        return@forEach
                    }
                    val rawSets = (w.sets ?: w.workoutSets).orEmpty()
                    val remoteSets = rawSets.mapIndexed { idx, s ->
                        val setId = s.id.ifBlank { "${w.id}_${s.exerciseId}_${s.setNum ?: s.setOrder ?: idx}" }
                        WorkoutSetEntity(
                            id = setId,
                            workoutId = w.id,
                            exerciseId = s.exerciseId,
                            setOrder = s.setNum?.minus(1)?.coerceAtLeast(0) ?: s.setOrder ?: idx,
                            weightKg = s.weight,
                            reps = s.reps,
                            rir = s.rir,
                            rpe = s.rpe,
                            isWarmup = s.isWarmup,
                            setType = if (s.isWarmup) "normal" else s.setType,
                            durationSeconds = s.durationSeconds,
                            estimatedOneRmKg = s.estimatedOneRm ?: if (s.reps > 0) OneRmCalculator.epley(s.weight, s.reps) else 0.0,
                            completed = true,
                            notes = s.notes.orEmpty()
                        )
                    }
                    val startedMs = UserRoutinesMerger.parseTimestamp(w.startedAt).takeIf { it > 0L }
                        ?: System.currentTimeMillis()
                    val finishedMs = UserRoutinesMerger.parseTimestamp(w.finishedAt).takeIf { it > 0L }
                        ?: startedMs
                    val existingLocal = existingWorkoutsById[w.id]
                    val workoutEntity = WorkoutEntity(
                        id = w.id,
                        clientId = w.clientId?.takeIf { it.isNotBlank() } ?: existingLocal?.clientId ?: w.id,
                        title = w.title?.takeIf { it.isNotBlank() } ?: existingLocal?.title ?: "Entreno",
                        dateIso = w.workoutDate ?: w.date ?: w.startedAt?.take(10) ?: existingLocal?.dateIso ?: DateUtil.todayIso(),
                        startedAtMs = startedMs,
                        finishedAtMs = finishedMs,
                        durationMinutes = w.durationMinutes
                            ?: (((finishedMs - startedMs) / 60_000L).toInt()).coerceAtLeast(1),
                        totalVolumeKg = w.totalVolume ?: remoteSets.filter { !it.isWarmup }.sumOf { it.weightKg * it.reps },
                        completedSets = remoteSets.size,
                        status = w.status ?: existingLocal?.status ?: "completed",
                        workoutType = w.workoutType ?: existingLocal?.workoutType ?: "strength",
                        routineId = existingLocal?.routineId,
                        notes = w.notes?.takeIf { it.isNotBlank() } ?: existingLocal?.notes.orEmpty(),
                        rating = existingLocal?.rating,
                        syncState = "synced"
                    )
                    // Merge sets so a workout split across two pages is never truncated
                    db.workoutDao().mergeWorkoutPage(workoutEntity, remoteSets)
                    val allSets = db.workoutDao().getSetsForWorkout(w.id)
                    if (allSets.size > remoteSets.size) {
                        db.workoutDao().upsertWorkout(
                            workoutEntity.copy(
                                completedSets = allSets.size,
                                totalVolumeKg = allSets.filter { !it.isWarmup }.sumOf { it.weightKg * it.reps }
                            )
                        )
                    }
                    seenWorkouts.add(w.id)
                }
                pages++
                // The flat RPC exposes no next_cursor: rows arrive ordered by started_at
                // DESC, so the oldest timestamp on the page is the keyset cursor. The
                // +1s absorbs the sub-second truncation of parseTimestamp so a workout
                // split across the page boundary is refetched (upserts are idempotent
                // by set id) instead of skipped by the strict `started_at < p_cursor`.
                val next = RemoteWorkoutParser.nextCursorFor(page.lastRowStartedAt)
                if (next.isNullOrBlank() || next == cursor) {
                    break
                }
                if (rawRows.size < SupabaseContractConstants.DEFAULT_WORKOUT_PAGE_LIMIT) {
                    break
                }
                cursor = next
            }
            workoutCount = seenWorkouts.size
        }

        // Contract #9: Bilbo cycles (read-only table pull)
        runCatching {
            val res = supabaseClient.api.getBilboCycles()
            if (res.isSuccessful) {
                val cycles = res.body().orEmpty().mapNotNull { b ->
                    val exId = b.exerciseId ?: return@mapNotNull null
                    BilboCycleEntity(
                        exerciseId = exId,
                        cycleNumber = b.cycleNumber ?: 1,
                        currentWeightKg = b.currentWeight ?: 40.0,
                        incrementKg = b.incrementKg ?: 2.5,
                        bestRepsInCycle = b.maxReps ?: 0,
                        lastDecision = b.decision ?: "hold",
                        syncState = "synced"
                    )
                }
                if (cycles.isNotEmpty()) db.bilboDao().upsertAll(cycles)
            }
        }

        // personal_records (strictly read-only; primary columns: record_type, value_num)
        runCatching {
            val res = supabaseClient.api.getPersonalRecords()
            if (res.isSuccessful) {
                val prs = res.body().orEmpty().map { p ->
                    val w = p.weight ?: p.valueNum ?: 0.0
                    val r = p.reps ?: 1
                    val e1rm = p.oneRm ?: OneRmCalculator.unified(null, p.recordType, p.valueNum, p.weight, p.reps)
                    val valNum = p.valueNum ?: e1rm
                    PersonalRecordEntity(
                        id = p.id.ifBlank { "${p.exerciseId}_${p.recordType}_${p.repBand ?: RepBand.fromReps(r).key}" },
                        exerciseId = p.exerciseId,
                        recordType = p.recordType,
                        weightKg = w,
                        reps = r,
                        oneRmKg = e1rm,
                        valueNum = valNum,
                        repBand = p.repBand ?: RepBand.fromReps(r).key,
                        syncState = "synced"
                    )
                }
                if (prs.isNotEmpty()) db.personalRecordDao().upsertAll(prs)
            }
        }

        // Note: exercise_goals & progression_log do NOT exist on backend — kept strictly local.

        // Cardio pull (cardio_sessions has no client_id column)
        runCatching {
            val res = supabaseClient.api.getCardioSessions()
            if (res.isSuccessful) {
                val items = res.body().orEmpty().map { c ->
                    CardioSessionEntity(
                        id = c.id,
                        clientId = c.id,
                        modality = c.type ?: c.modality ?: "run",
                        dateIso = c.date ?: c.startedAt?.take(10) ?: DateUtil.todayIso(),
                        durationMinutes = c.duration ?: c.durationMinutes ?: 1,
                        distanceKm = c.distance ?: c.distanceKm ?: 0.0,
                        caloriesKcal = c.calories ?: 0,
                        avgHr = c.avgHr,
                        maxHr = c.maxHr,
                        source = c.source,
                        notes = c.notes.orEmpty(),
                        syncState = "synced"
                    )
                }
                if (items.isNotEmpty()) db.cardioDao().upsertAll(items)
            }
        }

        // Body measurements (no muscle_mass_kg column on backend)
        runCatching {
            val res = supabaseClient.api.getBodyMeasurements()
            if (res.isSuccessful) {
                val items = res.body().orEmpty().map { b ->
                    BodyMeasurementEntity(
                        dateIso = b.date,
                        weightKg = b.weightKg,
                        bodyFatPct = b.bodyFatPct,
                        muscleMassKg = null,
                        notes = b.notes.orEmpty(),
                        syncState = "synced"
                    )
                }
                db.bodyDao().insertMissingMeasurements(items)
            }
        }

        return Triple(exCount, routineCount, workoutCount)
    }

    private suspend fun executeOutboxItem(
        entityType: String,
        operation: String,
        userId: String,
        payload: Map<String, Any?>
    ): Int = runCatching {
        when (entityType) {
            "workout" -> {
                if (operation == "delete") {
                    supabaseClient.api.deleteWorkout("eq.${payload["id"]}").code()
                } else {
                    supabaseClient.api.saveWorkoutWithSets(
                        WorkoutPayloadBuilder.sanitizeOmitBlanks(payload)
                    ).code()
                }
            }
            "body_measurement" -> {
                if (operation == "delete") {
                    supabaseClient.api.deleteBodyMeasurement("eq.$userId", "eq.${payload["date"]}").code()
                } else {
                    supabaseClient.api.upsertBodyMeasurement(
                        dto = BodyMeasurementRemoteDto(
                            userId = userId,
                            date = payload["date"]?.toString().orEmpty(),
                            weightKg = (payload["weight_kg"] as? Number)?.toDouble() ?: 0.0,
                            bodyFatPct = (payload["body_fat_pct"] as? Number)?.toDouble(),
                            notes = payload["notes"]?.toString()?.takeIf { it.isNotBlank() }
                        )
                    ).code()
                }
            }
            "cardio" -> {
                if (operation == "delete") {
                    supabaseClient.api.deleteCardioSession("eq.${payload["id"]}").code()
                } else {
                    supabaseClient.api.saveCardioSession(
                        WorkoutPayloadBuilder.sanitizeOmitBlanks(payload + ("p_user_id" to userId))
                    ).code()
                }
            }
            "exercise" -> {
                if (operation == "delete") {
                    supabaseClient.api.deleteExercise("eq.${payload["id"]}").code()
                } else {
                    supabaseClient.api.upsertExercise(
                        dto = ExerciseRemoteDto(
                            id = payload["id"]?.toString().orEmpty(),
                            userId = userId,
                            name = payload["name"]?.toString().orEmpty(),
                            muscleGroup = payload["muscle_group"]?.toString() ?: "chest",
                            equipment = payload["equipment"]?.toString() ?: "barbell",
                            movement = payload["movement"]?.toString(),
                            loadType = payload["load_type"]?.toString() ?: "external",
                            bilateral = payload["bilateral"] as? Boolean ?: true,
                            isPublic = false
                        )
                    ).code()
                }
            }
            "exercise_favorite" -> {
                val exId = payload["exercise_id"]?.toString().orEmpty()
                if (operation == "delete") {
                    supabaseClient.api.deleteExerciseFavorite("eq.$userId", "eq.$exId").code()
                } else {
                    supabaseClient.api.upsertExerciseFavorite(
                        dto = ExerciseFavoriteRemoteDto(userId, exId)
                    ).code()
                }
            }
            "exercise_goal" -> 200 // Local-only: ignore any stale legacy outbox rows
            "bilbo_rpc" -> {
                val exId = payload["p_exercise_id"]?.toString().orEmpty()
                val reps = (payload["p_reps"] as? Number)?.toInt()
                val inc = (payload["p_increment_kg"] as? Number)?.toDouble()
                val rpc = BilboRpcPayload(exerciseId = exId, reps = reps, incrementKg = inc)
                if (operation == "init") {
                    supabaseClient.api.getOrInitBilboCycle(rpc).code()
                } else {
                    supabaseClient.api.proposeNextBilboWeight(rpc).code()
                }
            }
            "user_routines" -> {
                // Contract #1: always read remote, merge by timestamps, preserve unknown keys, then upsert
                val getRes = supabaseClient.api.getUserRoutines("eq.$userId")
                if (!getRes.isSuccessful) return@runCatching getRes.code()
                val remoteEnvelope = getRes.body().orEmpty().firstOrNull()?.routine.orEmpty()
                @Suppress("UNCHECKED_CAST")
                val localEnvelope = (payload["routine"] as? Map<String, Any?>).orEmpty()
                val merged = UserRoutinesMerger.mergeEnvelopes(remoteEnvelope, localEnvelope)
                val nowIso = SupabaseContractConstants.toIsoUtc(System.currentTimeMillis())
                val putCode = supabaseClient.api.upsertUserRoutines(
                    row = UserRoutineRowDto(
                        userId = userId,
                        routine = merged,
                        updatedAt = nowIso
                    )
                ).code()
                if (putCode in 200..299) {
                    db.routineDao().upsertUserRoutineState(
                        UserRoutineStateEntity(
                            userId = userId,
                            routineJson = mapAdapter.toJson(merged),
                            updatedAtMs = System.currentTimeMillis(),
                            syncState = "synced"
                        )
                    )
                }
                putCode
            }
            else -> 200
        }
    }.getOrDefault(-1)

    /** Single-flight JWT refresh guarded by Mutex so concurrent 401s trigger only one refresh call. */
    private suspend fun refreshSessionSingleFlight(failedAccessToken: String?): AuthSession? =
        refreshMutex.withLock {
            val currentSession = prefs.sessionFlow.first()
            if (
                currentSession.isSignedIn &&
                !failedAccessToken.isNullOrBlank() &&
                currentSession.accessToken != failedAccessToken
            ) {
                cachedAccessToken = currentSession.accessToken
                return@withLock currentSession
            }
            val refreshToken = currentSession.refreshToken
            if (refreshToken.isBlank()) return@withLock null
            runCatching {
                val res = supabaseClient.api.refreshToken(RefreshTokenRequest(refreshToken))
                if (!res.isSuccessful) return@runCatching null
                val body = res.body() ?: return@runCatching null
                val newSession = AuthSession(
                    userId = body.user?.id.orEmpty().ifBlank { currentSession.userId },
                    email = body.user?.email.orEmpty().ifBlank { currentSession.email },
                    accessToken = body.accessToken.orEmpty(),
                    refreshToken = body.refreshToken.orEmpty().ifBlank { refreshToken },
                    expiresAtEpochSec = body.expiresAt ?: 0L
                )
                if (newSession.isSignedIn) {
                    cachedAccessToken = newSession.accessToken
                    prefs.saveSession(newSession)
                    newSession
                } else null
            }.getOrNull()
        }

    // ---- Progress Photos (Zero-permission Photo Picker URIs, local Room) ----
    suspend fun saveProgressPhoto(dateIso: String, uriString: String, weightKg: Double?, note: String) =
        withContext(Dispatchers.IO) {
            db.progressPhotoDao().upsert(
                ProgressPhotoEntity(
                    dateIso = dateIso,
                    uriString = uriString,
                    weightKg = weightKg,
                    note = note.trim()
                )
            )
        }

    suspend fun deleteProgressPhoto(id: String) = withContext(Dispatchers.IO) {
        db.progressPhotoDao().delete(id)
    }

    // ---- Routine Templates, Cloning, Reset, Share & Import ----
    private fun findBestExerciseMatch(exercises: List<ExerciseEntity>, queryName: String): ExerciseEntity? {
        val key = SupabaseContractConstants.normalizeExerciseKey(queryName)
        if (key.isBlank()) return null
        return exercises.firstOrNull {
            SupabaseContractConstants.normalizeExerciseKey(it.nameEs) == key ||
                SupabaseContractConstants.normalizeExerciseKey(it.nameEn) == key
        } ?: exercises.firstOrNull {
            SupabaseContractConstants.normalizeExerciseKey(it.nameEs).startsWith(key) ||
                SupabaseContractConstants.normalizeExerciseKey(it.nameEn).startsWith(key)
        } ?: exercises.firstOrNull {
            SupabaseContractConstants.normalizeExerciseKey(it.nameEs).contains(key) ||
                SupabaseContractConstants.normalizeExerciseKey(it.nameEn).contains(key)
        }
    }

    suspend fun installRoutineTemplate(template: RoutineTemplate, language: AppLanguage): String = withContext(Dispatchers.IO) {
        val exercises = db.exerciseDao().getAllOnce()
        val blocks = mutableListOf<RoutineBlockEntity>()
        val resolvedDays = template.resolvedDays()
        var orderCounter = 0

        resolvedDays.forEach { (dayIdx, dayExercises) ->
            dayExercises.forEach { te ->
                val matched = findBestExerciseMatch(exercises, te.matchNameEs) ?: exercises.firstOrNull()
                blocks.add(
                    RoutineBlockEntity(
                        routineId = "",
                        exerciseId = matched?.id ?: te.matchNameEs,
                        blockOrder = orderCounter++,
                        blockType = te.blockType,
                        targetSets = te.sets,
                        targetReps = te.reps,
                        targetDurationSec = if (te.blockType == "timed_test") te.reps.filter { it.isDigit() }.toIntOrNull() else null,
                        restSeconds = te.restSeconds,
                        dayOfWeek = dayIdx
                    )
                )
            }
        }
        val cloneId = "custom-${System.currentTimeMillis()}-${(100..999).random()}"
        saveRoutine(
            name = if (language == AppLanguage.ES) template.nameEs else template.nameEn,
            scheduledDay = resolvedDays.keys.firstOrNull() ?: template.scheduledDay,
            notes = if (language == AppLanguage.ES) template.descEs else template.descEn,
            blocks = blocks,
            existingId = cloneId,
            templateId = template.id
        )
        cloneId
    }

    /**
     * Finds a predefined template matching either templateId or routine name,
     * tombstones/deletes any flattened or corrupted copies, and clones a clean multi-day routine.
     */
    suspend fun resetRoutineToTemplate(routineOrTemplateId: String, language: AppLanguage): Boolean = withContext(Dispatchers.IO) {
        val existingRoutines = db.routineDao().getRoutinesOnce()
        val targetRoutine = existingRoutines.firstOrNull { it.id == routineOrTemplateId }
        val template = findMatchingTemplate(routineOrTemplateId, targetRoutine) ?: return@withContext false

        val tplKeyEs = SupabaseContractConstants.normalizeExerciseKey(template.nameEs)
        val tplKeyEn = SupabaseContractConstants.normalizeExerciseKey(template.nameEn)
        val baseKey = tplKeyEs.substringBefore("—").trim().takeIf { it.length >= 4 } ?: tplKeyEs

        val matchingIds = existingRoutines.filter { r ->
            r.id == routineOrTemplateId ||
                r.templateId == template.id ||
                SupabaseContractConstants.normalizeExerciseKey(r.name).contains(tplKeyEs) ||
                SupabaseContractConstants.normalizeExerciseKey(r.name).contains(tplKeyEn) ||
                (baseKey.length >= 5 && SupabaseContractConstants.normalizeExerciseKey(r.name).contains(baseKey))
        }.map { it.id }.distinct()

        matchingIds.forEach { oldId ->
            deleteRoutine(oldId)
        }
        installRoutineTemplate(template, language)
        true
    }

    private fun findMatchingTemplate(routineOrTemplateId: String, routine: RoutineEntity?): RoutineTemplate? {
        PrepopulateRoutines.templates.firstOrNull { it.id == routineOrTemplateId }?.let { return it }
        routine?.templateId?.let { tid ->
            PrepopulateRoutines.templates.firstOrNull { it.id == tid }?.let { return it }
        }
        val normName = SupabaseContractConstants.normalizeExerciseKey(routine?.name.orEmpty())
        if (normName.isBlank()) return null
        return PrepopulateRoutines.templates.firstOrNull { tpl ->
            val es = SupabaseContractConstants.normalizeExerciseKey(tpl.nameEs)
            val en = SupabaseContractConstants.normalizeExerciseKey(tpl.nameEn)
            val shortEs = es.substringBefore("—").trim()
            normName.contains(es) || normName.contains(en) ||
                (shortEs.length >= 5 && normName.contains(shortEs))
        }
    }

    suspend fun exportRoutineJson(routineId: String): String = withContext(Dispatchers.IO) {
        val routine = db.routineDao().getRoutinesOnce().firstOrNull { it.id == routineId } ?: return@withContext ""
        val blocks = db.routineDao().getBlocksForRoutine(routineId)
        val exById = db.exerciseDao().getAllOnce().associateBy { it.id }
        val payload = mapOf<String, Any?>(
            "schema" to "gymlog_routine_v1",
            "name" to routine.name,
            "notes" to routine.notes,
            "scheduledDay" to routine.scheduledDay,
            "blocks" to blocks.map { b ->
                mapOf(
                    "exercise" to (exById[b.exerciseId]?.nameEs ?: b.exerciseId),
                    "sets" to b.targetSets,
                    "reps" to b.targetReps,
                    "blockType" to b.blockType,
                    "durationSeconds" to b.targetDurationSec,
                    "restSeconds" to b.restSeconds,
                    "perSide" to b.perSide,
                    "supersetId" to b.supersetId,
                    "notes" to b.notes
                )
            }
        )
        mapAdapter.toJson(payload)
    }

    suspend fun importRoutineJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val map = mapAdapter.fromJson(rawJson.trim()) ?: error("Invalid JSON")
            val name = map["name"]?.toString()?.takeIf { it.isNotBlank() } ?: "Rutina importada"
            val notes = map["notes"]?.toString().orEmpty()
            val scheduledDay = (map["scheduledDay"] as? Number)?.toInt()
            val exercises = db.exerciseDao().getAllOnce()
            @Suppress("UNCHECKED_CAST")
            val rawBlocks = (map["blocks"] as? List<Map<String, Any?>>).orEmpty()
            val blocks = rawBlocks.mapIndexed { idx, b ->
                val exName = b["exercise"]?.toString().orEmpty()
                val matched = findBestExerciseMatch(exercises, exName)
                RoutineBlockEntity(
                    routineId = "",
                    exerciseId = matched?.id ?: exName,
                    blockOrder = idx,
                    blockType = b["blockType"]?.toString() ?: "strength",
                    targetSets = (b["sets"] as? Number)?.toInt() ?: 3,
                    targetReps = b["reps"]?.toString() ?: "8-12",
                    targetDurationSec = (b["durationSeconds"] as? Number)?.toInt(),
                    restSeconds = (b["restSeconds"] as? Number)?.toInt() ?: 90,
                    perSide = b["perSide"] as? Boolean ?: false,
                    supersetId = b["supersetId"]?.toString(),
                    notes = b["notes"]?.toString().orEmpty()
                )
            }
            saveRoutine(name, scheduledDay, notes, blocks)
            name
        }
    }

    // ---- Export / Import (CSV, Excel SpreadsheetML, JSON) ----
    private suspend fun buildCsvRows(): List<CsvWorkoutRow> {
        val workouts = db.workoutDao().observeWorkouts().first().associateBy { it.id }
        val exercises = db.exerciseDao().getAllOnce().associateBy { it.id }
        return db.workoutDao().observeAllSets().first().mapNotNull { s ->
            val w = workouts[s.workoutId] ?: return@mapNotNull null
            CsvWorkoutRow(
                dateIso = w.dateIso,
                title = w.title,
                exerciseName = exercises[s.exerciseId]?.nameEs ?: s.exerciseId,
                weightKg = s.weightKg,
                reps = s.reps,
                durationSeconds = s.durationSeconds,
                isWarmup = s.isWarmup,
                setType = s.setType,
                rpe = s.rpe,
                rir = s.rir,
                notes = s.notes
            )
        }
    }

    suspend fun exportWorkoutsCsv(): String = withContext(Dispatchers.IO) {
        CsvExcelExporter.toCsv(buildCsvRows())
    }

    suspend fun exportWorkoutsExcelXml(): String = withContext(Dispatchers.IO) {
        CsvExcelExporter.toExcelXml(buildCsvRows(), sheetName = "GymLog")
    }

    suspend fun exportAllDataJson(): String = withContext(Dispatchers.IO) {
        val workouts = db.workoutDao().observeWorkouts().first()
        val sets = db.workoutDao().observeAllSets().first()
        val cardio = db.cardioDao().observeAll().first()
        val body = db.bodyDao().observeMeasurements().first()
        val routines = db.routineDao().getRoutinesOnce()
        val payload = mapOf<String, Any?>(
            "exportedAt" to SupabaseContractConstants.toIsoUtc(System.currentTimeMillis()),
            "app" to "GymLog",
            "workoutsCount" to workouts.size,
            "setsCount" to sets.size,
            "cardioCount" to cardio.size,
            "bodyMeasurementsCount" to body.size,
            "routinesCount" to routines.size,
            "workouts" to workouts.map {
                mapOf("id" to it.id, "date" to it.dateIso, "title" to it.title, "volumeKg" to it.totalVolumeKg, "rating" to it.rating, "notes" to it.notes)
            },
            "cardio" to cardio.map {
                mapOf("id" to it.id, "date" to it.dateIso, "modality" to it.modality, "durationMin" to it.durationMinutes, "distanceKm" to it.distanceKm)
            },
            "bodyMeasurements" to body.map {
                mapOf("date" to it.dateIso, "weightKg" to it.weightKg, "bodyFatPct" to it.bodyFatPct, "muscleMassKg" to it.muscleMassKg)
            }
        )
        mapAdapter.toJson(payload)
    }

    suspend fun importWorkoutsCsv(rawCsv: String): Int = withContext(Dispatchers.IO) {
        val rows = CsvExcelExporter.parseCsv(rawCsv)
        if (rows.isEmpty()) return@withContext 0
        val exercises = db.exerciseDao().getAllOnce()
        val byNorm = buildMap {
            exercises.forEach {
                put(SupabaseContractConstants.normalizeExerciseKey(it.nameEs), it.id)
                put(SupabaseContractConstants.normalizeExerciseKey(it.nameEn), it.id)
            }
        }
        val grouped = rows.groupBy { it.dateIso to it.title }
        grouped.forEach { (key, gRows) ->
            val (dateIso, title) = key
            val workoutId = UUID.randomUUID().toString()
            val sets = gRows.mapIndexed { idx, r ->
                val norm = SupabaseContractConstants.normalizeExerciseKey(r.exerciseName)
                val exId = byNorm[norm] ?: r.exerciseName
                val est1rm = if (r.reps > 0 && r.weightKg > 0.0) OneRmCalculator.epley(r.weightKg, r.reps) else 0.0
                WorkoutSetEntity(
                    id = UUID.randomUUID().toString(),
                    workoutId = workoutId,
                    exerciseId = exId,
                    setOrder = idx,
                    weightKg = r.weightKg,
                    reps = r.reps,
                    durationSeconds = r.durationSeconds,
                    isWarmup = r.isWarmup,
                    setType = if (r.isWarmup) "normal" else r.setType,
                    rpe = r.rpe,
                    rir = r.rir,
                    notes = r.notes,
                    estimatedOneRmKg = est1rm
                )
            }
            val now = System.currentTimeMillis()
            val vol = sets.filter { !it.isWarmup && it.reps > 0 }.sumOf { it.weightKg * it.reps }
            db.workoutDao().saveWorkoutWithSets(
                WorkoutEntity(
                    id = workoutId,
                    clientId = workoutId,
                    title = title,
                    dateIso = dateIso,
                    startedAtMs = now,
                    finishedAtMs = now,
                    durationMinutes = 45,
                    totalVolumeKg = vol,
                    completedSets = sets.size,
                    syncState = "pending"
                ),
                sets
            )
        }
        rows.size
    }

    // ---- Notification Inbox ----
    val notificationsInbox: Flow<List<InAppNotification>> = prefs.notificationsInboxFlow
    suspend fun addNotification(item: InAppNotification) = prefs.addNotification(item)
    suspend fun markNotificationRead(id: String) = prefs.markNotificationRead(id)
    suspend fun markAllNotificationsRead() = prefs.markAllNotificationsRead()
    suspend fun removeNotification(id: String) = prefs.removeNotification(id)
    suspend fun clearNotifications() = prefs.clearNotifications()

    // ---- GDPR Privacy Center ----
    suspend fun fetchPrivacySummary(): Map<String, Int> = withContext(Dispatchers.IO) {
        mapOf(
            "workouts" to db.workoutDao().observeWorkouts().first().size,
            "routines" to db.routineDao().observeRoutines().first().size,
            "cardio" to db.cardioDao().observeAll().first().size,
            "measurements" to db.bodyDao().observeMeasurements().first().size,
            "photos" to db.progressPhotoDao().observeAll().first().size,
            "wearables" to db.wearableDao().observeDaily().first().size,
            "outbox_pending" to db.outboxDao().observeCount().first()
        )
    }

    suspend fun deleteDataCategory(category: String) = withContext(Dispatchers.IO) {
        when (category) {
            "workouts" -> {
                db.workoutDao().clearAllSets()
                db.workoutDao().clearAllWorkouts()
                db.personalRecordDao().clearAll()
            }
            "routines" -> {
                db.routineDao().clearAllBlocks()
                db.routineDao().clearAllRoutines()
                db.routineDao().clearUserRoutineState()
            }
            "cardio" -> db.cardioDao().clearAll()
            "measurements" -> {
                db.bodyDao().clearMeasurements()
                db.bodyDao().clearProgressLogs()
            }
            "photos" -> db.progressPhotoDao().clearAll()
            "wearables" -> db.wearableDao().clearAll()
            "custom_exercises" -> db.exerciseDao().clearCustomExercises()
            "bilbo" -> db.bilboDao().clearAll()
        }
    }

    suspend fun discardPendingOutbox() = withContext(Dispatchers.IO) {
        db.outboxDao().clearAll()
    }

    suspend fun revokeHealthConsent() = withContext(Dispatchers.IO) {
        prefs.setHealthConsentAccepted(false)
        prefs.setWearablesSyncOnOpen(false)
        db.wearableDao().clearAll()
    }

    suspend fun clearLocalCache() = withContext(Dispatchers.IO) {
        prefs.setActiveWorkoutDraftJson("")
        prefs.clearNotifications()
        db.outboxDao().clearAll()
    }

    // ---- Preferences Pass-through (No biometrics) ----
    suspend fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)
    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    suspend fun setAccentPalette(palette: AccentPalette) = prefs.setAccentPalette(palette)
    suspend fun setSoundChimeEnabled(enabled: Boolean) = prefs.setSoundChimeEnabled(enabled)
    suspend fun setWeightUnit(unit: WeightUnit) = prefs.setWeightUnit(unit)
    suspend fun setShowWarmupSets(show: Boolean) = prefs.setShowWarmupSets(show)
    suspend fun setRestTimerSeconds(sec: Int) = prefs.setRestTimerSeconds(sec)
    suspend fun setRestAutoStart(enabled: Boolean) = prefs.setRestAutoStart(enabled)
    suspend fun setRestByExerciseEnabled(enabled: Boolean) = prefs.setRestByExerciseEnabled(enabled)
    suspend fun setRestBySetEnabled(enabled: Boolean) = prefs.setRestBySetEnabled(enabled)
    suspend fun setAutoFillWeights(enabled: Boolean) = prefs.setAutoFillWeights(enabled)
    suspend fun setAvailablePlatesKg(csv: String) = prefs.setAvailablePlatesKg(csv)
    suspend fun setDumbbellStepKg(step: Double) = prefs.setDumbbellStepKg(step)
    suspend fun setMachineStepKg(step: Double) = prefs.setMachineStepKg(step)
    suspend fun setOneRmFormula(formula: OneRmFormula) = prefs.setOneRmFormula(formula)
    suspend fun setEffortScale(scale: EffortScale) = prefs.setEffortScale(scale)
    suspend fun setTrainingPhase(phase: TrainingPhase) = prefs.setTrainingPhase(phase)
    suspend fun setWeeklyFrequency(days: Int) = prefs.setWeeklyFrequency(days)

    // ---- Rest alarm (AlarmManager) ----
    // Programada aquí porque el repositorio conserva appContext; la UI solo
    // llama a estos puentes y el ViewModel no necesita Context.
    fun scheduleRestAlarm(seconds: Int) {
        val ctx = appContext ?: return
        com.franvi.gymlog.platform.RestAlarmScheduler.schedule(ctx, seconds)
    }

    fun cancelRestAlarm() {
        val ctx = appContext ?: return
        com.franvi.gymlog.platform.RestAlarmScheduler.cancel(ctx)
    }
    suspend fun setWearablesSyncOnOpen(enabled: Boolean) = prefs.setWearablesSyncOnOpen(enabled)
    suspend fun setKeepScreenAwake(enabled: Boolean) = prefs.setKeepScreenAwake(enabled)
    suspend fun setGuideSeen(seen: Boolean) = prefs.setGuideSeen(seen)
    suspend fun setBilboIncrementKg(inc: Double) = prefs.setBilboIncrementKg(inc)
    suspend fun setBilboDeloadEnabled(enabled: Boolean) = prefs.setBilboDeloadEnabled(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) {
        prefs.setNotificationsEnabled(enabled)
        syncReminderSchedule()
    }
    suspend fun setRemindersEnabled(enabled: Boolean) {
        prefs.setRemindersEnabled(enabled)
        syncReminderSchedule()
    }
    suspend fun setReminderTime(hour: Int, minute: Int) {
        prefs.setReminderTime(hour, minute)
        syncReminderSchedule()
    }
    suspend fun setReminderTimes(times: ReminderTimes) {
        prefs.setReminderTimes(times)
        syncReminderSchedule()
    }

    private suspend fun syncReminderSchedule() {
        val ctx = appContext ?: return
        val current = prefs.preferencesFlow.first()
        if (current.remindersEnabled && current.notificationsEnabled) {
            ReminderScheduler.scheduleDaily(ctx, current.reminderTimes.routineHour, current.reminderTimes.routineMinute)
        } else {
            ReminderScheduler.cancel(ctx)
        }
    }
    suspend fun setQuietHours(quietHours: QuietHours) = prefs.setQuietHours(quietHours)
    suspend fun setHealthConsentAccepted(accepted: Boolean) = prefs.setHealthConsentAccepted(accepted)
    suspend fun setOnboardingCompleted(completed: Boolean) = prefs.setOnboardingCompleted(completed)
    suspend fun setPrivacyAnalyticsEnabled(enabled: Boolean) = prefs.setPrivacyAnalyticsEnabled(enabled)
    suspend fun setAvatarUri(uri: String) = prefs.setAvatarUri(uri)
    suspend fun setAppIconStyle(style: String) = prefs.setAppIconStyle(style)
    suspend fun setLastWeightPromptDismissedIso(dateIso: String) = prefs.setLastWeightPromptDismissedIso(dateIso)
    suspend fun setActiveWorkoutDraftJson(json: String) = prefs.setActiveWorkoutDraftJson(json)
    suspend fun continueOffline(name: String, goal: String) = prefs.continueOffline(name, goal)
}

