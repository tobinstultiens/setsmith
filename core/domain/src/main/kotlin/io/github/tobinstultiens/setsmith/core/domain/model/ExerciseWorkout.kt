package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * A workout of one exercise as the history shows it: one day on which the exercise has at least one set, with those
 * sets in workout order ([WorkoutSet.order], then id).
 */
data class ExerciseWorkout(
    val date: LocalDate,
    val sets: List<WorkoutSet>,
) {
    companion object {
        /**
         * Groups [sets] of one exercise, already ordered newest date first and by set order within a date, into
         * workouts that keep that order.
         */
        fun group(sets: List<WorkoutSet>): List<ExerciseWorkout> =
            sets
                .groupBy { it.date }
                .map { (date, onDate) -> ExerciseWorkout(date, onDate) }
    }
}
