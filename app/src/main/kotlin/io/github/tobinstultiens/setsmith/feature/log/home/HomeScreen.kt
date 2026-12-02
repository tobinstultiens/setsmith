package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

/** The home screen: the selected day in the top bar and below it its exercises with their sets, or an empty state. */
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
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = dayTitle(state, locale)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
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
                            themeMode = state.themeMode,
                            onMenuItemClick = onMenuItemClick,
                            onThemeClick = onThemeClick,
                            onCommentWorkoutClick = onCommentWorkoutClick,
                        )
                    },
                )
                DayNavigator(
                    dateText = dateText,
                    onPreviousDayClick = onPreviousDayClick,
                    onNextDayClick = onNextDayClick,
                    onTodayClick = onTodayClick,
                )
            }
        },
    ) { padding ->
        // Swiping left shows the next day and swiping right the previous one, like turning pages of a log.
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().swipeBetweenDays(onPreviousDayClick, onNextDayClick),
        ) {
            state.workoutComment?.let { WorkoutCommentRow(text = it, onClick = onCommentWorkoutClick) }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> Unit
                    state.isEmpty -> EmptyDay(onStartWorkoutClick = onAddExerciseClick)
                    else -> WorkoutList(state, locale, onExerciseClick)
                }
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

@Composable
private fun EmptyDay(onStartWorkoutClick: () -> Unit) {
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
    }
}

@Composable
private fun WorkoutList(
    state: HomeUiState,
    locale: Locale,
    onExerciseClick: (Long) -> Unit,
) {
    val labels =
        UnitLabels(
            kilograms = stringResource(R.string.unit_kilograms),
            pounds = stringResource(R.string.unit_pounds),
            metres = stringResource(R.string.unit_metres),
            kilometres = stringResource(R.string.unit_kilometres),
            miles = stringResource(R.string.unit_miles),
            feet = stringResource(R.string.unit_feet),
            reps = stringResource(R.string.unit_reps),
        )
    // Each exercise shows its weights in its own resolved unit.
    val formatters =
        remember(locale, labels) { UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) } }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        for (exercise in state.exercises) {
            item(key = "exercise-${exercise.exerciseId}") {
                ExerciseHeader(
                    exercise,
                    showProgress = state.showProgress,
                    onClick = { onExerciseClick(exercise.exerciseId) },
                )
            }
            items(exercise.sets, key = { "set-${exercise.exerciseId}-${it.set.id}" }) { numbered ->
                SetRow(
                    number = numbered.number,
                    summary = formatters.getValue(exercise.weightUnits).format(numbered.set, exercise.type),
                    onClick = { onExerciseClick(exercise.exerciseId) },
                    isPersonalRecord = numbered.set.isPersonalRecord,
                )
            }
        }
    }
}

@Composable
private fun ExerciseHeader(
    exercise: HomeExerciseUi,
    showProgress: Boolean,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Box {
            SectionHeader(title = exercise.name)
            if (showProgress) {
                ProgressCount(
                    progress = exercise.progress,
                    modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
                )
            }
        }
        if (exercise.categoryName != null || exercise.categoryColor != null) {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (exercise.categoryColor != null) CategoryMarker(color = Color(exercise.categoryColor))
                if (exercise.categoryName != null) {
                    Text(
                        text = exercise.categoryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverflowMenu(
    themeMode: ThemeMode,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
    onCommentWorkoutClick: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_comment_workout)) },
                onClick = {
                    expanded = false
                    onCommentWorkoutClick()
                },
            )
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
                text = { Text(stringResource(R.string.menu_theme, stringResource(themeMode.label()))) },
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
