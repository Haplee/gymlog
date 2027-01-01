package com.franvi.gymlog.data.remote

import com.franvi.gymlog.domain.BlockType
import com.franvi.gymlog.domain.SetType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Contract feature gate: workout uploads via save_workout_with_sets are now enabled.
 */
const val WORKOUT_UPLOAD_ENABLED = true

object SupabaseContractConstants {
    val VALID_SET_TYPES = SetType.entries.map { it.key }.toSet()
    val VALID_BLOCK_TYPES = BlockType.entries.map { it.key }.toSet()
    val WEEKDAY_KEYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    const val DEFAULT_WORKOUT_PAGE_LIMIT = 200
    const val MAX_AUTO_RETRIES = 5

    private val uuidRegex = Regex(
        "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    )

    fun isServerUuid(id: String?): Boolean = !id.isNullOrBlank() && uuidRegex.matches(id.trim())

    fun toIsoUtc(epochMs: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(epochMs))
    }

    fun normalizeExerciseKey(name: String): String =
        name.trim().lowercase(Locale.ROOT)
            .replace(Regex("[áàäâ]"), "a")
            .replace(Regex("[éèëê]"), "e")
            .replace(Regex("[íìïî]"), "i")
            .replace(Regex("[óòöô]"), "o")
            .replace(Regex("[úùüû]"), "u")
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
}

data class WorkoutSetRpcInput(
    val exerciseId: String,
    val setNum: Int,
    val reps: Int? = null,
    val weight: Double? = null,
    val isWarmup: Boolean = false,
    val notes: String? = null,
    val rpe: Double? = null,
    val rir: Double? = null,
    val setType: String = "normal",
    val blockType: String = "strength",
    val blockIndex: Int? = null,
    val roundIndex: Int? = null,
    val durationSeconds: Int? = null,
    val targetDurationSeconds: Int? = null,
    val targetDistanceMeters: Double? = null,
    val restAfterSeconds: Int? = null,
    val stationOrder: Int? = null
)

object WorkoutPayloadBuilder {
    /**
     * Builds the exact save_workout_with_sets RPC payload:
     * (p_user_id, p_exercise_id, p_started_at, p_finished_at, p_sets, p_notes,
     *  p_rating, p_client_id, p_name).
     * Omits keys with null or blank "" values and enforces is_warmup=true -> set_type="normal".
     * p_name requiere la migración 20261231120000 (función con parámetro p_name).
     */
    fun buildSaveWorkoutPayload(
        userId: String,
        primaryExerciseId: String,
        startedAtIso: String,
        finishedAtIso: String,
        clientId: String,
        sets: List<WorkoutSetRpcInput>,
        notes: String? = null,
        rating: Int? = null,
        name: String? = null
    ): Map<String, Any> {
        val result = linkedMapOf<String, Any>()
        if (userId.isNotBlank()) result["p_user_id"] = userId
        if (primaryExerciseId.isNotBlank()) result["p_exercise_id"] = primaryExerciseId
        if (startedAtIso.isNotBlank()) result["p_started_at"] = startedAtIso
        if (finishedAtIso.isNotBlank()) result["p_finished_at"] = finishedAtIso
        if (clientId.isNotBlank()) result["p_client_id"] = clientId
        if (!notes.isNullOrBlank()) result["p_notes"] = notes.trim()
        if (rating != null) result["p_rating"] = rating
        if (!name.isNullOrBlank()) result["p_name"] = name.trim()

        result["p_sets"] = sets.map { s ->
            val setMap = linkedMapOf<String, Any>()
            if (s.exerciseId.isNotBlank()) setMap["exercise_id"] = s.exerciseId
            setMap["set_num"] = s.setNum
            s.reps?.let { setMap["reps"] = it }
            s.weight?.let { setMap["weight"] = it }
            setMap["is_warmup"] = s.isWarmup
            if (!s.notes.isNullOrBlank()) setMap["notes"] = s.notes.trim()
            s.rpe?.let { setMap["rpe"] = it }
            s.rir?.let { setMap["rir"] = it }

            val normalizedSetType = if (s.isWarmup) {
                "normal"
            } else {
                s.setType.lowercase(Locale.ROOT).takeIf { it in SupabaseContractConstants.VALID_SET_TYPES } ?: "normal"
            }
            setMap["set_type"] = normalizedSetType

            val normalizedBlockType = BlockType.fromKey(s.blockType).key
            setMap["block_type"] = normalizedBlockType

            s.blockIndex?.let { setMap["block_index"] = it }
            s.roundIndex?.let { setMap["round_index"] = it }
            s.durationSeconds?.let { setMap["duration_seconds"] = it }
            s.targetDurationSeconds?.let { setMap["target_duration_seconds"] = it }
            s.targetDistanceMeters?.let { setMap["target_distance_meters"] = it }
            s.restAfterSeconds?.let { setMap["rest_after_seconds"] = it }
            s.stationOrder?.let { setMap["station_order"] = it }
            setMap
        }
        return result
    }

    /** Strips any null or empty-string entries recursively from a saved payload map. */
    fun sanitizeOmitBlanks(raw: Map<String, Any?>): Map<String, Any> {
        val out = linkedMapOf<String, Any>()
        raw.forEach { (k, v) ->
            when (v) {
                null -> Unit
                is String -> if (v.isNotBlank()) out[k] = v
                is Map<*, *> -> {
                    @Suppress("UNCHECKED_CAST")
                    val nested = sanitizeOmitBlanks(v as Map<String, Any?>)
                    if (nested.isNotEmpty()) out[k] = nested
                }
                is List<*> -> {
                    val cleanedList = v.mapNotNull { elem ->
                        when (elem) {
                            null -> null
                            is String -> elem.takeIf { it.isNotBlank() }
                            is Map<*, *> -> {
                                @Suppress("UNCHECKED_CAST")
                                sanitizeOmitBlanks(elem as Map<String, Any?>)
                            }
                            else -> elem
                        }
                    }
                    out[k] = cleanedList
                }
                else -> out[k] = v
            }
        }
        return out
    }
}

object CardioPayloadBuilder {
    /**
     * Builds the exact save_cardio_session RPC payload:
     * (p_user_id, p_client_id, p_type, p_started_at, p_duration, p_distance, p_calories, p_notes).
     * Omits null/blank fields so "" is never transmitted.
     * Note: confirm server units for p_duration and p_distance against Supabase function SQL.
     */
    fun buildSaveCardioPayload(
        userId: String,
        clientId: String? = null,
        type: String,
        startedAtIso: String,
        duration: Int,
        distance: Double? = null,
        calories: Int? = null,
        notes: String? = null
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>()
        if (userId.isNotBlank()) map["p_user_id"] = userId
        if (!clientId.isNullOrBlank()) map["p_client_id"] = clientId
        if (type.isNotBlank()) map["p_type"] = type
        if (startedAtIso.isNotBlank()) map["p_started_at"] = startedAtIso
        map["p_duration"] = duration
        if (distance != null && distance > 0.0) map["p_distance"] = distance
        if (calories != null && calories > 0) map["p_calories"] = calories
        if (!notes.isNullOrBlank()) map["p_notes"] = notes.trim()
        return map
    }
}

sealed interface OutboxAction {
    data object MarkSynced : OutboxAction
    data object HoldWorkoutUpload : OutboxAction
    data object RefreshAndRetryOnce : OutboxAction
    data class PermanentFailure(val code: Int) : OutboxAction
    data class TransientFailure(val code: Int, val autoRetryExhausted: Boolean) : OutboxAction
}

object OutboxErrorClassifier {
    fun classify(
        httpCode: Int,
        entityType: String,
        operation: String,
        currentRetryCount: Int,
        workoutUploadEnabled: Boolean = WORKOUT_UPLOAD_ENABLED
    ): OutboxAction {
        if (entityType == "workout" && operation == "upsert" && !workoutUploadEnabled) {
            return OutboxAction.HoldWorkoutUpload
        }
        return when (httpCode) {
            in 200..299 -> OutboxAction.MarkSynced
            401 -> OutboxAction.RefreshAndRetryOnce
            400, 403, 404, 405, 409, 422 -> OutboxAction.PermanentFailure(httpCode)
            else -> {
                val exhausted = (currentRetryCount + 1) >= SupabaseContractConstants.MAX_AUTO_RETRIES
                OutboxAction.TransientFailure(httpCode, exhausted)
            }
        }
    }
}

/**
 * Merges local and remote user_routines JSONB payloads by timestamp without dropping
 * unknown top-level or nested keys. Never blindly overwrites remote state.
 */
object UserRoutinesMerger {
    fun mergeEnvelopes(
        remote: Map<String, Any?>,
        local: Map<String, Any?>
    ): Map<String, Any?> {
        val merged = linkedMapOf<String, Any?>()
        // Start with remote so every unknown server key is preserved verbatim.
        merged.putAll(remote)
        // Carry over any unknown local keys that aren't in remote.
        for ((k, v) in local) {
            if (k !in merged) merged[k] = v
        }

        // Merge deletedRoutineIds tombstones (union + newer timestamp wins for deletions)
        val remoteDeleted = extractStringList(remote["deletedRoutineIds"])
        val localDeleted = extractStringList(local["deletedRoutineIds"])
        val remoteDelTs = parseTimestamp(remote["deletedRoutinesUpdatedAt"])
        val localDelTs = parseTimestamp(local["deletedRoutinesUpdatedAt"])
        val mergedDeleted = (remoteDeleted + localDeleted).distinct()
        val effectiveDelTs = maxOf(remoteDelTs, localDelTs)
        if (mergedDeleted.isNotEmpty()) {
            merged["deletedRoutineIds"] = mergedDeleted
            merged["deletedRoutinesUpdatedAt"] = when {
                localDelTs >= remoteDelTs && local["deletedRoutinesUpdatedAt"] != null -> local["deletedRoutinesUpdatedAt"]
                remote["deletedRoutinesUpdatedAt"] != null -> remote["deletedRoutinesUpdatedAt"]
                else -> effectiveDelTs
            }
        }
        val deletedSet = mergedDeleted.toSet()

        // Merge routines[] by id (keeping the version with newer updatedAt/createdAt, excluding active tombstones)
        val remoteRoutines = extractMapList(remote["routines"])
        val localRoutines = extractMapList(local["routines"])
        val routinesById = linkedMapOf<String, Map<String, Any?>>()
        remoteRoutines.forEach { r ->
            val id = r["id"]?.toString() ?: return@forEach
            val rTs = maxTimestamp(r["updatedAt"], r["createdAt"])
            if (id in deletedSet && (effectiveDelTs == 0L || effectiveDelTs >= rTs)) return@forEach
            routinesById[id] = r
        }
        localRoutines.forEach { localR ->
            val id = localR["id"]?.toString() ?: return@forEach
            val localTs = maxTimestamp(localR["updatedAt"], localR["createdAt"])
            if (id in deletedSet && (effectiveDelTs == 0L || effectiveDelTs >= localTs)) return@forEach
            val remoteR = routinesById[id]
            if (remoteR == null) {
                routinesById[id] = localR
            } else {
                val remoteTs = maxTimestamp(remoteR["updatedAt"], remoteR["createdAt"])
                if (localTs > remoteTs) {
                    val combined = linkedMapOf<String, Any?>()
                    combined.putAll(remoteR)
                    combined.putAll(localR)
                    routinesById[id] = combined
                }
            }
        }
        merged["routines"] = routinesById.values.toList()

        // Merge timestamp-versioned scalar/object pairs
        mergeTimestampedPair(merged, remote, local, "activeRoutineId", "activeRoutineUpdatedAt")
        mergeTimestampedPair(merged, remote, local, "weekPlan", "weekPlanUpdatedAt")
        mergeTimestampedPair(merged, remote, local, "schedule", "scheduleUpdatedAt")
        mergeTimestampedPair(merged, remote, local, "hiddenRoutineIds", "hiddenRoutinesUpdatedAt")

        val activeId = merged["activeRoutineId"]?.toString()
        if (activeId != null && activeId in deletedSet && activeId !in routinesById) {
            merged["activeRoutineId"] = routinesById.keys.firstOrNull()
        }

        // Preserve newer lastScheduledApply / lastBackup if present
        if (remote["lastScheduledApply"] == null && local["lastScheduledApply"] != null) {
            merged["lastScheduledApply"] = local["lastScheduledApply"]
        }
        if (remote["lastBackup"] == null && local["lastBackup"] != null) {
            merged["lastBackup"] = local["lastBackup"]
        }
        return merged
    }

    private fun extractStringList(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }.orEmpty()

    private fun mergeTimestampedPair(
        target: MutableMap<String, Any?>,
        remote: Map<String, Any?>,
        local: Map<String, Any?>,
        valueKey: String,
        tsKey: String
    ) {
        val remoteTs = parseTimestamp(remote[tsKey])
        val localTs = parseTimestamp(local[tsKey])
        when {
            localTs > remoteTs -> {
                if (local.containsKey(valueKey)) target[valueKey] = local[valueKey]
                if (local.containsKey(tsKey)) target[tsKey] = local[tsKey]
            }
            remoteTs > localTs -> {
                if (remote.containsKey(valueKey)) target[valueKey] = remote[valueKey]
                if (remote.containsKey(tsKey)) target[tsKey] = remote[tsKey]
            }
            !remote.containsKey(valueKey) && local.containsKey(valueKey) -> {
                target[valueKey] = local[valueKey]
                if (local.containsKey(tsKey)) target[tsKey] = local[tsKey]
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractMapList(value: Any?): List<Map<String, Any?>> =
        (value as? List<*>)?.mapNotNull { it as? Map<String, Any?> }.orEmpty()

    private fun maxTimestamp(a: Any?, b: Any?): Long = maxOf(parseTimestamp(a), parseTimestamp(b))

    fun parseTimestamp(value: Any?): Long = when (value) {
        null -> 0L
        is Number -> value.toLong()
        is String -> {
            val trimmed = value.trim()
            trimmed.toLongOrNull()
                ?: runCatching {
                    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                    fmt.timeZone = TimeZone.getTimeZone("UTC")
                    fmt.parse(trimmed.take(19))?.time ?: 0L
                }.getOrDefault(0L)
        }
        else -> 0L
    }

    fun weekdayKeyForIndex(index: Int?): String? =
        if (index != null && index in SupabaseContractConstants.WEEKDAY_KEYS.indices) {
            SupabaseContractConstants.WEEKDAY_KEYS[index]
        } else null

    fun indexForWeekdayKey(key: String): Int? =
        SupabaseContractConstants.WEEKDAY_KEYS.indexOf(key.lowercase(Locale.ROOT)).takeIf { it >= 0 }
}

