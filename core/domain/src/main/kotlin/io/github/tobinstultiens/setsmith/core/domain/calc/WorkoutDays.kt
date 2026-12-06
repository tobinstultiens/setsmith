package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate
import java.time.YearMonth

/** One exercise of a workout day with its sets in set order; [category] is null if its category no longer exists. */
data class WorkoutDayExercise(
    val exercise: Exercise,
    val category: Category?,
    val sets: List<WorkoutSet>,
)

/**
 * A day with at least one logged set. [exercises] are in workout order ([WorkoutOrder]: the day's order) and
 * [categories] are the trained categories, each once, in the order the user chose for categories.
 */
data class WorkoutDay(
    val date: LocalDate,
    val exercises: List<WorkoutDayExercise>,
    val categories: List<Category>,
)

/** The dots of a day in the month view: [categories] that get a dot, and how many more did not fit ([hidden]). */
data class DayDots(
    val categories: List<Category>,
    val hidden: Int,
)

/** What the calendar derives from logged sets. */
object WorkoutDays {
    /** The most dots a day shows; a day with more trained categories shows this many and counts the rest. */
    const val MAX_DOTS = 3

    /**
     * The workout days of [sets], oldest first. A day exists for every date with a set; a set whose exercise is
     * not in [exercises] is left out of the day's exercises. [categoriesInOrder] is the user's category order.
     */
    fun build(
        sets: List<WorkoutSet>,
        exercises: Map<Long, Exercise>,
        categoriesInOrder: List<Category>,
    ): List<WorkoutDay> {
        val categoryById = categoriesInOrder.associateBy { it.id }
        // Planned sets count nowhere: a day with only planned sets is no workout in the calendar (PlannedSets).
        return PlannedSets
            .done(sets)
            .groupBy { it.date }
            .toSortedMap()
            .map { (date, daySets) ->
                val dayExercises =
                    WorkoutOrder
                        .sort(daySets)
                        .groupBy { it.exerciseId }
                        .mapNotNull { (exerciseId, exerciseSets) ->
                            val exercise = exercises[exerciseId] ?: return@mapNotNull null
                            WorkoutDayExercise(
                                exercise = exercise,
                                category = categoryById[exercise.categoryId],
                                sets = exerciseSets,
                            )
                        }
                val trained = dayExercises.mapNotNullTo(mutableSetOf()) { it.category?.id }
                WorkoutDay(date, dayExercises, categoriesInOrder.filter { it.id in trained })
            }
    }

    /** The dots for [day]: one per category up to [MAX_DOTS], or a single dot (the first category) with [oneDot]. */
    fun dots(
        day: WorkoutDay,
        oneDot: Boolean,
    ): DayDots =
        if (oneDot) {
            DayDots(day.categories.take(1), hidden = 0)
        } else {
            DayDots(day.categories.take(MAX_DOTS), hidden = (day.categories.size - MAX_DOTS).coerceAtLeast(0))
        }

    /** How many of [days] fall in [month]: a workout is a day with at least one logged set. */
    fun workoutCount(
        days: Collection<WorkoutDay>,
        month: YearMonth,
    ): Int = days.count { YearMonth.from(it.date) == month }
}
