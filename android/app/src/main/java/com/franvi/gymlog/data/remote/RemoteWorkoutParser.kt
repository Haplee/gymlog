package com.franvi.gymlog.data.remote

/**
 * Parses the raw JSON response of the `get_workouts_with_sets` RPC into
 * [WorkoutRemoteDto]s.
 *
 * The RPC changed shape over time and the client must tolerate both:
 *
 * - **Flat** (current, since migration `20261210120000_bilbo_method`): one row
 *   per set with the workout data repeated on every row (`workout_id`,
 *   `set_id`, `exercise_name`, `set_notes`, …). Rows arrive ordered by
 *   `started_at DESC, set_num`.
 * - **Nested** (legacy deployments): one object per workout with its `sets[]`
 *   already nested (the old `RETURNS jsonb` shape).
 *
 * Flat rows are grouped by `workout_id` preserving first-seen order so the
 * repository keeps consuming workouts exactly as before. Every optional column
 * is parsed leniently — `reps` is NULL on timed sets and `rpe`, `rir`,
 * `duration_seconds`, notes and `exercise_name` (LEFT JOIN) can be NULL on old
 * sessions — a null never discards the row.
 */
object RemoteWorkoutParser {

    data class ParsedPage(
        val workouts: List<WorkoutRemoteDto>,
        /**
         * `started_at` of the last raw row seen. Rows arrive DESC, so this is
         * the oldest timestamp on the page: the keyset cursor for the next
         * page when the response carries no explicit one.
         */
        val lastRowStartedAt: String?
    )

    fun parse(rows: List<Map<String, Any?>>): ParsedPage {
        val grouped = LinkedHashMap<String, GroupedWorkout>()
        var lastStartedAt: String? = null

        for (row in rows) {
            row.str("started_at")?.let { lastStartedAt = it }
            val nestedSets = row["sets"]
            when {
                // Flat row (current RPC): workout_id present, no nested sets.
                row.str("workout_id") != null && nestedSets == null -> {
                    val workoutId = row.str("workout_id")!!
                    val group = grouped.getOrPut(workoutId) { GroupedWorkout(row) }
                    group.sets.add(row.toFlatSet())
                }
                // Nested row (legacy): workout object carrying its sets inside.
                nestedSets != null || row.str("id") != null -> {
                    val workoutId = row.str("id") ?: continue
                    val group = grouped.getOrPut(workoutId) { GroupedWorkout(row) }
                    @Suppress("UNCHECKED_CAST")
                    (nestedSets as? List<Map<String, Any?>>).orEmpty().forEach { setRow ->
                        group.sets.add(setRow.toNestedSet(workoutId))
                    }
                }
                // Unrecognised row: skip it without losing the rest of the page.
                else -> continue
            }
        }

        val workouts = grouped.map { (workoutId, group) ->
            WorkoutRemoteDto(
                id = workoutId,
                // Metadatos del entreno: la RPC plana los expone desde la migración
                // 20261231120000 (workout_name, client_id, duration_minutes,
                // total_volume, status, workout_type, workout_date). Antes del pull
                // no había título ni client_id y el historial se quedaba en «Entreno»
                // sin poder deduplicar. Las claves ausentes dan null y el repositorio
                // conserva el valor local (retrocompatible).
                clientId = group.meta.str("client_id"),
                title = group.meta.str("workout_name"),
                workoutDate = group.meta.str("workout_date"),
                startedAt = group.meta.str("started_at"),
                finishedAt = group.meta.str("finished_at"),
                durationMinutes = group.meta.int("duration_minutes"),
                totalVolume = group.meta.dbl("total_volume"),
                status = group.meta.str("status"),
                workoutType = group.meta.str("workout_type"),
                notes = group.meta.str("notes"),
                rating = group.meta.int("rating"),
                sets = group.sets
            )
        }
        return ParsedPage(workouts, lastStartedAt)
    }

    /**
     * Keyset cursor for the next page. The flat RPC exposes no `next_cursor`,
     * so the oldest timestamp on the page doubles as the cursor. Adding one
     * second absorbs the sub-second truncation of [UserRoutinesMerger.
     * parseTimestamp]: a workout split across the page boundary is then
     * refetched (upserts are idempotent by set id) instead of being skipped
     * by the RPC's strict `started_at < p_cursor` filter.
     */
    fun nextCursorFor(lastRowStartedAt: String?): String? {
        val startedMs = UserRoutinesMerger.parseTimestamp(lastRowStartedAt)
        return if (startedMs > 0L) SupabaseContractConstants.toIsoUtc(startedMs + 1000L) else null
    }

    private class GroupedWorkout(val meta: Map<String, Any?>) {
        val sets = mutableListOf<WorkoutSetRemoteDto>()
    }

    private fun Map<String, Any?>.toFlatSet(): WorkoutSetRemoteDto = WorkoutSetRemoteDto(
        id = str("set_id").orEmpty(),
        workoutId = str("workout_id"),
        exerciseId = str("exercise_id").orEmpty(),
        setNum = int("set_num"),
        setOrder = int("set_order"),
        weight = dbl("weight") ?: 0.0,
        reps = int("reps") ?: 0,
        rir = dbl("rir"),
        rpe = dbl("rpe"),
        isWarmup = bool("is_warmup") ?: false,
        setType = str("set_type") ?: "normal",
        blockType = str("block_type") ?: "strength",
        blockIndex = int("block_index"),
        roundIndex = int("round_index"),
        durationSeconds = int("duration_seconds"),
        targetDurationSeconds = int("target_duration_seconds"),
        targetDistanceMeters = dbl("target_distance_meters"),
        restAfterSeconds = int("rest_after_seconds"),
        stationOrder = int("station_order"),
        notes = str("set_notes")
    )

    private fun Map<String, Any?>.toNestedSet(workoutIdFallback: String): WorkoutSetRemoteDto =
        WorkoutSetRemoteDto(
            id = str("id").orEmpty(),
            workoutId = str("workout_id") ?: workoutIdFallback,
            exerciseId = str("exercise_id").orEmpty(),
            setNum = int("set_num"),
            weight = dbl("weight") ?: 0.0,
            reps = int("reps") ?: 0,
            rir = dbl("rir"),
            rpe = dbl("rpe"),
            isWarmup = bool("is_warmup") ?: false,
            setType = str("set_type") ?: "normal",
            blockType = str("block_type") ?: "strength",
            durationSeconds = int("duration_seconds"),
            notes = str("notes")
        )

    private fun Map<String, Any?>.str(key: String): String? =
        (this[key] as? String)?.takeIf { it.isNotBlank() }

    private fun Map<String, Any?>.int(key: String): Int? = (this[key] as? Number)?.toInt()

    private fun Map<String, Any?>.dbl(key: String): Double? = (this[key] as? Number)?.toDouble()

    private fun Map<String, Any?>.bool(key: String): Boolean? = this[key] as? Boolean
}