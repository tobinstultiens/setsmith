package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ProgressCount
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.UnitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The home screen: the selected day in the top bar with its workout timer (LOG-10) under it, and below them its
 * exercises with their sets, or an empty state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
    onTodayClick: () -> Unit,
    onCalendarClick: () -> Unit,
    onAddExerciseClick: () -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
    modifier: Modifier = Modifier,
    onCommentWorkoutClick: () -> Unit = {},
    onCommentChange: (String) -> Unit = {},
    onCommentSave: (String) -> Unit = {},
    onCommentDelete: () -> Unit = {},
    onCommentDismiss: () -> Unit = {},
    selection: HomeSelectionActions = HomeSelectionActions(),
    transfer: HomeTransferActions = HomeTransferActions(),
    supersets: HomeSupersetActions = HomeSupersetActions(),
    timer: HomeTimerActions = HomeTimerActions(),
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = dayTitle(state, locale)
    val snackbar = rememberHomeMessages(state, transfer, supersets, timer)
    // Back leaves selection mode before it leaves the screen.
    BackHandler(enabled = state.isSelecting, onBack = selection.onClose)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            val selected = state.selection
            if (selected != null) {
                SelectionTopBar(selected, selection)
            } else {
                DayTopBar(
                    state = state,
                    dateText = dateText,
                    onPreviousDayClick = onPreviousDayClick,
                    onNextDayClick = onNextDayClick,
                    onTodayClick = onTodayClick,
                    onCalendarClick = onCalendarClick,
                    onAddExerciseClick = onAddExerciseClick,
                    onMenuItemClick = onMenuItemClick,
                    onThemeClick = onThemeClick,
                    onCommentWorkoutClick = onCommentWorkoutClick,
                    transfer = transfer,
                    onCopySupersetClick = supersets.onCopyClick,
                    timer = timer,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // Swiping left shows the next day and swiping right the previous one, like turning pages of a log; not while
        // exercises are selected, since the selection belongs to this day.
        Column(
            modifier =
                Modifier.padding(padding).fillMaxSize().let {
                    if (state.isSelecting) it else it.swipeBetweenDays(onPreviousDayClick, onNextDayClick)
                },
        ) {
            state.workoutComment?.let { WorkoutCommentRow(text = it, onClick = onCommentWorkoutClick) }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                DayBody(state, locale, onAddExerciseClick, onExerciseClick, selection, transfer, supersets.onEdit)
            }
        }
    }
    state.commentDialog?.let { dialog ->
        WorkoutCommentDialog(
            dialog = dialog,
            onCommentChange = onCommentChange,
            onCommentSave = onCommentSave,
            onCommentDelete = onCommentDelete,
            onCommentDismiss = onCommentDismiss,
        )
    }
    state.selection?.let { selected ->
        if (selected.isReordering) ReorderSheet(state, selection)
        selected.deletion?.let { DeleteExercisesDialog(it, selection) }
    }
    HomeDialogs(state, transfer, supersets, timer)
}

/** The day's workout, or the empty state, which offers "Copy previous workout" when there is one to copy. */
@Composable
private fun DayBody(
    state: HomeUiState,
    locale: Locale,
    onAddExerciseClick: () -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
    selection: HomeSelectionActions,
    transfer: HomeTransferActions,
    onSupersetClick: (Long) -> Unit,
) {
    if (state.isLoading) return

    when {
        state.isEmpty -> {
            EmptyDay(
                onStartWorkoutClick = onAddExerciseClick,
                onCopyPreviousClick = transfer.onCopyPreviousClick.takeIf { state.transfer.hasPrevious },
            )
        }

        else -> {
            WorkoutList(state, locale, onExerciseClick, selection, onSupersetClick)
        }
    }
}

/**
 * What selection mode on the home screen does (LOG-07). [onLongClick] starts it with an exercise (or adds one),
 * [onToggle] selects or deselects one with a tap, [onClose] leaves it. The action bar offers Reorder, Replace (with
 * exactly one exercise selected; [onReplaceClick] gets it), Delete and Superset (LOG-11, [onSupersetClick]: create a
 * superset or add to one, as `HomeSelectionUi.supersetAction` says). [onSupersetMove] moves a whole superset in the
 * reorder list (TalkBack).
 */
data class HomeSelectionActions(
    val onLongClick: (exerciseId: Long) -> Unit = {},
    val onToggle: (exerciseId: Long) -> Unit = {},
    val onClose: () -> Unit = {},
    val onReorderClick: () -> Unit = {},
    val onReorderDone: () -> Unit = {},
    val onExercisesReorder: (exerciseIds: List<Long>) -> Unit = {},
    val onExerciseMove: (exerciseId: Long, by: Int) -> Unit = { _, _ -> },
    val onReplaceClick: (exerciseId: Long) -> Unit = {},
    val onDeleteClick: () -> Unit = {},
    val onDeleteConfirm: () -> Unit = {},
    val onDeleteDismiss: () -> Unit = {},
    val onSupersetClick: () -> Unit = {},
    val onSupersetMove: (memberId: Long, by: Int) -> Unit = { _, _ -> },
)

/** The usual top bar: the app's actions and below them the day with its arrows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayTopBar(
    state: HomeUiState,
    dateText: String,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
    onTodayClick: () -> Unit,
    onCalendarClick: () -> Unit,
    onAddExerciseClick: () -> Unit,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
    onCommentWorkoutClick: () -> Unit,
    transfer: HomeTransferActions,
    onCopySupersetClick: () -> Unit,
    timer: HomeTimerActions,
) {
    Column {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name)) },
            actions = {
                IconButton(onClick = onCalendarClick) {
                    Icon(SetsmithIcons.Calendar, contentDescription = stringResource(R.string.action_calendar))
                }
                IconButton(onClick = onAddExerciseClick) {
                    Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.action_add_exercise))
                }
                OverflowMenu(
                    state = state,
                    onMenuItemClick = onMenuItemClick,
                    onThemeClick = onThemeClick,
                    onCommentWorkoutClick = onCommentWorkoutClick,
                    transfer = transfer,
                    onCopySupersetClick = onCopySupersetClick,
                    onWorkoutTimesClick = timer.onEntryOpen,
                )
            },
        )
        DayNavigator(
            dateText = dateText,
            onPreviousDayClick = onPreviousDayClick,
            onNextDayClick = onNextDayClick,
            onTodayClick = onTodayClick,
        )
        state.timer?.let { TimerSection(it, timer) }
    }
}

/** Arrows to the previous and next day around the date; tapping the date returns to today. */
@Composable
private fun DayNavigator(
    dateText: String,
    onPreviousDayClick: () -> Unit,
    onNextDayClick: () -> Unit,
    onTodayClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousDayClick) {
            Icon(SetsmithIcons.ChevronLeft, contentDescription = stringResource(R.string.action_previous_day))
        }
        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(onClickLabel = stringResource(R.string.action_go_to_today), onClick = onTodayClick)
                    .padding(vertical = Spacing.Md),
        )
        IconButton(onClick = onNextDayClick) {
            Icon(SetsmithIcons.ChevronRight, contentDescription = stringResource(R.string.action_next_day))
        }
    }
    HorizontalDivider()
}

/** Calls [onPrevious] after a horizontal drag to the right and [onNext] after one to the left. */
@Composable
private fun Modifier.swipeBetweenDays(
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier {
    val previous by rememberUpdatedState(onPrevious)
    val next by rememberUpdatedState(onNext)
    val threshold = with(LocalDensity.current) { SwipeThreshold.toPx() }
    return pointerInput(threshold) {
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragEnd = {
                when {
                    dragged <= -threshold -> next()
                    dragged >= threshold -> previous()
                }
            },
            onHorizontalDrag = { _, amount -> dragged += amount },
        )
    }
}

private val SwipeThreshold = 64.dp

@Composable
private fun dayTitle(
    state: HomeUiState,
    locale: Locale,
): String =
    when (state.relativeDay) {
        RelativeDay.TODAY -> stringResource(R.string.home_day_today)
        RelativeDay.YESTERDAY -> stringResource(R.string.home_day_yesterday)
        RelativeDay.TOMORROW -> stringResource(R.string.home_day_tomorrow)
        RelativeDay.OTHER -> state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    }

/** The empty day: start a workout, or copy the previous one when there is one ([onCopyPreviousClick] not null). */
@Composable
private fun EmptyDay(
    onStartWorkoutClick: () -> Unit,
    onCopyPreviousClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(Spacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.Lg))
        Button(onClick = onStartWorkoutClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(R.string.home_start_workout))
        }
        if (onCopyPreviousClick != null) {
            Spacer(Modifier.height(Spacing.Sm))
            OutlinedButton(onClick = onCopyPreviousClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.menu_copy_previous_workout))
            }
        }
    }
}

@Composable
private fun OverflowMenu(
    state: HomeUiState,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
    onCommentWorkoutClick: () -> Unit,
    transfer: HomeTransferActions,
    onCopySupersetClick: () -> Unit,
    onWorkoutTimesClick: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun Item(
        @StringRes label: Int,
        onClick: () -> Unit,
    ) = DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            expanded = false
            onClick()
        },
    )
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Item(R.string.menu_comment_workout, onCommentWorkoutClick)
            // The start and end of this day's workout, entered or corrected by hand (LOG-10).
            Item(R.string.menu_workout_times, onWorkoutTimesClick)
            // Copy, move and share (LOG-08): move and share need sets on this day, copy previous an earlier workout.
            Item(R.string.menu_copy_workout, transfer.onCopyWorkoutClick)
            if (state.transfer.hasPrevious) Item(R.string.menu_copy_previous_workout, transfer.onCopyPreviousClick)
            // Supersets of earlier workouts (LOG-11); the list says when there are none.
            Item(R.string.home_menu_copy_superset, onCopySupersetClick)
            if (state.hasSets) {
                Item(R.string.menu_move_workout, transfer.onMoveWorkoutClick)
                Item(R.string.menu_share_workout, transfer.onShareWorkoutClick)
            }
            HorizontalDivider()
            for (item in HomeMenuItem.entries) {
                DropdownMenuItem(
                    text = { Text(stringResource(item.label)) },
                    onClick = {
                        expanded = false
                        onMenuItemClick(item)
                    },
                )
            }
            HorizontalDivider()
            // Stays open so the choice can be cycled and seen; replaced by the settings screen later.
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_theme, stringResource(state.themeMode.label()))) },
                onClick = onThemeClick,
            )
        }
    }
}

@StringRes
private fun ThemeMode.label(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@PreviewLightDark
@Composable
private fun HomeScreenPreview() {
    val date = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        HomeScreen(
            state =
                HomeUiState(
                    date = LocalDate.of(2026, 12, 2),
                    relativeDay = RelativeDay.TODAY,
                    isLoading = false,
                    workoutComment = "Short on time, skipped the accessories.",
                    exercises =
                        listOf(
                            HomeExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                categoryName = "Chest",
                                categoryColor = 0xFFD32F2F.toInt(),
                                sets =
                                    listOf(
                                        NumberedSet(
                                            1,
                                            WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 80.0, reps = 8),
                                        ),
                                        NumberedSet(
                                            2,
                                            WorkoutSet(id = 2, exerciseId = 1, date = date, weightKg = 82.5, reps = 6),
                                        ),
                                    ),
                            ),
                        ),
                ),
            onPreviousDayClick = {},
            onNextDayClick = {},
            onTodayClick = {},
            onCalendarClick = {},
            onAddExerciseClick = {},
            onExerciseClick = {},
            onMenuItemClick = {},
            onThemeClick = {},
        )
    }
}
