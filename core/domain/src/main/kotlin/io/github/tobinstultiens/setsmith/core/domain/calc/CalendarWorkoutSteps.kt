package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** Stepping from one workout of the calendar to the next or the previous one. */
object CalendarWorkoutSteps {
    /**
     * The nearest day strictly before ([DayDirection.BACKWARD]) or after ([DayDirection.FORWARD]) [from] that has a
     * workout passing [filter], or null when there is none. [days] are all the workout days, in any order; a day is
     * a date with at least one set, so days without sets are never a target. An inactive filter passes every day.
     * The day [from] itself is never the answer.
     */
    fun nearest(
        days: Collection<WorkoutDay>,
        filter: CalendarFilter,
        from: LocalDate,
        direction: DayDirection,
        unitSystemOf: (Exercise) -> UnitSystem,
    ): LocalDate? =
        DayNavigation.nearestWorkoutDate(
            from = from,
            direction = direction,
            workoutDates = days.filter { filter.matches(it, unitSystemOf) }.map { it.date },
        )
}
