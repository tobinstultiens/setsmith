package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The copy screen (LOG-08): the source day's exercises and sets in the day's order, each with a check box, all
 * ticked at first. Tapping a set changes its values for the copy only; "Copy" at the bottom adds the ticked sets to
 * the target day.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CopyWorkoutScreen(
    state: CopyWorkoutUiState,
    actions: CopyWorkoutActions,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val snackbar = rememberCopyMessages(state, actions.onMessageShown)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.copy_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        bottomBar = { if (!state.isSourceEmpty) CopyBar(state, actions.onCopyClick) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Text(
                text = stringResource(R.string.copy_from_to, day(state.source, locale), day(state.target, locale)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            )
            CopyBody(state, actions, locale)
        }
    }
    state.editor?.let { CopySetEditorDialog(it, actions.editor) }
}

/** Shows each [CopyWorkoutUiState.message] once in a snackbar of the returned host, then calls [onShown]. */
@Composable
private fun rememberCopyMessages(
    state: CopyWorkoutUiState,
    onShown: () -> Unit,
): SnackbarHostState {
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(state.message) {
        val text =
            when (state.message) {
                null -> {
                    return@LaunchedEffect
                }

                CopyMessage.SOURCE_CHANGED -> {
                    resources.getString(
                        R.string.copy_source_changed,
                        day(state.source, locale),
                    )
                }

                CopyMessage.INVALID -> {
                    resources.getString(R.string.copy_invalid)
                }
            }
        snackbar.showSnackbar(text)
        currentOnShown()
    }
    return snackbar
}

/** "Copy N sets", at the bottom. */
@Composable
private fun CopyBar(
    state: CopyWorkoutUiState,
    onCopyClick: () -> Unit,
) {
    Surface(tonalElevation = Spacing.Xs) {
        Button(
            onClick = onCopyClick,
            enabled = state.canCopy,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(Spacing.Lg)
                    .heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(pluralStringResource(R.plurals.copy_action, state.tickedCount, state.tickedCount))
        }
    }
}

/** The source day's sets to tick, or what says it has none. */
@Composable
private fun CopyBody(
    state: CopyWorkoutUiState,
    actions: CopyWorkoutActions,
    locale: Locale,
) {
    if (state.isLoading) return

    when {
        state.isSourceEmpty -> {
            Text(
                text = stringResource(R.string.copy_source_empty, day(state.source, locale)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.Lg),
            )
        }

        else -> {
            CopyList(state, actions, locale)
        }
    }
}

@Composable
private fun CopyList(
    state: CopyWorkoutUiState,
    actions: CopyWorkoutActions,
    locale: Locale,
) {
    val labels = unitLabels()
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                text = stringResource(R.string.copy_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg).padding(bottom = Spacing.Sm),
            )
            HorizontalDivider()
        }
        for (exercise in state.exercises) {
            item(key = "exercise-${exercise.exerciseId}") { ExerciseHeader(exercise, actions) }
            val formatter = SetFormatter(exercise.weightUnits, locale, labels)
            items(exercise.sets, key = { "set-${it.logged.id}" }) { set ->
                CopySetRow(set, formatter.format(set.shown, exercise.type), actions)
            }
        }
    }
}

/** The exercise's name with a check box that ticks or unticks all its sets; partly ticked shows as such. */
@Composable
private fun ExerciseHeader(
    exercise: CopyExerciseUi,
    actions: CopyWorkoutActions,
) {
    val state =
        when {
            exercise.isAllTicked -> ToggleableState.On
            exercise.isNoneTicked -> ToggleableState.Off
            else -> ToggleableState.Indeterminate
        }
    val description = stringResource(R.string.copy_tick_exercise, exercise.name)
    SectionHeader(
        title = exercise.name,
        modifier =
            Modifier
                .triStateToggleable(
                    state = state,
                    role = Role.Checkbox,
                    onClick = { actions.onExerciseTickToggle(exercise.exerciseId) },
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

/** A set as its copy will be, with a check box; tapping the row opens the editor. */
@Composable
private fun CopySetRow(
    set: CopySetUi,
    summary: String,
    actions: CopyWorkoutActions,
) {
    val tickDescription = stringResource(R.string.copy_tick_set, set.number)
    SetRow(
        number = set.number,
        summary = summary,
        onClick = { actions.onSetClick(set.logged.id) },
        comment = if (set.isChanged) stringResource(R.string.copy_set_changed) else null,
        trailing = {
            Checkbox(
                checked = set.isTicked,
                onCheckedChange = { actions.onSetTickChange(set.logged.id, it) },
                modifier = Modifier.padding(end = Spacing.Sm).semantics { contentDescription = tickDescription },
            )
        },
    )
}

private fun day(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

@PreviewLightDark
@Composable
private fun CopyWorkoutScreenPreview() {
    val day = LocalDate.of(2026, 11, 30)

    fun set(
        id: Long,
        weightKg: Double,
    ) = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5)
    SetsmithTheme {
        CopyWorkoutScreen(
            state =
                CopyWorkoutUiState(
                    source = day,
                    target = day.plusDays(2),
                    isLoading = false,
                    exercises =
                        listOf(
                            CopyExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        CopySetUi(1, set(1, 100.0), SetValues(weightKg = 97.5, reps = 5), true, true),
                                        CopySetUi(
                                            2,
                                            set(2, 102.5),
                                            SetValues(weightKg = 102.5, reps = 5),
                                            false,
                                            false,
                                        ),
                                    ),
                            ),
                            CopyExerciseUi(
                                exerciseId = 2,
                                name = "Running",
                                type = ExerciseType.DISTANCE_AND_TIME,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        CopySetUi(
                                            1,
                                            set(3, 0.0),
                                            SetValues(
                                                distanceMetres = 5000.0,
                                                distanceUnit = DistanceUnit.KILOMETRES,
                                                durationSeconds = 1500,
                                            ),
                                            isTicked = true,
                                            isChanged = false,
                                        ),
                                    ),
                            ),
                        ),
                ),
            actions = CopyWorkoutActions(),
        )
    }
}
