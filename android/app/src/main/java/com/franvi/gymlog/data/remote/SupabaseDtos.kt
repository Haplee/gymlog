package com.franvi.gymlog.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AuthCredentialsRequest(
    val email: String,
    val password: String,
    val data: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class RefreshTokenRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class RecoverPasswordRequest(
    val email: String
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    val id: String = "",
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any>? = null
)

@JsonClass(generateAdapter = true)
data class AuthSessionResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_at") val expiresAt: Long? = null,
    val user: AuthUserDto? = null
)

@JsonClass(generateAdapter = true)
data class WorkoutRemoteDto(
    val id: String,
    @Json(name = "user_id") val userId: String? = null,
    @Json(name = "client_id") val clientId: String? = null,
    val title: String? = null,
    @Json(name = "workout_date") val workoutDate: String? = null,
    val date: String? = null,
    @Json(name = "started_at") val startedAt: String? = null,
    @Json(name = "finished_at") val finishedAt: String? = null,
    @Json(name = "duration_minutes") val durationMinutes: Int? = null,
    @Json(name = "total_volume") val totalVolume: Double? = null,
    val status: String? = "completed",
    @Json(name = "workout_type") val workoutType: String? = "strength",
    val notes: String? = null,
    val rating: Int? = null,
    val sets: List<WorkoutSetRemoteDto>? = null,
    @Json(name = "workout_sets") val workoutSets: List<WorkoutSetRemoteDto>? = null,
    @Json(name = "next_cursor") val nextCursor: String? = null
)

@JsonClass(generateAdapter = true)
data class WorkoutSetRemoteDto(
    val id: String = "",
    @Json(name = "workout_id") val workoutId: String? = null,
    @Json(name = "exercise_id") val exerciseId: String,
    @Json(name = "set_num") val setNum: Int? = null,
    @Json(name = "set_order") val setOrder: Int? = null,
    val weight: Double = 0.0,
    val reps: Int = 0,
    val rir: Double? = null,
    val rpe: Double? = null,
    @Json(name = "is_warmup") val isWarmup: Boolean = false,
    @Json(name = "set_type") val setType: String = "normal",
    @Json(name = "block_type") val blockType: String? = "strength",
    @Json(name = "block_index") val blockIndex: Int? = null,
    @Json(name = "round_index") val roundIndex: Int? = null,
    @Json(name = "duration_seconds") val durationSeconds: Int? = null,
    @Json(name = "target_duration_seconds") val targetDurationSeconds: Int? = null,
    @Json(name = "target_distance_meters") val targetDistanceMeters: Double? = null,
    @Json(name = "rest_after_seconds") val restAfterSeconds: Int? = null,
    @Json(name = "station_order") val stationOrder: Int? = null,
    val notes: String? = null,
    @Json(name = "estimated_one_rm") val estimatedOneRm: Double? = null
)

@JsonClass(generateAdapter = true)
data class BilboRpcPayload(
    @Json(name = "p_exercise_id") val exerciseId: String,
    @Json(name = "p_reps") val reps: Int? = null,
    @Json(name = "p_increment_kg") val incrementKg: Double? = null
)

@JsonClass(generateAdapter = true)
data class BilboRemoteDto(
    @Json(name = "exercise_id") val exerciseId: String? = null,
    @Json(name = "current_weight") val currentWeight: Double? = null,
    @Json(name = "increment_kg") val incrementKg: Double? = null,
    @Json(name = "proposed_weight") val proposedWeight: Double? = null,
    @Json(name = "cycle_number") val cycleNumber: Int? = null,
    @Json(name = "max_reps") val maxReps: Int? = null,
    val decision: String? = null
)

@JsonClass(generateAdapter = true)
data class UpdatePasswordRequest(
    val password: String
)

@JsonClass(generateAdapter = true)
data class BodyMeasurementRemoteDto(
    @Json(name = "user_id") val userId: String? = null,
    val date: String,
    @Json(name = "weight_kg") val weightKg: Double,
    @Json(name = "body_fat_pct") val bodyFatPct: Double? = null,
    val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class CardioRemoteDto(
    val id: String,
    @Json(name = "user_id") val userId: String? = null,
    val modality: String? = null,
    val type: String? = null,
    val date: String? = null,
    @Json(name = "started_at") val startedAt: String? = null,
    @Json(name = "duration_minutes") val durationMinutes: Int? = null,
    val duration: Int? = null,
    @Json(name = "distance_km") val distanceKm: Double? = null,
    val distance: Double? = null,
    val calories: Int? = null,
    @Json(name = "avg_hr") val avgHr: Int? = null,
    @Json(name = "max_hr") val maxHr: Int? = null,
    val source: String = "manual",
    val notes: String? = null
)

@JsonClass(generateAdapter = true)
data class ExerciseRemoteDto(
    val id: String,
    @Json(name = "user_id") val userId: String? = null,
    val name: String,
    @Json(name = "name_en") val nameEn: String? = null,
    @Json(name = "muscle_group") val muscleGroup: String,
    @Json(name = "muscle_detail") val muscleDetail: String? = null,
    val equipment: String,
    val movement: String? = "compound",
    @Json(name = "load_type") val loadType: String? = "external",
    val bilateral: Boolean? = true,
    val description: String? = null,
    @Json(name = "is_public") val isPublic: Boolean = false,
    @Json(name = "usage_count") val usageCount: Int? = 0
)

@JsonClass(generateAdapter = true)
data class ExerciseFavoriteRemoteDto(
    @Json(name = "user_id") val userId: String,
    @Json(name = "exercise_id") val exerciseId: String
)

/**
 * Contract #1: user_routines(user_id, routine jsonb, updated_at), one row per user.
 * No routines or routine_blocks tables exist on the backend.
 */
@JsonClass(generateAdapter = true)
data class UserRoutineRowDto(
    @Json(name = "user_id") val userId: String,
    val routine: Map<String, Any?> = emptyMap(),
    @Json(name = "updated_at") val updatedAt: String? = null
)

/**
 * personal_records is read-only (server-generated).
 * Primary columns: record_type, value_num (optional weight/reps/one_rm/rep_band read defensively).
 */
@JsonClass(generateAdapter = true)
data class PersonalRecordRemoteDto(
    val id: String = "",
    @Json(name = "exercise_id") val exerciseId: String,
    @Json(name = "record_type") val recordType: String = "one_rm",
    @Json(name = "value_num") val valueNum: Double? = null,
    val weight: Double? = null,
    val reps: Int? = 1,
    @Json(name = "one_rm") val oneRm: Double? = null,
    @Json(name = "rep_band") val repBand: String? = null
)

/**
 * Local-only goal model (exercise_goals does NOT exist on Supabase backend).
 */
@JsonClass(generateAdapter = true)
data class ExerciseGoalRemoteDto(
    @Json(name = "user_id") val userId: String? = null,
    @Json(name = "exercise_id") val exerciseId: String,
    @Json(name = "target_one_rm") val targetOneRm: Double
)

