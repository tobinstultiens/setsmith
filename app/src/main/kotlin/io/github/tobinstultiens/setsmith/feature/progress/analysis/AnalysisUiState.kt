package io.github.tobinstultiens.setsmith.feature.progress.analysis

import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownShares
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.DurationSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.calc.YearlyComparison
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** The three views of the analysis screen (PRG-06). */
enum class AnalysisView {
    BREAKDOWN,
    YEARLY,
    DURATION,
}

/** A category to show: its name and its colour as a 32-bit ARGB value. */
data class CategoryUi(
    val id: Long,
    val name: String,
    val color: Int,
)

/** An exercise to choose in the yearly comparison. */
data class ExerciseUi(
    val id: Long,
    val name: String,
)

/** One category or exercise of the breakdown: [color] is the category's colour (an exercise has its category's). */
data class BreakdownRowUi(
    val id: Long,
    val name: String,
    val color: Int,
    val figures: BreakdownFigures,
    val shares: BreakdownShares,
)

/** A week of a month or a month of a year, listed under the breakdown: its [figures] are those of the whole period. */
data class ChildPeriodUi(
    val kind: StatisticsPeriodKind,
    val anchor: LocalDate,
    val span: DateSpan,
    val figures: BreakdownFigures,
)

/**
 * The breakdown view. With [total] null the period has no sets (an empty state). [openCategory] is the category
 * whose exercises are listed; [canGoUp] is true when Back goes one level up inside the screen (out of a category, or
 * from a month or week to the year or month it was opened from).
 */
data class BreakdownUiState(
    val period: StatisticsPeriodKind = StatisticsPeriodKind.MONTH,
    val span: DateSpan = DateSpan.Unbounded,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val metric: BreakdownMetric = BreakdownMetric.WORKOUTS,
    val hasNext: Boolean = false,
    val canGoUp: Boolean = false,
    val openCategory: CategoryUi? = null,
    val total: BreakdownFigures? = null,
    val rows: List<BreakdownRowUi> = emptyList(),
    val children: List<ChildPeriodUi> = emptyList(),
)

/**
 * The yearly comparison view: [years] are the chosen years (oldest first) out of [availableYears] (newest first);
 * [categoryId] and [exerciseId] limit it (an exercise belongs to the chosen category).
 */
data class YearlyUiState(
    val metric: BreakdownMetric = BreakdownMetric.WORKOUTS,
    val years: List<Int> = emptyList(),
    val availableYears: List<Int> = emptyList(),
    val categories: List<CategoryUi> = emptyList(),
    val exercises: List<ExerciseUi> = emptyList(),
    val categoryId: Long? = null,
    val exerciseId: Long? = null,
    val comparison: YearlyComparison? = null,
)

/** The workout duration view: the range, and the series with its average, or null when no time lies in it. */
data class DurationUiState(
    val range: GraphRange = GraphRange.ALL,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val span: DateSpan = DateSpan.Unbounded,
    val series: DurationSeries? = null,
    val selectedIndex: Int? = null,
)

/** Everything the analysis screen shows; only the state of the chosen [view] is filled in. */
data class AnalysisUiState(
    val isLoading: Boolean = true,
    val view: AnalysisView = AnalysisView.BREAKDOWN,
    val weightSystem: UnitSystem = UnitSystem.METRIC,
    val breakdown: BreakdownUiState = BreakdownUiState(),
    val yearly: YearlyUiState = YearlyUiState(),
    val duration: DurationUiState = DurationUiState(),
) {
    /** Whether Back goes one level up inside the screen instead of leaving it. */
    val canGoUp: Boolean get() = view == AnalysisView.BREAKDOWN && breakdown.canGoUp
}
