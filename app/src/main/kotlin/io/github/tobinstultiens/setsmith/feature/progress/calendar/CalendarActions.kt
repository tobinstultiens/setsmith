package io.github.tobinstultiens.setsmith.feature.progress.calendar

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import java.time.LocalDate
import java.time.YearMonth

/** Everything the calendar screen reports back, grouped so the screen has one parameter for it. */
data class CalendarActions(
    val onBack: () -> Unit = {},
    val onPreviousMonth: () -> Unit = {},
    val onNextMonth: () -> Unit = {},
    val onMonthChange: (YearMonth) -> Unit = {},
    val onTodayClick: () -> Unit = {},
    val onDayClick: (LocalDate) -> Unit = {},
    val onPanelDismiss: () -> Unit = {},
    val onGoToDay: (LocalDate) -> Unit = {},
    val onPreviousWorkoutClick: () -> Unit = {},
    val onNextWorkoutClick: () -> Unit = {},
    val onExerciseClick: (exerciseId: Long) -> Unit = {},
    val onViewChange: (CalendarView) -> Unit = {},
    val onOneDotChange: (Boolean) -> Unit = {},
    val onListShowDotsChange: (Boolean) -> Unit = {},
    val onListShowCategoryNamesChange: (Boolean) -> Unit = {},
    val onListShowSetsChange: (Boolean) -> Unit = {},
    val onLoadEarlier: () -> Unit = {},
    val onFilterClick: () -> Unit = {},
    val onFilterDismiss: () -> Unit = {},
    val onFilterClear: () -> Unit = {},
    val onFilterCategoryToggle: (Long) -> Unit = {},
    val onFilterMatchChange: (CategoryMatch) -> Unit = {},
    val onFilterExerciseChange: (Long?) -> Unit = {},
    val onFilterWeightChange: (String) -> Unit = {},
    val onFilterRepsChange: (String) -> Unit = {},
)
