package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.AnalysisPeriods
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.LocalDate

/** What every view needs besides its own choices: the settings, the categories and exercises, and today. */
internal data class Basics(
    val system: UnitSystem,
    val weekStart: WeekStart,
    val categories: List<Category>,
    val exercises: List<Exercise>,
    val today: LocalDate,
)

/** What the user chose in the breakdown; one level of the drill-down is a [PeriodLevel]. */
internal data class BreakdownChoice(
    val kind: StatisticsPeriodKind,
    val anchor: LocalDate,
    val custom: DateSpan = DateSpan.Unbounded,
    val drill: List<PeriodLevel> = emptyList(),
    val categoryId: Long? = null,
    val metric: BreakdownMetric = BreakdownMetric.WORKOUTS,
)

/** A period the user drilled down from: its kind and a day in it. */
internal data class PeriodLevel(
    val kind: StatisticsPeriodKind,
    val anchor: LocalDate,
)

/** What the user chose in the yearly comparison; [years] is null until the user changes it (this and last year). */
internal data class YearlyChoice(
    val metric: BreakdownMetric = BreakdownMetric.WORKOUTS,
    val years: List<Int>? = null,
    val categoryId: Long? = null,
    val exerciseId: Long? = null,
)

/** What the user chose in the duration graph; [selectedX] is the day number of the tapped point. */
internal data class DurationChoice(
    val range: GraphRange = GraphRange.ALL,
    val custom: DateSpan = DateSpan.Unbounded,
    val selectedX: Double? = null,
)

/** The saved-state keys of the analysis screen; the choices survive rotation and the app being killed. */
internal object AnalysisKeys {
    const val VIEW = "analysisView"
    const val KIND = "analysisKind"
    const val ANCHOR = "analysisAnchor"
    const val START = "analysisStart"
    const val END = "analysisEnd"
    const val DRILL = "analysisDrill"
    const val CATEGORY = "analysisCategory"
    const val METRIC = "analysisMetric"
    const val Y_METRIC = "yearlyMetric"
    const val Y_YEARS = "yearlyYears"
    const val Y_CATEGORY = "yearlyCategory"
    const val Y_EXERCISE = "yearlyExercise"
    const val D_RANGE = "durationRange"
    const val D_START = "durationStart"
    const val D_END = "durationEnd"
    const val D_SELECTED = "durationSelected"
}

private fun parseDate(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }

internal fun SavedStateHandle.view(): AnalysisView =
    enumOrNull<AnalysisView>(get<String>(AnalysisKeys.VIEW)) ?: AnalysisView.BREAKDOWN

internal fun SavedStateHandle.restoreBreakdown(today: LocalDate): BreakdownChoice {
    val kind =
        enumOrNull<StatisticsPeriodKind>(get<String>(AnalysisKeys.KIND))
            ?.takeIf { it in AnalysisPeriods.kinds }
            ?: StatisticsPeriodKind.MONTH
    return BreakdownChoice(
        kind = kind,
        anchor = parseDate(get<String>(AnalysisKeys.ANCHOR)) ?: today,
        custom = DateSpan(parseDate(get<String>(AnalysisKeys.START)), parseDate(get<String>(AnalysisKeys.END))),
        drill =
            get<ArrayList<String>>(AnalysisKeys.DRILL).orEmpty().mapNotNull { entry ->
                val kindName = entry.substringBefore(LEVEL_SEPARATOR)
                val anchor = parseDate(entry.substringAfter(LEVEL_SEPARATOR))
                enumOrNull<StatisticsPeriodKind>(kindName)?.let { level -> anchor?.let { PeriodLevel(level, it) } }
            },
        categoryId = get<Long>(AnalysisKeys.CATEGORY),
        metric = enumOrNull<BreakdownMetric>(get<String>(AnalysisKeys.METRIC)) ?: BreakdownMetric.WORKOUTS,
    )
}

internal fun SavedStateHandle.save(choice: BreakdownChoice) {
    set(AnalysisKeys.KIND, choice.kind.name)
    set(AnalysisKeys.ANCHOR, choice.anchor.toString())
    set(AnalysisKeys.START, choice.custom.start?.toString())
    set(AnalysisKeys.END, choice.custom.end?.toString())
    set(AnalysisKeys.DRILL, ArrayList(choice.drill.map { "${it.kind.name}$LEVEL_SEPARATOR${it.anchor}" }))
    set(AnalysisKeys.CATEGORY, choice.categoryId)
    set(AnalysisKeys.METRIC, choice.metric.name)
}

internal fun SavedStateHandle.restoreYearly(): YearlyChoice =
    YearlyChoice(
        metric = enumOrNull<BreakdownMetric>(get<String>(AnalysisKeys.Y_METRIC)) ?: BreakdownMetric.WORKOUTS,
        years = get<ArrayList<Int>>(AnalysisKeys.Y_YEARS)?.takeIf { it.isNotEmpty() }?.sorted(),
        categoryId = get<Long>(AnalysisKeys.Y_CATEGORY),
        exerciseId = get<Long>(AnalysisKeys.Y_EXERCISE),
    )

internal fun SavedStateHandle.save(choice: YearlyChoice) {
    set(AnalysisKeys.Y_METRIC, choice.metric.name)
    set(AnalysisKeys.Y_YEARS, choice.years?.let { ArrayList(it) })
    set(AnalysisKeys.Y_CATEGORY, choice.categoryId)
    set(AnalysisKeys.Y_EXERCISE, choice.exerciseId)
}

internal fun SavedStateHandle.restoreDuration(): DurationChoice =
    DurationChoice(
        range = GraphRange.fromName(get<String>(AnalysisKeys.D_RANGE), GraphRange.ALL),
        custom = DateSpan(parseDate(get<String>(AnalysisKeys.D_START)), parseDate(get<String>(AnalysisKeys.D_END))),
        selectedX = get<Double>(AnalysisKeys.D_SELECTED),
    )

internal fun SavedStateHandle.save(choice: DurationChoice) {
    set(AnalysisKeys.D_RANGE, choice.range.name)
    set(AnalysisKeys.D_START, choice.custom.start?.toString())
    set(AnalysisKeys.D_END, choice.custom.end?.toString())
    set(AnalysisKeys.D_SELECTED, choice.selectedX)
}

private const val LEVEL_SEPARATOR = '|'
