package io.github.tobinstultiens.setsmith.feature.progress.analysis

import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

// The names, dates and durations of the analysis as text; the numbers are in AnalysisFormatter.

internal fun AnalysisFormatter.metricLabel(metric: BreakdownMetric): String =
    resources.getString(
        when (metric) {
            BreakdownMetric.WORKOUTS -> R.string.analysis_metric_workouts
            BreakdownMetric.SETS -> R.string.analysis_metric_sets
            BreakdownMetric.REPS -> R.string.analysis_metric_reps
            BreakdownMetric.VOLUME -> R.string.analysis_metric_volume
        },
    )

internal fun AnalysisFormatter.date(date: LocalDate): String = mediumDateFormat.format(date)

internal fun AnalysisFormatter.shortDate(date: LocalDate): String = shortDateFormat.format(date)

internal fun AnalysisFormatter.monthName(month: Int): String =
    Month.of(month).getDisplayName(TextStyle.SHORT_STANDALONE, locale)

/** The title of a period: the month and year, the year, or the first and last day of a week. */
internal fun AnalysisFormatter.periodTitle(
    kind: StatisticsPeriodKind,
    span: DateSpan,
): String {
    val start = span.start
    val end = span.end
    return when {
        start == null || end == null -> datesText(span)
        kind == StatisticsPeriodKind.MONTH -> monthYearFormat.format(start)
        kind == StatisticsPeriodKind.YEAR -> start.year.toString()
        else -> resources.getString(R.string.analysis_dates_range, date(start), date(end))
    }
}

/** The title of a month or a week listed under a year or a month. */
internal fun AnalysisFormatter.childTitle(
    kind: StatisticsPeriodKind,
    span: DateSpan,
): String {
    val start = checkNotNull(span.start)
    val end = checkNotNull(span.end)
    return if (kind == StatisticsPeriodKind.MONTH) {
        monthName(start.monthValue)
    } else {
        resources.getString(R.string.analysis_week_title, shortDate(start), shortDate(end))
    }
}

private fun AnalysisFormatter.datesText(span: DateSpan): String {
    val start = span.start
    val end = span.end
    return when {
        start != null -> resources.getString(R.string.analysis_dates_from, date(start))
        end != null -> resources.getString(R.string.analysis_dates_until, date(end))
        else -> resources.getString(R.string.analysis_dates_all)
    }
}

/** A duration as `0:42:07`, hours not limited to a day's worth. */
internal fun AnalysisFormatter.duration(seconds: Long): String {
    val (hours, minutes, secs) = Durations.split(seconds)
    return "%d:%02d:%02d".format(locale, hours, minutes, secs)
}

internal fun AnalysisFormatter.rangeLabel(range: GraphRange): String =
    resources.getString(
        when (range) {
            GraphRange.ONE_MONTH -> R.string.analysis_duration_range_1_month
            GraphRange.THREE_MONTHS -> R.string.analysis_duration_range_3_months
            GraphRange.SIX_MONTHS -> R.string.analysis_duration_range_6_months
            GraphRange.ONE_YEAR -> R.string.analysis_duration_range_1_year
            GraphRange.ALL -> R.string.analysis_duration_range_all
            GraphRange.CUSTOM -> R.string.analysis_duration_range_custom
        },
    )

internal fun AnalysisFormatter.periodLabel(kind: StatisticsPeriodKind): String =
    resources.getString(
        when (kind) {
            StatisticsPeriodKind.WEEK -> R.string.analysis_period_week
            StatisticsPeriodKind.MONTH -> R.string.analysis_period_month
            StatisticsPeriodKind.YEAR -> R.string.analysis_period_year
            else -> R.string.analysis_period_custom
        },
    )
