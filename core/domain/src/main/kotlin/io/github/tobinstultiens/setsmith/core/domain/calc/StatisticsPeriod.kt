package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.LocalDate
import java.time.YearMonth

/** The periods the exercise statistics (PRG-04) can be calculated over. */
enum class StatisticsPeriodKind {
    /** The day the training screen is open on. */
    WORKOUT,

    /** The calendar week that contains that day; it starts on the day chosen in the settings. */
    WEEK,

    /** The calendar month that contains that day. */
    MONTH,

    /** The calendar year that contains that day. */
    YEAR,

    /** Every set the exercise has. */
    ALL_TIME,

    /** The dates the user chose, both included. */
    CUSTOM,
}

/**
 * A run of dates from [start] to [end], both included; a null bound leaves that side open. A span whose [start] is
 * after its [end] ([isInverted]) holds no date.
 */
data class DateSpan(
    val start: LocalDate?,
    val end: LocalDate?,
) {
    val isInverted: Boolean get() = start != null && end != null && start.isAfter(end)

    operator fun contains(date: LocalDate): Boolean =
        (start == null || !date.isBefore(start)) && (end == null || !date.isAfter(end))

    /** The [sets] dated inside this span. */
    fun filter(sets: List<WorkoutSet>): List<WorkoutSet> = sets.filter { it.date in this }

    companion object {
        /** No limit on either side. */
        val Unbounded = DateSpan(null, null)
    }
}

/** The rules that turn a period choice into the dates it covers. Documented in `docs/calculations.md`. */
object StatisticsPeriods {
    private const val DECEMBER = 12
    private const val LAST_DAY_OF_DECEMBER = 31

    /**
     * The dates [kind] covers when the training screen is open on [day]: that day; the seven days of the week
     * that contains it, starting on [weekStart]; its calendar month; its calendar year; everything; or [custom].
     * Pure: "today" never enters, so the caller passes the day it shows.
     */
    fun span(
        kind: StatisticsPeriodKind,
        day: LocalDate,
        weekStart: WeekStart,
        custom: DateSpan = DateSpan.Unbounded,
    ): DateSpan =
        when (kind) {
            StatisticsPeriodKind.WORKOUT -> {
                DateSpan(day, day)
            }

            StatisticsPeriodKind.WEEK -> {
                val daysIn = Math.floorMod(day.dayOfWeek.value - weekStart.firstDay.value, MonthGrid.DAYS_PER_WEEK)
                val first = day.minusDays(daysIn.toLong())
                DateSpan(first, first.plusDays((MonthGrid.DAYS_PER_WEEK - 1).toLong()))
            }

            StatisticsPeriodKind.MONTH -> {
                val month = YearMonth.from(day)
                DateSpan(month.atDay(1), month.atEndOfMonth())
            }

            StatisticsPeriodKind.YEAR -> {
                DateSpan(LocalDate.of(day.year, 1, 1), LocalDate.of(day.year, DECEMBER, LAST_DAY_OF_DECEMBER))
            }

            StatisticsPeriodKind.ALL_TIME -> {
                DateSpan.Unbounded
            }

            StatisticsPeriodKind.CUSTOM -> {
                custom
            }
        }
}
