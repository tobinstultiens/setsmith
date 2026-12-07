package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.Durations
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalMeasure
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@StringRes
internal fun GoalType.label(): Int =
    when (this) {
        GoalType.ESTIMATED_ONE_REP_MAX -> R.string.goal_type_estimated_1rm
        GoalType.MAX_WEIGHT -> R.string.goal_type_max_weight
        GoalType.MAX_SET_VOLUME -> R.string.goal_type_max_set_volume
        GoalType.WORKOUT_VOLUME -> R.string.goal_type_workout_volume
        GoalType.WORKOUT_REPS -> R.string.goal_type_workout_reps
        GoalType.MAX_WORKOUT_DISTANCE -> R.string.goal_type_max_workout_distance
        GoalType.MAX_WORKOUT_TIME -> R.string.goal_type_max_workout_time
    }

@StringRes
internal fun GoalState.label(): Int =
    when (this) {
        GoalState.NOT_STARTED -> R.string.goal_state_not_started
        GoalState.IN_PROGRESS -> R.string.goal_state_in_progress
        GoalState.REACHED -> R.string.goal_state_reached
        GoalState.ENDED -> R.string.goal_state_ended
    }

/**
 * Writes goal values that are already in their shown unit ([io.github.tobinstultiens.setsmith.core.domain.calc.GoalUnits.toShown]):
 * a weight or volume with its unit, reps with "reps", a distance with its unit, a time as h:mm:ss or m:ss.
 */
internal class GoalValueFormatter(
    private val locale: Locale,
    private val labels: UnitLabels,
) {
    private val numbers =
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 2
            isGroupingUsed = false
        }

    fun format(
        shown: Double,
        measure: GoalMeasure,
        weightUnit: UnitSystem,
        distanceUnit: DistanceUnit,
    ): String =
        when (measure) {
            GoalMeasure.WEIGHT -> "${numbers.format(shown)} ${weightLabel(weightUnit)}"
            GoalMeasure.REPS -> "${numbers.format(shown)} ${if (shown == 1.0) labels.rep else labels.reps}"
            GoalMeasure.DISTANCE -> "${numbers.format(shown)} ${distanceLabel(distanceUnit)}"
            GoalMeasure.TIME -> time(shown.toLong())
        }

    fun weightLabel(unit: UnitSystem): String = if (unit == UnitSystem.METRIC) labels.kilograms else labels.pounds

    fun distanceLabel(unit: DistanceUnit): String =
        when (unit) {
            DistanceUnit.METRES -> labels.metres
            DistanceUnit.KILOMETRES -> labels.kilometres
            DistanceUnit.MILES -> labels.miles
            DistanceUnit.FEET -> labels.feet
        }

    private fun time(seconds: Long): String {
        val (hours, minutes, secs) = Durations.split(seconds)
        return if (hours > 0) {
            "%d:%02d:%02d".format(locale, hours, minutes, secs)
        } else {
            "%d:%02d".format(locale, minutes, secs)
        }
    }
}

@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
internal fun goalValueFormatter(): GoalValueFormatter = GoalValueFormatter(currentLocale(), unitLabels())

@Composable
internal fun goalDateFormat(): DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale())
