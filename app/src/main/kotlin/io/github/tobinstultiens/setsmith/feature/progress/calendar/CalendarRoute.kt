package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.CalendarKey

/**
 * Entry point of the calendar for [key]. [onGoToDay] receives the ISO date of the day to open on the home screen;
 * [onDatePicked] receives the ISO date the user tapped when the calendar is a date picker.
 * [onOpenExercise] receives the id of an exercise tapped in the day panel, whose overview it opens.
 */
@Composable
fun CalendarRoute(
    key: CalendarKey,
    onGoToDay: (String) -> Unit,
    onDatePicked: (String) -> Unit,
    onOpenExercise: (exerciseId: Long) -> Unit,
    onBack: () -> Unit,
    viewModel: CalendarViewModel =
        hiltViewModel<CalendarViewModel, CalendarViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // A calendar left open overnight must not keep marking yesterday as today.
    LifecycleEventEffect(Lifecycle.Event.ON_START, onEvent = viewModel::onScreenStarted)
    // The picked date is part of the state; hand it on once and clear it.
    LaunchedEffect(state.pickedDate) {
        state.pickedDate?.let {
            onDatePicked(it.toString())
            viewModel.onPickHandled()
        }
    }
    CalendarScreen(
        state = state,
        actions =
            CalendarActions(
                onBack = onBack,
                onPreviousMonth = viewModel::onPreviousMonth,
                onNextMonth = viewModel::onNextMonth,
                onMonthChange = viewModel::onMonthChange,
                onTodayClick = viewModel::onTodayClick,
                onDayClick = viewModel::onDayClick,
                onPanelDismiss = viewModel::onPanelDismiss,
                onGoToDay = { onGoToDay(it.toString()) },
                onPreviousWorkoutClick = viewModel::onPreviousWorkoutClick,
                onNextWorkoutClick = viewModel::onNextWorkoutClick,
                onExerciseClick = onOpenExercise,
                onViewChange = viewModel::onViewChange,
                onOneDotChange = viewModel::onOneDotChange,
                onListShowDotsChange = viewModel::onListShowDotsChange,
                onListShowCategoryNamesChange = viewModel::onListShowCategoryNamesChange,
                onListShowSetsChange = viewModel::onListShowSetsChange,
                onLoadEarlier = viewModel::onLoadEarlier,
                onFilterClick = viewModel::onFilterClick,
                onFilterDismiss = viewModel::onFilterDismiss,
                onFilterClear = viewModel::onFilterClear,
                onFilterCategoryToggle = viewModel::onFilterCategoryToggle,
                onFilterMatchChange = viewModel::onFilterMatchChange,
                onFilterExerciseChange = viewModel::onFilterExerciseChange,
                onFilterWeightChange = viewModel::onFilterWeightChange,
                onFilterRepsChange = viewModel::onFilterRepsChange,
            ),
    )
}
