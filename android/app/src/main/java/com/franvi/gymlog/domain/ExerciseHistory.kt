package com.franvi.gymlog.domain

import com.franvi.gymlog.data.local.WorkoutEntity
import com.franvi.gymlog.data.local.WorkoutSetEntity

/**
 * Hydrates the "last session" hint per exercise from the local Room tables.
 *
 * Shared by TrainScreen (live UI) and the unit tests so both verify the same
 * hydration rule: the newest working set per exercise, ordered by the workout
 * start time and then by set order. Warmup sets and empty rows (no weight, no
 * reps and no duration) never qualify — an exercise whose history only holds
 * those is absent from the map instead of showing a phantom last session.
 */
object ExerciseHistoryResolver {
    fun lastWorkingSetByExercise(
        allSets: List<WorkoutSetEntity>,
        recentWorkouts: List<WorkoutEntity>
    ): Map<String, WorkoutSetEntity> {
        val workoutOrder = recentWorkouts.associate { it.id to it.startedAtMs }
        return allSets
            .filter { !it.isWarmup && (it.weightKg > 0.0 || it.reps > 0 || (it.durationSeconds ?: 0) > 0) }
            .groupBy { it.exerciseId }
            .mapValues { (_, sets) ->
                sets.maxWithOrNull(
                    compareBy<WorkoutSetEntity> { workoutOrder[it.workoutId] ?: 0L }.thenBy { it.setOrder }
                )
            }
            .filterValues { it != null }
            .mapValues { it.value!! }
    }
}