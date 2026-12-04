package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.recordHistoryLabel

/** The test tag of the drag handle of the set [id] on the Track tab. */
internal fun setDragHandleTag(id: Long) = "training-set-drag-$id"

/** "Sets" with, from two sets on, "Reorder" (or "Done" while reordering) at its end. */
@Composable
internal fun SetsHeader(
    canReorder: Boolean,
    isReordering: Boolean,
    onReorderClick: () -> Unit,
) {
    SectionHeader(
        title = stringResource(R.string.training_sets_header),
        action =
            if (canReorder) {
                {
                    TextButton(onClick = onReorderClick, modifier = Modifier.padding(end = Spacing.Sm)) {
                        Text(
                            stringResource(
                                if (isReordering) {
                                    R.string.training_sets_reorder_done
                                } else {
                                    R.string.training_sets_reorder
                                },
                            ),
                        )
                    }
                }
            } else {
                null
            },
    )
}

/**
 * One set on the Track tab, at [place] (index and count of the shown sets). While the sets are reordered
 * (LOG-07) a drag handle takes the place of the comment icon and the checkbox, and TalkBack offers "Move set N up"
 * and "Move set N down" on the row. The trophy of a record set of a weight-and-reps exercise is a button of its own
 * that calls [onRecordClick] with the set's rep count (not while reordering); the rest of the row selects the set.
 */
@Composable
internal fun TrackSetRow(
    numbered: NumberedSet,
    summary: String,
    place: Pair<Int, Int>,
    state: TrainingUiState,
    drag: DragReorderState,
    onSetClick: (Long) -> Unit,
    onCommentClick: (Long) -> Unit,
    onSetCompletedChange: (Long, Boolean) -> Unit,
    onSetMove: (setId: Long, by: Int) -> Unit,
    onRecordClick: (reps: Int) -> Unit,
) {
    val id = numbered.set.id
    val reordering = state.isReorderingSets
    val moveUp = stringResource(R.string.training_set_move_up, numbered.number)
    val moveDown = stringResource(R.string.training_set_move_down, numbered.number)
    // The trophy opens the record history of the set's rep count; only weight and reps exercises have one.
    val hasHistory = state.exerciseType == ExerciseType.WEIGHT_AND_REPS && !reordering
    SetRow(
        number = numbered.number,
        summary = summary,
        onClick = { onSetClick(id) },
        modifier = Modifier.reorderableItem(drag, id),
        comment = numbered.set.comment.ifEmpty { null },
        isPersonalRecord = state.showRecords && numbered.set.isPersonalRecord,
        isSelected = id == state.selectedSetId,
        onRecordClick = if (hasHistory) ({ onRecordClick(numbered.set.reps) }) else null,
        recordClickLabel = recordHistoryLabel(numbered.set.reps),
        onCommentClick = if (reordering) null else ({ onCommentClick(id) }),
        isCompleted = numbered.set.isCompleted,
        onCompletedChange =
            if (state.markSetsComplete && !reordering) {
                { checked -> onSetCompletedChange(id, checked) }
            } else {
                null
            },
        trailing =
            if (reordering) {
                { DragHandle(drag, id, modifier = Modifier.testTag(setDragHandleTag(id))) }
            } else {
                null
            },
        contentModifier =
            if (reordering) {
                Modifier.moveActions(moveUp, moveDown, place.first, place.second) { by -> onSetMove(id, by) }
            } else {
                Modifier
            },
    )
}
