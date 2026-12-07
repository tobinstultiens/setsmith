package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import io.github.tobinstultiens.setsmith.shared.TickListActions
import io.github.tobinstultiens.setsmith.shared.TickListBottomBar
import io.github.tobinstultiens.setsmith.shared.TickSetUi
import io.github.tobinstultiens.setsmith.shared.WorkoutTickList
import io.github.tobinstultiens.setsmith.shared.withPlanned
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
        bottomBar = {
            if (!state.isSourceEmpty) {
                TickListBottomBar(
                    text =
                        withPlanned(
                            state.tickedCount,
                            pluralStringResource(R.plurals.copy_action, state.tickedCount, state.tickedCount),
                            state.tickedPlannedCount,
                            R.string.copy_action_planned_only,
                        ),
                    onClick = actions.onCopyClick,
                    enabled = state.canCopy,
                )
            }
        },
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
            CopyList(state, actions)
        }
    }
}

@Composable
private fun CopyList(
    state: CopyWorkoutUiState,
    actions: CopyWorkoutActions,
) {
    val resources = LocalResources.current
    val changed = stringResource(R.string.copy_set_changed)
    val exercises =
        remember(state.exercises, changed) {
            state.exercises.map { exercise ->
                TickExerciseUi(
                    exerciseId = exercise.exerciseId,
                    name = exercise.name,
                    type = exercise.type,
                    weightUnits = exercise.weightUnits,
                    sets =
                        exercise.sets.map { set ->
                            TickSetUi(
                                set.logged.id,
                                set.number,
                                set.shown,
                                set.isTicked,
                                changed.takeIf { set.isChanged },
                                isDrop = set.isDrop,
                            )
                        },
                )
            }
        }
    val tickActions =
        TickListActions(
            onSetTickChange = actions.onSetTickChange,
            onExerciseTickToggle = actions.onExerciseTickToggle,
            setDescription = { resources.getString(R.string.copy_tick_set, it) },
            exerciseDescription = { resources.getString(R.string.copy_tick_exercise, it) },
            onSetClick = actions.onSetClick,
        )
    WorkoutTickList(exercises, tickActions, showEffort = state.showEffort) {
        Text(
            text = stringResource(R.string.copy_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Lg).padding(bottom = Spacing.Sm),
        )
    }
}

private fun day(
    date: LocalDate,
    locale: Locale,
): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
