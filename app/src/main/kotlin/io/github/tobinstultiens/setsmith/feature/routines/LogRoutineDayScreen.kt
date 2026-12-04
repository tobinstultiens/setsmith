package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The test tag of the row of the set [setIndex] of the exercise at [exerciseIndex] in the review. */
internal fun logSetTag(
    exerciseIndex: Int,
    setIndex: Int,
) = "routine-log-set-$exerciseIndex-$setIndex"

/**
 * The review "Log all" opens (RTN-03): the title names the day the sets are logged to, then the routine day's
 * exercises in order with their sets, each with a check box, all ticked at first; a set lacking a value is
 * highlighted. Tapping a set changes its values for this log only; "Log N sets" at the bottom adds the ticked sets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogRoutineDayScreen(
    state: LogRoutineDayUiState,
    actions: LogRoutineDayActions,
) {
    val locale = LocalLocale.current.platformLocale
    val snackbar = rememberNothingLoggedMessage(state.nothingLogged, actions.onNothingLoggedShown)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.routine_log_title, dayLabel(state.date, locale))) },
                navigationIcon = { BackButton(actions.onBack) },
            )
        },
        bottomBar = { if (state.exercises.isNotEmpty()) LogBar(state, actions.onSave) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            when {
                state.isLoading -> {
                    Unit
                }

                state.exercises.isEmpty() -> {
                    EmptyMessage(stringResource(R.string.routine_log_empty))
                }

                else -> {
                    LogList(state, actions, locale)
                }
            }
        }
    }
    state.editor?.let { LogSetEditorDialog(it, actions) }
}

@Composable
private fun rememberNothingLoggedMessage(
    nothingLogged: Boolean,
    onShown: () -> Unit,
): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(nothingLogged) {
        if (!nothingLogged) return@LaunchedEffect
        snackbar.showSnackbar(resources.getString(R.string.routine_log_nothing))
        currentOnShown()
    }
    return snackbar
}

/** "Log N sets" at the bottom, with what blocks it while a ticked set lacks a value. */
@Composable
private fun LogBar(
    state: LogRoutineDayUiState,
    onSave: () -> Unit,
) {
    Surface(tonalElevation = Spacing.Xs) {
        Column(modifier = Modifier.fillMaxWidth().padding(Spacing.Lg)) {
            val problem =
                when {
                    state.saveFailed -> R.string.routine_log_failed
                    state.hasMissing -> R.string.routine_log_missing_hint
                    else -> null
                }
            if (problem != null) {
                Text(
                    text = stringResource(problem),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = Spacing.Sm),
                )
            }
            Button(
                onClick = onSave,
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
            ) {
                Text(pluralStringResource(R.plurals.routine_log_action, state.tickedCount, state.tickedCount))
            }
        }
    }
}

@Composable
private fun LogList(
    state: LogRoutineDayUiState,
    actions: LogRoutineDayActions,
    locale: Locale,
) {
    val labels = unitLabels()
    val blank = stringResource(R.string.predefined_set_blank)
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                text = stringResource(R.string.routine_log_header, state.dayName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            )
            HorizontalDivider()
        }
        for (exercise in state.exercises) {
            val superset = exercise.superset
            if (superset != null && superset.exerciseIds.firstOrNull() == exercise.routineExerciseId) {
                item(key = "superset-${superset.id}") { SupersetHeader(superset) }
            }
            item(key = "exercise-${exercise.index}") { ExerciseHeader(exercise, actions) }
            val formatter = SetFormatter(exercise.weightUnits, locale, labels)
            items(exercise.sets, key = { "set-${exercise.index}-${it.index}" }) { set ->
                LogSetRow(exercise, set, formatter.format(set.values, exercise.type, blank), actions)
            }
        }
    }
}

/** The exercise's name with a check box that ticks or unticks all its sets; partly ticked shows as such. */
@Composable
private fun ExerciseHeader(
    exercise: LogExerciseUi,
    actions: LogRoutineDayActions,
) {
    val bar = Modifier.fillMaxWidth().supersetBar(exercise.superset?.color)
    if (exercise.sets.isEmpty()) {
        Column(modifier = bar) {
            SectionHeader(title = exercise.name)
            Text(
                text = stringResource(R.string.routine_log_no_sets),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg).padding(bottom = Spacing.Sm),
            )
        }
        return
    }
    val state =
        when {
            exercise.isAllTicked -> ToggleableState.On
            exercise.isNoneTicked -> ToggleableState.Off
            else -> ToggleableState.Indeterminate
        }
    val description = stringResource(R.string.routine_log_tick_exercise, exercise.name)
    SectionHeader(
        title = exercise.name,
        modifier =
            bar
                .triStateToggleable(
                    state = state,
                    role = Role.Checkbox,
                    onClick = { actions.onExerciseTickChange(exercise.index, state != ToggleableState.On) },
                ).semantics { contentDescription = description },
        // The same 48 dp box and end padding as the sets' check boxes, so they line up.
        action = {
            Box(
                modifier = Modifier.padding(end = Spacing.Sm).size(Spacing.MinTouchTarget),
                contentAlignment = Alignment.Center,
            ) {
                TriStateCheckbox(state = state, onClick = null)
            }
        },
    )
}

/** A set as it will be logged, with a check box; tapping the row opens the editor. A missing value is highlighted. */
@Composable
private fun LogSetRow(
    exercise: LogExerciseUi,
    set: LogSetUi,
    summary: String,
    actions: LogRoutineDayActions,
) {
    val tickDescription = stringResource(R.string.routine_log_tick_set, set.number)
    SetRow(
        number = set.number,
        summary = summary,
        onClick = { actions.onSetClick(exercise.index, set.index) },
        modifier =
            Modifier
                .supersetBar(exercise.superset?.color)
                .testTag(logSetTag(exercise.index, set.index)),
        comment = if (set.isMissing) stringResource(R.string.routine_log_missing) else null,
        isError = set.isMissing,
        trailing = {
            Checkbox(
                checked = set.isTicked,
                onCheckedChange = { actions.onSetTickChange(exercise.index, set.index, it) },
                modifier = Modifier.padding(end = Spacing.Sm).semantics { contentDescription = tickDescription },
            )
        },
    )
}

/** Changes the values of one set of the review with the same fields as the predefined sets editor. */
@Composable
private fun LogSetEditorDialog(
    editor: LogSetEditorUi,
    actions: LogRoutineDayActions,
) {
    AlertDialog(
        onDismissRequest = actions.onEditorDismiss,
        title = { Text(stringResource(R.string.routine_log_edit_title, editor.number, editor.exerciseName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                SetEntryFields(editor.type, editor.entry, editor.weightUnits, editor.weightIncrement, actions.editor)
                if (editor.isMissing) {
                    Text(
                        text = stringResource(R.string.routine_log_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onEditorDone) { Text(stringResource(R.string.routine_log_edit_done)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onEditorDismiss) { Text(stringResource(R.string.routine_cancel)) }
        },
    )
}

internal fun dayLabel(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

@PreviewLightDark
@Composable
private fun LogRoutineDayScreenPreview() {
    val pair = SupersetLabel(1, "Arms", 0xFF7B1FA2.toInt(), listOf(2, 3))
    SetsmithTheme {
        LogRoutineDayScreen(
            state =
                LogRoutineDayUiState(
                    isLoading = false,
                    date = LocalDate.of(2026, 11, 30),
                    dayName = "Upper",
                    exercises =
                        listOf(
                            LogExerciseUi(
                                index = 0,
                                routineExerciseId = 1,
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        LogSetUi(0, PredefinedSetValues(100.0, 5), isTicked = true, isMissing = false),
                                        LogSetUi(1, PredefinedSetValues(), isTicked = true, isMissing = true),
                                    ),
                            ),
                            LogExerciseUi(
                                index = 1,
                                routineExerciseId = 2,
                                exerciseId = 2,
                                name = "Barbell Curl",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.IMPERIAL,
                                sets = listOf(LogSetUi(0, PredefinedSetValues(20.0, 10), false, false)),
                                superset = pair,
                            ),
                        ),
                    tickedCount = 2,
                    hasMissing = true,
                ),
            actions = LogRoutineDayActions(),
        )
    }
}
