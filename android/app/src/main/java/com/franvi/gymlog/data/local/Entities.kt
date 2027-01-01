package com.franvi.gymlog.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.franvi.gymlog.domain.AppLanguage
import java.util.UUID

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val nameEs: String,
    val nameEn: String,
    val muscleGroup: String,
    val muscleDetail: String = "",
    val equipment: String,
    val movement: String = "compound",
    val loadType: String = "external",
    val bilateral: Boolean = true,
    val descriptionEs: String = "",
    val descriptionEn: String = "",
    val isPublic: Boolean = true,
    val isFavorite: Boolean = false,
    val personalNote: String = "",
    val usageCount: Int = 0,
    val userId: String? = null,
    val syncState: String = "synced"
) {
    fun displayName(language: AppLanguage): String =
        if (language == AppLanguage.ES) nameEs.ifBlank { nameEn } else nameEn.ifBlank { nameEs }

    fun displayDescription(language: AppLanguage): String =
        if (language == AppLanguage.ES) descriptionEs.ifBlank { descriptionEn } else descriptionEn.ifBlank { descriptionEs }
}

@Entity(tableName = "workouts")
data class WorkoutEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val clientId: String = id, // Stable UUID created once per workout & reused on retries
    val title: String,
    val dateIso: String,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val durationMinutes: Int,
    val totalVolumeKg: Double,
    val completedSets: Int,
    val status: String = "completed",
    val workoutType: String = "strength",
    val routineId: String? = null,
    val notes: String = "",
    val rating: Int? = null,
    val syncState: String = "pending"
)

@Entity(
    tableName = "workout_sets",
    indices = [Index("workoutId"), Index("exerciseId")]
)
data class WorkoutSetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val workoutId: String,
    val exerciseId: String,
    val setOrder: Int,
    val weightKg: Double,
    val reps: Int,
    val rir: Double? = null,
    val rpe: Double? = null,
    val isWarmup: Boolean = false,
    val setType: String = "normal",
    val blockType: String = "strength",
    val perSide: Boolean = false,
    val supersetId: String? = null,
    val durationSeconds: Int? = null,
    val estimatedOneRmKg: Double = 0.0,
    val completed: Boolean = true,
    val notes: String = ""
)

@Entity(
    tableName = "personal_records",
    indices = [Index("exerciseId")]
)
data class PersonalRecordEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val exerciseId: String,
    val recordType: String = "one_rm", // one_rm | legacy_epley | max_weight
    val weightKg: Double,
    val reps: Int,
    val oneRmKg: Double,
    val valueNum: Double = weightKg,
    val repBand: String,
    val achievedAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "exercise_goals")
data class ExerciseGoalEntity(
    @PrimaryKey val exerciseId: String,
    val targetOneRmKg: Double,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "bilbo_cycles")
data class BilboCycleEntity(
    @PrimaryKey val exerciseId: String,
    val cycleNumber: Int = 1,
    val currentWeightKg: Double = 40.0,
    val incrementKg: Double = 2.5,
    val bestRepsInCycle: Int = 0,
    val lastDecision: String = "hold",
    val lastNoteEs: String = "",
    val lastNoteEn: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val scheduledDay: Int? = null, // 0=Mon..6=Sun
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending",
    val templateId: String? = null
)

@Entity(
    tableName = "routine_blocks",
    indices = [Index("routineId"), Index("exerciseId")]
)
data class RoutineBlockEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val routineId: String,
    val exerciseId: String,
    val blockOrder: Int,
    val blockType: String = "strength", // strength | amrap | circuit | interval | timed_test | bilbo
    val targetSets: Int = 3,
    val targetReps: String = "8-12",
    val targetDurationSec: Int? = null,
    val restSeconds: Int = 90,
    val perSide: Boolean = false,
    val supersetId: String? = null,
    val notes: String = "",
    val dayOfWeek: Int? = null // 0=Mon..6=Sun (null inherits RoutineEntity.scheduledDay)
)

@Entity(tableName = "user_routines_state")
data class UserRoutineStateEntity(
    @PrimaryKey val userId: String,
    val routineJson: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "cardio_sessions")
data class CardioSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val clientId: String = id, // Stable UUID created once per session & reused on retries
    val modality: String,
    val dateIso: String,
    val durationMinutes: Int,
    val distanceKm: Double = 0.0,
    val caloriesKcal: Int = 0,
    val avgHr: Int? = null,
    val maxHr: Int? = null,
    val source: String = "manual",
    val notes: String = "",
    val gpsPointsJson: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "body_measurements")
data class BodyMeasurementEntity(
    @PrimaryKey val dateIso: String, // UNIQUE per date matching GymLog spec
    val weightKg: Double,
    val bodyFatPct: Double? = null,
    val muscleMassKg: Double? = null,
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val syncState: String = "pending"
)

@Entity(tableName = "progression_log")
data class ProgressLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val eventType: String,
    val valueKg: Double,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "wearable_daily")
data class WearableDailyEntity(
    @PrimaryKey val dateIso: String,
    val provider: String = "health_connect",
    val steps: Long = 0L,
    val distanceMeters: Double = 0.0,
    val caloriesKcal: Double = 0.0,
    val avgHr: Int? = null,
    val restingHr: Int? = null,
    val sleepMinutes: Int? = null,
    val syncedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entityType: String, // workout | cardio | body_measurement | exercise | exercise_favorite | exercise_goal | bilbo_rpc | user_routines
    val entityId: String,
    val operation: String, // upsert | delete
    val payloadJson: String,
    val ownerUserId: String = "",
    val status: String = "pending", // pending | permanent_error
    val createdAtMs: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Entity(tableName = "progress_photos")
data class ProgressPhotoEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val dateIso: String,
    val uriString: String,
    val weightKg: Double? = null,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

