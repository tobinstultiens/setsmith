package io.github.tobinstultiens.setsmith.feature.progress.analysis

import io.github.tobinstultiens.setsmith.core.domain.calc.AnalysisFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.AnalysisPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRanges
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.SubPeriod
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutBreakdowns
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDurationSeries
import io.github.tobinstultiens.setsmith.core.domain.calc.YearlyComparisons
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.LocalDate

private fun Category.toUi() = CategoryUi(id, name, color)

/** The dates of the period the breakdown shows. */
internal fun BreakdownChoice.span(basics: Basics): DateSpan =
    StatisticsPeriods.span(kind, anchor, basics.weekStart, custom)

/** The months of a year or weeks of a month listed under the breakdown of all categories. */
internal fun BreakdownChoice.children(basics: Basics): List<SubPeriod> =
    if (categoryId == null) AnalysisPeriods.children(kind, anchor, basics.weekStart) else emptyList()

/** The dates the sets have to be read for: the period and everything listed under it. */
internal fun BreakdownChoice.readSpan(basics: Basics): Pair<LocalDate, LocalDate> =
    AnalysisPeriods.closed(AnalysisPeriods.readSpan(span(basics), children(basics)))

/** The breakdown view for [sets] (which cover [readSpan]). All numbers come from the domain calculations. */
internal fun breakdownState(
    choice: BreakdownChoice,
    basics: Basics,
    sets: List<WorkoutSet>,
): BreakdownUiState {
    val span = choice.span(basics)
    val category = basics.categories.firstOrNull { it.id == choice.categoryId }
    val breakdown =
        if (category == null) {
            WorkoutBreakdowns.byCategory(sets, basics.exercises, span)
        } else {
            WorkoutBreakdowns.byExercise(sets, basics.exercises, category.id, span)
        }
    val colors = basics.categories.associate { it.id to it.color }
    val rows =
        breakdown?.rowsBy(choice.metric).orEmpty().mapNotNull { row ->
            if (category == null) {
                basics.categories
                    .firstOrNull {
                        it.id == row.id
                    }?.let { BreakdownRowUi(row.id, it.name, it.color, row.figures, row.shares) }
            } else {
                basics.exercises.firstOrNull { it.id == row.id }?.let {
                    BreakdownRowUi(row.id, it.name, colors.getValue(category.id), row.figures, row.shares)
                }
            }
        }
    return BreakdownUiState(
        period = choice.kind,
        span = span,
        start = choice.custom.start,
        end = choice.custom.end,
        metric = choice.metric,
        hasNext = AnalysisPeriods.hasNext(choice.kind, choice.anchor, basics.weekStart, basics.today),
        canGoUp = category != null || choice.drill.isNotEmpty(),
        openCategory = category?.toUi(),
        total = breakdown?.total,
        rows = rows,
        children =
            choice.children(basics).map {
                val figures = WorkoutBreakdowns.figuresOf(sets, basics.exercises, it.span, AnalysisFilter.None)
                ChildPeriodUi(it.kind, it.anchor, it.span, figures)
            },
    )
}

/** The years a yearly comparison reads sets for: from 1 January of the first to 31 December of the last. */
internal fun YearlyChoice.readSpan(today: LocalDate): Pair<LocalDate, LocalDate> {
    val years = this.years ?: AnalysisPeriods.defaultYears(today)
    return LocalDate.of(years.min(), 1, 1) to LocalDate.of(years.max(), DECEMBER, LAST_DAY_OF_DECEMBER)
}

/** The yearly comparison view for [sets] (which cover [readSpan]) and the dates [workoutDates] have sets on. */
internal fun yearlyState(
    choice: YearlyChoice,
    basics: Basics,
    workoutDates: Collection<LocalDate>,
    sets: List<WorkoutSet>,
): YearlyUiState {
    val years = choice.years ?: AnalysisPeriods.defaultYears(basics.today)
    val categoryId = choice.categoryId?.takeIf { id -> basics.categories.any { it.id == id } }
    val inCategory = basics.exercises.filter { categoryId != null && it.categoryId == categoryId }
    val exerciseId = choice.exerciseId?.takeIf { id -> inCategory.any { it.id == id } }
    return YearlyUiState(
        metric = choice.metric,
        years = years,
        availableYears =
            (
                AnalysisPeriods.yearsToOffer(
                    workoutDates,
                    basics.today,
                ) + years
            ).distinct().sortedDescending(),
        categories = basics.categories.map { it.toUi() },
        exercises = inCategory.map { ExerciseUi(it.id, it.name) },
        categoryId = categoryId,
        exerciseId = exerciseId,
        comparison = YearlyComparisons.of(sets, basics.exercises, years, AnalysisFilter(categoryId, exerciseId)),
    )
}

/** The dates the duration graph shows for [choice]. */
internal fun DurationChoice.span(today: LocalDate): DateSpan = GraphRanges.span(range, today, custom)

/** The duration view for the finished workout times [durations] (which cover [span], closed). */
internal fun durationState(
    choice: DurationChoice,
    today: LocalDate,
    durations: List<WorkoutDuration>,
): DurationUiState {
    val span = choice.span(today)
    val series = WorkoutDurationSeries.of(durations, span)
    return DurationUiState(
        range = choice.range,
        start = choice.custom.start,
        end = choice.custom.end,
        span = span,
        series = series,
        selectedIndex =
            choice.selectedX?.let { x ->
                series?.points?.indexOfFirst { it.date.toEpochDay().toDouble() == x }?.takeIf {
                    it >=
                        0
                }
            },
    )
}

private const val DECEMBER = 12
private const val LAST_DAY_OF_DECEMBER = 31
