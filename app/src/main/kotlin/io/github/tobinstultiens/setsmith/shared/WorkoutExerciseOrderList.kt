package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tag of the drag handle of the exercise [exerciseId] in a [WorkoutExerciseOrderList]. */
fun workoutExerciseDragHandleTag(exerciseId: Long) = "workout-exercise-drag-$exerciseId"

/**
 * The exercises of one day's workout in their order, to be reordered by dragging each by its handle (LOG-07); the
 * training screen's "Exercises" panel and the home screen's "Reorder" both show it. A drop hands the new order of
 * the movable exercises to [onReorder] once; TalkBack users get "Move up" and "Move down" on each row, which call
 * [onMove] with -1 or 1. With [onClick] a tap on a row calls it (the panel switches to that exercise).
 */
@Composable
fun WorkoutExerciseOrderList(
    exercises: List<WorkoutExerciseOrderItem>,
    onReorder: (exerciseIds: List<Long>) -> Unit,
    onMove: (exerciseId: Long, by: Int) -> Unit,
    modifier: Modifier = Modifier,
    onClick: ((exerciseId: Long) -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    val storedIds = exercises.filter { it.canMove }.map { it.exerciseId }
    val drag = rememberDragReorderState(listState, storedIds, onReorder)
    val byId = exercises.associateBy { it.exerciseId }
    val shown = drag.shownIds(storedIds).mapNotNull(byId::get) + exercises.filterNot { it.canMove }
    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(shown, key = { _, item -> item.exerciseId }) { index, item ->
            val moveUp = stringResource(R.string.workout_exercise_move_up, item.name)
            val moveDown = stringResource(R.string.workout_exercise_move_down, item.name)
            val colors = MaterialTheme.colorScheme
            Column(modifier = Modifier.reorderableItem(drag, item.exerciseId)) {
                // The row has a background so the dragged row hides the ones it passes.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(if (item.isCurrent) colors.primaryContainer else colors.surface),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrderRowContent(
                        item = item,
                        onClick = onClick,
                        modifier =
                            Modifier.weight(1f).let {
                                if (item.canMove) {
                                    it.moveActions(moveUp, moveDown, index, storedIds.size) { by ->
                                        onMove(item.exerciseId, by)
                                    }
                                } else {
                                    it
                                }
                            },
                    )
                    if (item.canMove && storedIds.size > 1) {
                        DragHandle(
                            drag,
                            item.exerciseId,
                            modifier = Modifier.testTag(workoutExerciseDragHandleTag(item.exerciseId)),
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
    }
}

/** Name and progress of a row, read by TalkBack as one item (with the moves as its actions, added by the caller). */
@Composable
private fun OrderRowContent(
    item: WorkoutExerciseOrderItem,
    onClick: ((Long) -> Unit)?,
    modifier: Modifier,
) {
    val currentDescription = stringResource(R.string.workout_exercise_current)
    Row(
        modifier =
            Modifier
                .let { if (onClick != null) it.clickable(role = Role.Button) { onClick(item.exerciseId) } else it }
                .heightIn(min = Spacing.MinTouchTarget)
                .semantics(mergeDescendants = true) {
                    selected = item.isCurrent
                    if (item.isCurrent) stateDescription = currentDescription
                }.then(modifier)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Text(text = item.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        item.progress?.let { ProgressCount(it) }
    }
}

@PreviewLightDark
@Composable
private fun WorkoutExerciseOrderListPreview() {
    SetsmithTheme {
        Surface {
            WorkoutExerciseOrderList(
                exercises =
                    listOf(
                        WorkoutExerciseOrderItem(1, "Barbell Squat", CompletionProgress(3, 3)),
                        WorkoutExerciseOrderItem(2, "Barbell Bench Press", CompletionProgress(1, 3), isCurrent = true),
                        WorkoutExerciseOrderItem(3, "Barbell Row", CompletionProgress(0, 2)),
                    ),
                onReorder = {},
                onMove = { _, _ -> },
                onClick = {},
            )
        }
    }
}
