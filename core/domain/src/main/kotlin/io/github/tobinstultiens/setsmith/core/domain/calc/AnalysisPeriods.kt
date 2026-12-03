package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.LocalDate
import java.time.YearMonth

/** A period inside a longer one, such as a month of a year: its [kind], a day [anchor] in it and its [span]. */
data class SubPeriod(
    val kind: StatisticsPeriodKind,
    val anchor: LocalDate,
    val span: DateSpan,
)

/** The periods the breakdown can show, and the rules for stepping through them and drilling into them (PRG-06). */
object AnalysisPeriods {
    private const val MONTHS_PER_YEAR = 12

    /** The most years the yearly comparison shows at once. */
    const val MAX_YEARS = 4

    /** The periods the breakdown offers: calendar week, month and year, and a custom range. */
    val kinds: List<StatisticsPeriodKind> =
        listOf(
            StatisticsPeriodKind.WEEK,
            StatisticsPeriodKind.MONTH,
            StatisticsPeriodKind.YEAR,
            StatisticsPeriodKind.CUSTOM,
        )

    /** The earliest date a span with an open start is read from. */
    val earliest: LocalDate = LocalDate.of(1900, 1, 1)

    /** The latest date a span with an open end is read to. */
    val latest: LocalDate = LocalDate.of(9999, 12, 31)

    /** The day inside the period [delta] periods after the one containing [anchor] (before for a negative delta). */
    fun step(
        kind: StatisticsPeriodKind,
        anchor: LocalDate,
        delta: Int,
    ): LocalDate =
        when (kind) {
            StatisticsPeriodKind.WEEK -> anchor.plusWeeks(delta.toLong())
            StatisticsPeriodKind.MONTH -> anchor.plusMonths(delta.toLong())
            StatisticsPeriodKind.YEAR -> anchor.plusYears(delta.toLong())
            else -> anchor
        }

    /** Whether the period after the one containing [anchor] has begun by [today]; a period is never opened ahead. */
    fun hasNext(
        kind: StatisticsPeriodKind,
        anchor: LocalDate,
        weekStart: WeekStart,
        today: LocalDate,
    ): Boolean =
        kind != StatisticsPeriodKind.CUSTOM &&
            StatisticsPeriods.span(kind, anchor, weekStart).end?.isBefore(today) == true

    /**
     * The periods one level down: a year's twelve months, a month's weeks (every calendar week that has a day in
     * it, so the first may start in the month before and the last may end in the month after), in date order.
     * Other periods have none. A week's span is always its whole seven days.
     */
    fun children(
        kind: StatisticsPeriodKind,
        anchor: LocalDate,
        weekStart: WeekStart,
    ): List<SubPeriod> =
        when (kind) {
            StatisticsPeriodKind.YEAR -> {
                (1..MONTHS_PER_YEAR).map { month ->
                    subPeriod(StatisticsPeriodKind.MONTH, YearMonth.of(anchor.year, month).atDay(1), weekStart)
                }
            }

            StatisticsPeriodKind.MONTH -> {
                weeksOf(YearMonth.from(anchor), weekStart)
            }

            else -> {
                emptyList()
            }
        }

    private fun subPeriod(
        kind: StatisticsPeriodKind,
        anchor: LocalDate,
        weekStart: WeekStart,
    ) = SubPeriod(kind, anchor, StatisticsPeriods.span(kind, anchor, weekStart))

    private fun weeksOf(
        month: YearMonth,
        weekStart: WeekStart,
    ): List<SubPeriod> {
        val weeks = mutableListOf<SubPeriod>()
        var first = StatisticsPeriods.span(StatisticsPeriodKind.WEEK, month.atDay(1), weekStart).start ?: return weeks
        while (!first.isAfter(month.atEndOfMonth())) {
            weeks += subPeriod(StatisticsPeriodKind.WEEK, first, weekStart)
            first = first.plusWeeks(1)
        }
        return weeks
    }

    /** The dates a read has to cover to know [span] and all [children]: from the earliest start to the latest end. */
    fun readSpan(
        span: DateSpan,
        children: List<SubPeriod>,
    ): DateSpan =
        DateSpan(
            start = span.start?.let { start -> (children.mapNotNull { it.span.start } + start).min() },
            end = span.end?.let { end -> (children.mapNotNull { it.span.end } + end).max() },
        )

    /** The first and last date of [span] with its open sides closed at [earliest] and [latest], for a stored range. */
    fun closed(span: DateSpan): Pair<LocalDate, LocalDate> = (span.start ?: earliest) to (span.end ?: latest)

    /**
     * The years to offer for the yearly comparison: every year with a workout in [workoutDates], plus the year of
     * [today] and the one before, newest first.
     */
    fun yearsToOffer(
        workoutDates: Collection<LocalDate>,
        today: LocalDate,
    ): List<Int> = (workoutDates.map { it.year } + today.year + (today.year - 1)).distinct().sortedDescending()

    /** The years the yearly comparison starts with: the one before the year of [today] and that year. */
    fun defaultYears(today: LocalDate): List<Int> = listOf(today.year - 1, today.year)

    /**
     * The years chosen for the comparison after the user taps [year]: it is added when it was not chosen and there
     * is room for it ([MAX_YEARS]), removed when it was chosen and is not the only one; otherwise nothing changes.
     * Oldest first.
     */
    fun toggleYear(
        chosen: List<Int>,
        year: Int,
    ): List<Int> =
        when {
            year in chosen && chosen.size > 1 -> chosen - year
            year !in chosen && chosen.size < MAX_YEARS -> (chosen + year).sorted()
            else -> chosen.sorted()
        }
}
