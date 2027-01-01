package com.franvi.gymlog.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises ORDER BY isFavorite DESC, usageCount DESC, nameEs ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun getAllOnce(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: String): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ExerciseEntity)

    @Query("UPDATE exercises SET isFavorite = :favorite, syncState = 'pending' WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE exercises SET personalNote = :note, syncState = 'pending' WHERE id = :id")
    suspend fun updateNote(id: String, note: String)

    @Query("UPDATE exercises SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: String)

    @Query("DELETE FROM exercises WHERE id = :id AND isPublic = 0")
    suspend fun deleteCustom(id: String)

    @Query("DELETE FROM exercises WHERE isPublic = 0")
    suspend fun clearCustomExercises()

    @Query("UPDATE exercises SET isFavorite = 0, personalNote = '', usageCount = 0 WHERE isPublic = 1")
    suspend fun resetPublicUserState()

    @Query("UPDATE exercises SET syncState = :state WHERE id = :id")
    suspend fun updateSyncState(id: String, state: String)

    @Query("SELECT id FROM exercises WHERE syncState = 'pending'")
    suspend fun getPendingIds(): List<String>
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts ORDER BY finishedAtMs DESC")
    fun observeWorkouts(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workout_sets ORDER BY workoutId, setOrder ASC")
    fun observeAllSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM workout_sets WHERE workoutId = :workoutId ORDER BY setOrder ASC")
    suspend fun getSetsForWorkout(workoutId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId ORDER BY rowid DESC LIMIT 40")
    suspend fun getRecentSetsForExercise(exerciseId: String): List<WorkoutSetEntity>

    /** Same window as [getRecentSetsForExercise] but across every alias id of one exercise. */
    @Query("SELECT * FROM workout_sets WHERE exerciseId IN (:ids) ORDER BY rowid DESC LIMIT 40")
    suspend fun getRecentSetsForExercises(ids: List<String>): List<WorkoutSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(workout: WorkoutEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSets(sets: List<WorkoutSetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSet(set: WorkoutSetEntity)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSet(setId: String)

    @Query("UPDATE workouts SET syncState = :state WHERE id = :id")
    suspend fun updateSyncState(id: String, state: String)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteWorkout(id: String)

    @Query("DELETE FROM workout_sets WHERE workoutId = :id")
    suspend fun deleteSetsForWorkout(id: String)

    @Query("DELETE FROM workout_sets")
    suspend fun clearAllSets()

    @Query("DELETE FROM workouts")
    suspend fun clearAllWorkouts()

    @Transaction
    suspend fun saveWorkoutWithSets(workout: WorkoutEntity, sets: List<WorkoutSetEntity>) {
        upsertWorkout(workout)
        deleteSetsForWorkout(workout.id)
        upsertSets(sets)
    }

    /** Merges paginated workout sets without cutting a workout across two pages. */
    @Transaction
    suspend fun mergeWorkoutPage(workout: WorkoutEntity, incomingSets: List<WorkoutSetEntity>) {
        upsertWorkout(workout)
        upsertSets(incomingSets)
    }
}

@Dao
interface PersonalRecordDao {
    @Query("SELECT * FROM personal_records ORDER BY achievedAtMs DESC")
    fun observeAll(): Flow<List<PersonalRecordEntity>>

    @Query("SELECT * FROM personal_records WHERE exerciseId = :exerciseId")
    suspend fun getForExercise(exerciseId: String): List<PersonalRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<PersonalRecordEntity>)

    @Query("DELETE FROM personal_records")
    suspend fun clearAll()

    @Query("SELECT * FROM exercise_goals")
    fun observeGoals(): Flow<List<ExerciseGoalEntity>>

    @Query("SELECT exerciseId FROM exercise_goals WHERE syncState = 'pending'")
    suspend fun getPendingGoalIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: ExerciseGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<ExerciseGoalEntity>)

    @Query("UPDATE exercise_goals SET syncState = :state WHERE exerciseId = :exerciseId")
    suspend fun updateGoalSyncState(exerciseId: String, state: String)

    @Query("DELETE FROM exercise_goals")
    suspend fun clearGoals()
}

@Dao
interface BilboDao {
    @Query("SELECT * FROM bilbo_cycles")
    fun observeAll(): Flow<List<BilboCycleEntity>>

    @Query("SELECT * FROM bilbo_cycles WHERE exerciseId = :exerciseId")
    suspend fun getByExercise(exerciseId: String): BilboCycleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(cycle: BilboCycleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(cycles: List<BilboCycleEntity>)

    @Query("DELETE FROM bilbo_cycles WHERE exerciseId = :exerciseId")
    suspend fun delete(exerciseId: String)

    @Query("DELETE FROM bilbo_cycles")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAtMs DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines ORDER BY createdAtMs DESC")
    suspend fun getRoutinesOnce(): List<RoutineEntity>

    @Query("SELECT * FROM routine_blocks ORDER BY routineId, blockOrder ASC")
    fun observeBlocks(): Flow<List<RoutineBlockEntity>>

    @Query("SELECT * FROM routine_blocks WHERE routineId = :routineId ORDER BY blockOrder ASC")
    suspend fun getBlocksForRoutine(routineId: String): List<RoutineBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlocks(blocks: List<RoutineBlockEntity>)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    @Query("DELETE FROM routine_blocks WHERE routineId = :routineId")
    suspend fun deleteBlocksForRoutine(routineId: String)

    @Query("DELETE FROM routine_blocks")
    suspend fun clearAllBlocks()

    @Query("DELETE FROM routines")
    suspend fun clearAllRoutines()

    @Query("UPDATE routines SET syncState = :state WHERE id = :id")
    suspend fun updateSyncState(id: String, state: String)

    @Query("SELECT * FROM user_routines_state WHERE userId = :userId")
    suspend fun getUserRoutineState(userId: String): UserRoutineStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserRoutineState(state: UserRoutineStateEntity)

    @Query("DELETE FROM user_routines_state")
    suspend fun clearUserRoutineState()

    @Transaction
    suspend fun saveRoutineWithBlocks(routine: RoutineEntity, blocks: List<RoutineBlockEntity>) {
        upsertRoutine(routine)
        deleteBlocksForRoutine(routine.id)
        upsertBlocks(blocks)
    }
}

@Dao
interface CardioDao {
    @Query("SELECT * FROM cardio_sessions ORDER BY dateIso DESC, createdAtMs DESC")
    fun observeAll(): Flow<List<CardioSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(session: CardioSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sessions: List<CardioSessionEntity>)

    @Query("DELETE FROM cardio_sessions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM cardio_sessions")
    suspend fun clearAll()

    @Query("UPDATE cardio_sessions SET syncState = :state WHERE id = :id")
    suspend fun updateSyncState(id: String, state: String)
}

@Dao
interface BodyDao {
    @Query("SELECT * FROM body_measurements ORDER BY dateIso DESC")
    fun observeMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT dateIso FROM body_measurements")
    suspend fun getAllDates(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeasurement(item: BodyMeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingMeasurements(items: List<BodyMeasurementEntity>)

    @Query("DELETE FROM body_measurements WHERE dateIso = :dateIso")
    suspend fun deleteMeasurement(dateIso: String)

    @Query("DELETE FROM body_measurements")
    suspend fun clearMeasurements()

    @Query("SELECT * FROM progression_log ORDER BY dateIso DESC, createdAtMs DESC LIMIT 50")
    fun observeProgressLog(): Flow<List<ProgressLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressLog(entry: ProgressLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressLogs(entries: List<ProgressLogEntity>)

    @Query("DELETE FROM progression_log")
    suspend fun clearProgressLogs()
}

@Dao
interface WearableDao {
    @Query("SELECT * FROM wearable_daily ORDER BY dateIso DESC LIMIT 14")
    fun observeDaily(): Flow<List<WearableDailyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDaily(item: WearableDailyEntity)

    @Query("DELETE FROM wearable_daily")
    suspend fun clearAll()
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM sync_outbox ORDER BY createdAtMs ASC")
    fun observeAll(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE status = 'pending'")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox WHERE status = 'pending' AND (ownerUserId = :userId OR ownerUserId = '') ORDER BY createdAtMs ASC")
    suspend fun getPendingForUser(userId: String): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncOutboxEntity)

    @Query("DELETE FROM sync_outbox WHERE id = :id")
    suspend fun remove(id: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearAll()

    @Query("UPDATE sync_outbox SET retryCount = retryCount + 1, lastError = :error WHERE id = :id")
    suspend fun markRetry(id: String, error: String)

    @Query("UPDATE sync_outbox SET status = 'permanent_error', retryCount = retryCount + 1, lastError = :error WHERE id = :id")
    suspend fun markPermanentError(id: String, error: String)

    @Query("UPDATE sync_outbox SET ownerUserId = :userId WHERE ownerUserId = ''")
    suspend fun claimOrphanRows(userId: String)
}

@Dao
interface ProgressPhotoDao {
    @Query("SELECT * FROM progress_photos ORDER BY dateIso DESC, createdAtMs DESC")
    fun observeAll(): Flow<List<ProgressPhotoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(photo: ProgressPhotoEntity)

    @Query("DELETE FROM progress_photos WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM progress_photos")
    suspend fun clearAll()
}

