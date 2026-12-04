package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions

/** Where "Recalculate personal records" is: not started, running, or done with [Done.changedMarks] marks changed. */
sealed interface Recalculation {
    data object Idle : Recalculation

    data object Running : Recalculation

    data class Done(
        val changedMarks: Int,
    ) : Recalculation
}

/**
 * The section "General": the colour scheme, the unit system, the first day of the week, the default weight increment
 * and the default bar weight of the plate calculator (TLS-03), both in the weight unit of [unitSystem], and the two
 * behaviour switches.
 */
data class GeneralSettingsUi(
    val themeMode: ThemeMode = ThemeMode.Default,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val weekStart: WeekStart = WeekStart.Default,
    val weightIncrement: Double = WeightIncrement.default(UnitSystem.Default),
    val keepScreenOn: Boolean = false,
    val confirmBeforeExit: Boolean = false,
    val defaultBarWeight: Double = BarWeight.default(UnitSystem.Default),
)

/** The section "Workout": ticking sets, skipping empty days, the workout timer and personal records. */
data class WorkoutSettingsUi(
    val markSetsComplete: Boolean = false,
    val autoSelectNextSet: Boolean = false,
    val skipEmptyDays: Boolean = false,
    val timer: WorkoutTimerOptions = WorkoutTimerOptions.Default,
    val trackRecords: Boolean = true,
    val repCap: Int = OneRepMax.DEFAULT_REP_CAP,
    val recalculation: Recalculation = Recalculation.Idle,
)

/** The section "Exercises": the picker's usage line, how categories are ordered and the options of the graphs. */
data class ExerciseSettingsUi(
    val showUsage: Boolean = false,
    val categoryOrder: CategoryOrder = CategoryOrder.Default,
    val graph: GraphOptions = GraphOptions.Default,
)

/** What the settings screen shows: every option of the app, in the order of its sections (SET-01). */
data class SettingsUiState(
    val general: GeneralSettingsUi = GeneralSettingsUi(),
    val home: HomeDisplayOptions = HomeDisplayOptions.Default,
    val share: WorkoutShareOptions = WorkoutShareOptions.Default,
    val workout: WorkoutSettingsUi = WorkoutSettingsUi(),
    val restTimer: RestTimerOptions = RestTimerOptions.Default,
    val calendar: CalendarDisplayOptions = CalendarDisplayOptions.Default,
    val exercises: ExerciseSettingsUi = ExerciseSettingsUi(),
)
