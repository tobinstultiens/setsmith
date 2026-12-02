package io.github.tobinstultiens.setsmith.core.domain.calc

import java.time.LocalDate

/** Which way to move through the days. */
enum class DayDirection { BACKWARD, FORWARD }

/** Moving between days on the home screen. */
object DayNavigation {
    /**
     * The day after moving one step from [from] in [direction].
     *
     * Without [skipEmptyDays] that is the neighbouring day. With it, the nearest day in that direction on
     * which a workout was logged ([workoutDates]); when there is none in that direction, the neighbouring day.
     */
    fun move(
        from: LocalDate,
        direction: DayDirection,
        skipEmptyDays: Boolean,
        workoutDates: Collection<LocalDate>,
    ): LocalDate {
        val neighbour =
            when (direction) {
                DayDirection.BACKWARD -> from.minusDays(1)
                DayDirection.FORWARD -> from.plusDays(1)
            }
        if (!skipEmptyDays) return neighbour
        return nearestWorkoutDate(from, direction, workoutDates) ?: neighbour
    }

    /** The closest date of [workoutDates] strictly before or after [from], or null if there is none. */
    fun nearestWorkoutDate(
        from: LocalDate,
        direction: DayDirection,
        workoutDates: Collection<LocalDate>,
    ): LocalDate? =
        when (direction) {
            DayDirection.BACKWARD -> workoutDates.filter { it < from }.maxOrNull()
            DayDirection.FORWARD -> workoutDates.filter { it > from }.minOrNull()
        }
}
