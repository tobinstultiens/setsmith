package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/** Whether a day must have trained all the chosen categories or at least one of them. */
enum class CategoryMatch {
    ALL,
    ANY,
}

/**
 * Which workout days the calendar shows. The category part and the exercise part combine with AND; a part that
 * is not set does not limit anything.
 *
 * @property categoryIds the chosen categories; a day matches by [categoryMatch].
 * @property exerciseId the chosen exercise: the day must have a set of it that meets every criterion given.
 * @property minWeightKg "weight at least": the stored kilograms the set must reach. It is only applied when the
 *   exercise's type records weight.
 * @property minReps "reps at least": only applied when the exercise's type records reps.
 */
data class CalendarFilter(
    val categoryIds: Set<Long> = emptySet(),
    val categoryMatch: CategoryMatch = CategoryMatch.ALL,
    val exerciseId: Long? = null,
    val minWeightKg: Double? = null,
    val minReps: Int? = null,
) {
    /** Whether the filter limits anything at all. */
    val isActive: Boolean get() = categoryIds.isNotEmpty() || exerciseId != null

    /**
     * Whether [day] passes the filter. The weight criterion is compared the way weights are shown, in the unit
     * [unitSystemOf] gives for the exercise (rounded to the displayed decimals through [UnitConverter]), so a set
     * shown as 100 kg reaches "at least 100 kg" whatever the rounding of the stored value.
     */
    fun matches(
        day: WorkoutDay,
        unitSystemOf: (Exercise) -> UnitSystem,
    ): Boolean = matchesCategories(day) && matchesExercise(day, unitSystemOf)

    /** Keeps only the criteria that [exercise] records; no exercise (null) means no exercise part at all. */
    fun forExercise(exercise: Exercise?): CalendarFilter =
        if (exercise == null) {
            copy(exerciseId = null, minWeightKg = null, minReps = null)
        } else {
            copy(
                exerciseId = exercise.id,
                minWeightKg = minWeightKg.takeIf { exercise.type.hasWeight },
                minReps = minReps.takeIf { exercise.type.hasReps },
            )
        }

    private fun matchesCategories(day: WorkoutDay): Boolean {
        if (categoryIds.isEmpty()) return true
        val trained = day.categories.mapTo(mutableSetOf()) { it.id }
        return when (categoryMatch) {
            CategoryMatch.ALL -> trained.containsAll(categoryIds)
            CategoryMatch.ANY -> categoryIds.any { it in trained }
        }
    }

    private fun matchesExercise(
        day: WorkoutDay,
        unitSystemOf: (Exercise) -> UnitSystem,
    ): Boolean {
        val id = exerciseId ?: return true
        val entry = day.exercises.firstOrNull { it.exercise.id == id }
        return entry != null && hasQualifyingSet(entry, unitSystemOf(entry.exercise))
    }

    private fun hasQualifyingSet(
        entry: WorkoutDayExercise,
        unitSystem: UnitSystem,
    ): Boolean {
        val type = entry.exercise.type
        val weight = minWeightKg?.takeIf { type.hasWeight }?.let { UnitConverter.toDisplayWeight(it, unitSystem) }
        val reps = minReps?.takeIf { type.hasReps }
        // A drop never qualifies a day on its own: like a record, the filter asks for a set (SetCounting.bests).
        return SetCounting.bests(entry.sets).any { set ->
            (weight == null || UnitConverter.toDisplayWeight(set.weightKg, unitSystem) >= weight) &&
                (reps == null || set.reps >= reps)
        }
    }
}
