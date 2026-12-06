package io.github.tobinstultiens.setsmith.feature.progress.calendar

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth

/**
 * What the calendar shows.
 *
 * @property isPicker true when the calendar was opened to pick a date: no panel, no filter, month view only.
 * @property month the month the month view shows.
 * @property selectedDate the day marked in the grid and shown in [panel], or null.
 * @property workoutCount the workouts of [month] in the month view (the days with a set that pass the filter), or
 *   the number of workouts the list shows in the list view.
 * @property dots the dots of every workout day in the loaded range that passes the filter.
 * @property entries the list view's workouts, newest first.
 * @property hasEarlier whether the list view could load an earlier year.
 * @property previousWorkout the nearest earlier day with a workout that passes the filter, [nextWorkout] the nearest
 *   later one; null when there is none (the controls are off). They look at the whole history, not at the loaded
 *   months, and start from the selected day (see `CalendarWorkoutSteps`).
 * @property pickedDate the day tapped in the picker; the route hands it on and calls `onPickHandled`.
 */
data class CalendarUiState(
    val isPicker: Boolean,
    val month: YearMonth,
    val today: LocalDate,
    val selectedDate: LocalDate?,
    val isLoading: Boolean = true,
    /** A placeholder while [isLoading]; the screens draw nothing week-based until the real day is known. */
    val weekStart: WeekStart = WeekStart.Default,
    val options: CalendarDisplayOptions = CalendarDisplayOptions.Default,
    val workoutCount: Int = 0,
    val dots: Map<LocalDate, DayDotsUi> = emptyMap(),
    val entries: List<CalendarEntryUi> = emptyList(),
    val hasEarlier: Boolean = false,
    val panel: DayPanelUi? = null,
    val filter: CalendarFilterUi = CalendarFilterUi(),
    val pickedDate: LocalDate? = null,
    val previousWorkout: LocalDate? = null,
    val nextWorkout: LocalDate? = null,
) {
    val view: CalendarView get() = options.view
}

/** The dots of one day: a colour per dot, how many categories did not fit, and all category names for TalkBack. */
data class DayDotsUi(
    val colors: List<Int>,
    val hidden: Int,
    val categoryNames: List<String>,
)

/**
 * One exercise of a day; [weightUnit] is the unit system its weight is shown in. [superset] is the superset (LOG-11)
 * it belongs to that day; only the day panel fills it, the list view shows no supersets. [topSet] is the set the
 * panel's one-line summary names ([io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords.topSet]).
 * [sets] are numbered with each set's drops under it, and [setCount] counts a set with its drops once (EFF-03,
 * `SetCounting.count`).
 */
data class CalendarExerciseUi(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val weightUnit: UnitSystem,
    val sets: List<NumberedSet>,
    val superset: SupersetLabel? = null,
    val topSet: WorkoutSet? = null,
    val setCount: Int = sets.size,
)

/** A workout in the list view. */
data class CalendarEntryUi(
    val date: LocalDate,
    val dots: DayDotsUi,
    val exercises: List<CalendarExerciseUi>,
)

/**
 * The panel of the selected day. [comment] is the workout comment, which can exist without any sets; [categoryNames]
 * are the categories of the day's exercises and [duration] the length of its finished workout timer, if it has one.
 */
data class DayPanelUi(
    val date: LocalDate,
    val exercises: List<CalendarExerciseUi>,
    val comment: String?,
    val categoryNames: List<String> = emptyList(),
    val duration: Duration? = null,
)

data class FilterCategoryUi(
    val id: Long,
    val name: String,
    val color: Int,
    val isSelected: Boolean,
)

data class FilterExerciseUi(
    val id: Long,
    val name: String,
)

/**
 * The filter: what is chosen, what is offered, and whether the dialog is open. [weightUnit] is the unit the weight
 * criterion is typed in; [showWeight] and [showReps] say whether the chosen exercise records them.
 */
data class CalendarFilterUi(
    val isActive: Boolean = false,
    val isDialogOpen: Boolean = false,
    val categories: List<FilterCategoryUi> = emptyList(),
    val categoryMatch: CategoryMatch = CategoryMatch.ALL,
    val exercises: List<FilterExerciseUi> = emptyList(),
    val selectedExercise: FilterExerciseUi? = null,
    val showWeight: Boolean = false,
    val showReps: Boolean = false,
    val weightText: String = "",
    val repsText: String = "",
    val weightUnit: UnitSystem = UnitSystem.Default,
) {
    val selectedCategoryNames: List<String> get() = categories.filter { it.isSelected }.map { it.name }
}
