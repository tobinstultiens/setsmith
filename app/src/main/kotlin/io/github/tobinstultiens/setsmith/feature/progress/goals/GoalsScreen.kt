package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalCurrent
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalSource
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate

/**
 * The exercise goals (PRG-07): a dense list of every goal with its exercise, type, current value → target, percentage
 * and state, in the user's order. Add one from the top bar (the exercise picker opens first), tap one to see what is
 * behind its current value, change or delete it from its menu, and drag it by its handle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(
    state: GoalsUiState,
    actions: GoalsActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.goals_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = actions.onAdd) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.goals_add))
                    }
                },
            )
        },
    ) { padding ->
        if (!state.isLoading) GoalList(state.rows, actions, Modifier.padding(padding))
    }
    GoalDialogs(state, actions)
}

/** The goals tab of an exercise's progress screen: its goals only, without reordering, and how to add one when empty. */
@Composable
fun GoalsTab(
    state: GoalsUiState,
    actions: GoalsActions,
    modifier: Modifier = Modifier,
) {
    if (!state.isLoading) {
        if (state.rows.isEmpty()) {
            Column(
                modifier = modifier.fillMaxSize().padding(Spacing.Lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.goals_tab_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrimaryActionRow(first = PrimaryAction(stringResource(R.string.goals_add), actions.onAdd))
            }
        } else {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(state.rows, key = { it.id }) { row ->
                    GoalItem(
                        row,
                        state.rows.indexOf(row),
                        state.rows.size,
                        actions,
                        reorder = null,
                        showExercise = false,
                    )
                }
            }
        }
    }
    GoalDialogs(state, actions)
}

@Composable
private fun GoalDialogs(
    state: GoalsUiState,
    actions: GoalsActions,
) {
    state.form?.let { GoalFormDialog(it, actions.form) }
    state.panel?.let { GoalPanelDialog(it, actions.onGoToDay, actions.onDismissPanel) }
    state.deleting?.let { DeleteGoalConfirmation(it, actions) }
}

@Composable
private fun GoalList(
    rows: List<GoalRow>,
    actions: GoalsActions,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val storedIds = rows.map { it.id }
    val reorder = rememberDragReorderState(listState, storedIds, actions.onReorder)
    val rowsById = rows.associateBy { it.id }
    val shown = reorder.shownIds(storedIds).mapNotNull { rowsById[it] }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        if (shown.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = stringResource(R.string.goals_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            }
        }
        items(shown, key = { it.id }) { row ->
            GoalItem(
                row = row,
                index = shown.indexOf(row),
                count = shown.size,
                actions = actions,
                reorder = reorder,
                modifier = Modifier.reorderableItem(reorder, row.id),
            )
        }
    }
}

@Composable
private fun DeleteGoalConfirmation(
    row: GoalRow,
    actions: GoalsActions,
) {
    ConfirmationDialog(
        title = stringResource(R.string.goal_delete_title),
        message = stringResource(R.string.goal_delete_message, stringResource(row.type.label()), row.exerciseName),
        confirmLabel = stringResource(R.string.goal_delete_confirm),
        dismissLabel = stringResource(R.string.action_cancel),
        onConfirm = actions.onConfirmDelete,
        onDismiss = actions.onDismissDelete,
    )
}

internal val previewGoalsActions =
    GoalsActions({}, {}, {}, {}, {}, {}, { _, _ -> }, GoalFormActions.None, {}, {}, {}, {})

private val PREVIEW_DAY: LocalDate = LocalDate.parse("2026-11-02")

internal fun previewRow(
    id: Long,
    type: GoalType,
    current: Double?,
    target: Double,
    state: GoalState,
): GoalRow {
    val set = WorkoutSet(id = id, exerciseId = 1, date = PREVIEW_DAY, weightKg = 90.0, reps = 4)
    return GoalRow(
        id = id,
        exerciseName = "Bench press",
        exerciseType = ExerciseType.WEIGHT_AND_REPS,
        type = type,
        start = null,
        end = null,
        weightUnit = UnitSystem.METRIC,
        distanceUnit = DistanceUnit.KILOMETRES,
        current = current?.let { GoalCurrent(it, GoalSource.OneSet(set)) },
        progress = GoalRules.progress(current, target, null, null, set.date).copy(state = state),
    )
}

@PreviewLightDark
@Composable
private fun GoalsScreenPreview() {
    SetsmithTheme {
        GoalsScreen(
            state =
                GoalsUiState(
                    isLoading = false,
                    rows =
                        listOf(
                            previewRow(1, GoalType.ESTIMATED_ONE_REP_MAX, 98.19, 110.0, GoalState.IN_PROGRESS),
                            previewRow(2, GoalType.MAX_WEIGHT, 90.0, 90.0, GoalState.REACHED),
                            previewRow(3, GoalType.WORKOUT_VOLUME, null, 2000.0, GoalState.NOT_STARTED),
                            previewRow(4, GoalType.WORKOUT_REPS, 50.0, 60.0, GoalState.ENDED),
                        ),
                ),
            actions = previewGoalsActions,
        )
    }
}

@PreviewLightDark
@Composable
private fun GoalsScreenEmptyPreview() {
    SetsmithTheme { GoalsScreen(state = GoalsUiState(isLoading = false), actions = previewGoalsActions) }
}
