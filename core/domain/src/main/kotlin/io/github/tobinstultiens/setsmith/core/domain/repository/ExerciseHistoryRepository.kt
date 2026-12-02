package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import java.time.LocalDate

/**
 * The read side of an exercise's history (PRG-01), kept apart from [WorkoutRepository] so that interface stays
 * within the size limit. It only reads, so it never schedules a backup. All functions are main-safe.
 */
interface ExerciseHistoryRepository {
    /**
     * One page of the history of [exerciseId], newest workout first: at most [limit] workouts (days with at least one
     * set of the exercise), each with its sets in workout order. [before] is the date of the last workout of the
     * previous page; only earlier dates are returned, and null starts at the newest. A page shorter than [limit]
     * is the last one. Paging by date means a set added between two loads never repeats or skips a workout.
     */
    suspend fun getHistoryPage(
        exerciseId: Long,
        before: LocalDate?,
        limit: Int,
    ): List<ExerciseWorkout>
}
