package io.github.tobinstultiens.setsmith.feature.progress.statistics

import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseStatistics
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticBest
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** The "max" and "best" values whose set can be opened by tapping them. */
enum class StatisticKind {
    MAX_WEIGHT,
    MAX_REPS,
    MAX_SET_VOLUME,
    BEST_ONE_REP_MAX,
    MAX_DISTANCE,
    MAX_TIME,
    MAX_SPEED,
    BEST_PACE,
}

/** The set behind the "max" or "best" value of [kind], shown under its row. */
data class StatisticPanel(
    val kind: StatisticKind,
    val best: StatisticBest,
)

/**
 * What the statistics screen shows for one exercise.
 *
 * @property weightSystem the unit system whose weight unit the exercise's weights are shown in (its own weight unit
 *   resolved against the app's).
 * @property periods the periods offered, in order; without a workout day (`StatisticsKey.date` null) "this workout" is
 *   not one of them.
 * @property period the chosen period; [span] holds the dates it covers.
 * @property start the first and [end] the last date of the custom range, which only counts with [period] custom.
 * @property statistics the statistics of the period, or null when it holds no set (the screen shows an empty state).
 * @property panel the open set behind a maximum, or null.
 */
data class StatisticsUiState(
    val isLoading: Boolean = true,
    val exerciseName: String = "",
    val exerciseType: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    val weightSystem: UnitSystem = UnitSystem.Default,
    val periods: List<StatisticsPeriodKind> = StatisticsPeriodKind.entries,
    val period: StatisticsPeriodKind = StatisticsPeriodKind.ALL_TIME,
    val span: DateSpan = DateSpan.Unbounded,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val statistics: ExerciseStatistics? = null,
    val panel: StatisticPanel? = null,
)
