package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DayContents
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise

/**
 * Search within one routine (the exercise picker's routine view). An exercise of the routine matches by the picker's
 * one rule, [ExerciseSearch]; a day keeps only its matching exercises and a day without a match is left out. A blank
 * query matches everything and leaves every day, also an empty one.
 */
object RoutineSearch {
    /**
     * The days of [days] with the exercises that match [query], in their order. [exercises] are the exercises by id;
     * a routine exercise whose exercise is not in it never matches.
     */
    fun filter(
        days: List<DayContents>,
        exercises: Map<Long, Exercise>,
        query: String,
    ): List<DayContents> {
        if (query.isBlank()) return days
        val matching = ExerciseSearch.filter(exercises.values.toList(), query).mapTo(mutableSetOf()) { it.id }
        return days
            .map { day -> day.copy(exercises = day.exercises.filter { it.exerciseId in matching }) }
            .filter { it.exercises.isNotEmpty() }
    }
}
