package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.WorkoutExerciseOrderItem
import io.github.tobinstultiens.setsmith.shared.WorkoutExerciseOrderList

/** The top bar in selection mode: close, how many are selected, and below it the actions. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SelectionTopBar(
    selection: HomeSelectionUi,
    actions: HomeSelectionActions,
) {
    Column {
        TopAppBar(
            title = { Text(pluralStringResource(R.plurals.home_selection_title, selection.count, selection.count)) },
            navigationIcon = {
                IconButton(onClick = actions.onClose) {
                    Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.home_selection_close))
                }
            },
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            SelectionAction(R.string.home_selection_reorder, onClick = actions.onReorderClick)
            SelectionAction(
                R.string.home_selection_replace,
                enabled = selection.canReplace,
                onClick = { selection.exerciseIds.singleOrNull()?.let(actions.onReplaceClick) },
            )
            SelectionAction(R.string.home_selection_delete, onClick = actions.onDeleteClick)
            // Supersets (LOG-11): what the button does follows SupersetRules.selection, stated below it.
            SelectionAction(
                label =
                    if (selection.supersetAction is SupersetSelection.AddTo) {
                        R.string.home_selection_add_to_superset
                    } else {
                        R.string.home_selection_superset
                    },
                enabled = selection.supersetAction != SupersetSelection.None,
                onClick = actions.onSupersetClick,
            )
        }
        Text(
            text = stringResource(R.string.home_selection_superset_rule),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        )
        HorizontalDivider()
    }
}

@Composable
private fun SelectionAction(
    label: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
        Text(stringResource(label))
    }
}

/**
 * "Reorder": the day's exercises in a sheet, dragged into a new order with the same list as the training screen's
 * "Exercises" panel; the selected ones are marked. Each drop is stored at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReorderSheet(
    state: HomeUiState,
    actions: HomeSelectionActions,
) {
    ModalBottomSheet(onDismissRequest = actions.onReorderDone) {
        SectionHeader(stringResource(R.string.home_reorder_title))
        WorkoutExerciseOrderList(
            exercises =
                state.exercises.map {
                    WorkoutExerciseOrderItem(
                        exerciseId = it.exerciseId,
                        name = it.name,
                        count = SetCount.CompletedOfTotal(it.progress).takeIf { state.showProgress },
                        isCurrent = it.isSelected,
                        superset = it.superset,
                    )
                },
            onReorder = actions.onExercisesReorder,
            onMove = actions.onExerciseMove,
            onMoveSuperset = actions.onSupersetMove,
            modifier = Modifier.weight(1f, fill = false),
        )
        TextButton(
            onClick = actions.onReorderDone,
            modifier = Modifier.padding(Spacing.Sm).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.home_reorder_done))
        }
    }
}

/**
 * The question whether to delete the selected exercises from this day, stating how many exercises and sets that
 * removes and that their comments go with them. When the day changed since the counts were taken, nothing was
 * deleted and the question says so with the new counts.
 */
@Composable
internal fun DeleteExercisesDialog(
    deletion: HomeDeletionUi,
    actions: HomeSelectionActions,
) {
    val removal = deletion.removal
    val exercises = pluralStringResource(R.plurals.home_delete_exercises, removal.exerciseCount, removal.exerciseCount)
    val sets = pluralStringResource(R.plurals.home_delete_sets, removal.setCount, removal.setCount)
    val message =
        buildString {
            if (deletion.hasChanged) append(stringResource(R.string.home_delete_changed)).append("\n\n")
            append(stringResource(R.string.home_delete_message, exercises, sets))
            if (removal.commentCount > 0) {
                append(' ')
                append(pluralStringResource(R.plurals.home_delete_comments, removal.commentCount, removal.commentCount))
            }
        }
    ConfirmationDialog(
        title = stringResource(R.string.home_delete_title),
        message = message,
        confirmLabel = stringResource(R.string.home_delete_confirm),
        dismissLabel = stringResource(R.string.action_cancel),
        onConfirm = actions.onDeleteConfirm,
        onDismiss = actions.onDeleteDismiss,
    )
}

@PreviewLightDark
@Composable
private fun SelectionTopBarPreview() {
    SetsmithTheme {
        SelectionTopBar(HomeSelectionUi(listOf(1, 2)), HomeSelectionActions())
    }
}

@PreviewLightDark
@Composable
private fun DeleteExercisesDialogPreview() {
    SetsmithTheme {
        DeleteExercisesDialog(HomeDeletionUi(WorkoutExerciseRemoval(2, 5, 1)), HomeSelectionActions())
    }
}
