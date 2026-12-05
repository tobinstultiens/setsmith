package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberDragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tag of the drag handle of the exercise [exerciseId] in a [WorkoutExerciseOrderList]. */
fun workoutExerciseDragHandleTag(exerciseId: Long) = "workout-exercise-drag-$exerciseId"

/** The test tag of the check mark of the current exercise [exerciseId] in a [WorkoutExerciseOrderList]. */
fun workoutExerciseCheckTag(exerciseId: Long) = "workout-exercise-check-$exerciseId"

/** The test tag of the drag handle of the whole superset [supersetId] in a [WorkoutExerciseOrderList]. */
fun supersetDragHandleTag(supersetId: Long) = "superset-drag-$supersetId"

/**
 * The callbacks of a [WorkoutExerciseOrderList]: [onReorder] gets the new order of the movable exercises once per
 * drop; [onMove] is TalkBack's "Move up" (-1) and "Move down" (1) of one exercise (a member of a superset moves only
 * within it, another exercise past a whole superset: `SupersetOrder.moveExercise`); [onMoveSuperset] moves the whole
 * superset of the member it is given past the block next to it (`SupersetOrder.moveGroup`). With [onClick] a tap on
 * a row calls it (the training screen's panel switches to that exercise).
 */
private class WorkoutExerciseOrderActions(
    val onReorder: (exerciseIds: List<Long>) -> Unit,
    val onMove: (exerciseId: Long, by: Int) -> Unit,
    val onMoveSuperset: (memberId: Long, by: Int) -> Unit = { _, _ -> },
    val onClick: ((exerciseId: Long) -> Unit)? = null,
)

/**
 * The exercises of one day's workout in their order, to be reordered by dragging (LOG-07); the training screen's
 * "Exercises" panel and the home screen's "Reorder" both show it.
 *
 * A superset (LOG-11) is shown as one block: its name above its members and the bar in its colour beside them. The
 * handle on the name row drags the whole block among the other exercises and blocks; the handle of a member drags it
 * only within its block (it stops at the block's edges). TalkBack users get the same moves as actions: "Move superset
 * up/down" on the name row, "Move up/down" on each row (within its block for a member). The stored order always keeps
 * members together, whatever is dropped (`SupersetOrder.reconcile`).
 */
@Composable
fun WorkoutExerciseOrderList(
    exercises: List<WorkoutExerciseOrderItem>,
    onReorder: (exerciseIds: List<Long>) -> Unit,
    onMove: (exerciseId: Long, by: Int) -> Unit,
    modifier: Modifier = Modifier,
    onClick: ((exerciseId: Long) -> Unit)? = null,
    onMoveSuperset: (memberId: Long, by: Int) -> Unit = { _, _ -> },
) {
    val actions = WorkoutExerciseOrderActions(onReorder, onMove, onMoveSuperset, onClick)
    val blocks = blocksOf(exercises.filter { it.canMove })
    val listState = rememberLazyListState()
    val storedKeys = blocks.map { it.key }
    val byKey = blocks.associateBy { it.key }
    val drag =
        rememberDragReorderState(listState, storedKeys) { keys -> onReorder(keys.flatMap { byKey[it]?.ids.orEmpty() }) }
    val shown = drag.shownIds(storedKeys).mapNotNull(byKey::get)
    LazyColumn(state = listState, modifier = modifier) {
        itemsIndexed(shown, key = { _, block -> block.key }) { index, block ->
            Column(modifier = Modifier.reorderableItem(drag, block.key)) {
                val superset = block.superset
                if (superset == null) {
                    SingleRow(block.items.single(), index, shown.size, drag, actions, canDrag = storedKeys.size > 1)
                } else {
                    SupersetBlock(superset, block, index, shown, drag, actions)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        items(exercises.filterNot { it.canMove }, key = { it.exerciseId }) { item ->
            Column {
                OrderRow(item, actions.onClick, Modifier)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

/** One item of the list: an exercise on its own, or the members of a superset. [key] is negative for a superset. */
private class OrderBlock(
    val items: List<WorkoutExerciseOrderItem>,
) {
    val superset: SupersetLabel? = items.first().superset
    val key: Long = superset?.let { -it.id } ?: items.first().exerciseId
    val ids: List<Long> = items.map { it.exerciseId }
}

/** [items] (in the day's order, members of a superset next to each other) cut into blocks. */
private fun blocksOf(items: List<WorkoutExerciseOrderItem>): List<OrderBlock> {
    val blocks = mutableListOf<MutableList<WorkoutExerciseOrderItem>>()
    for (item in items) {
        val last = blocks.lastOrNull()
        val sameSuperset = item.superset != null && last?.first()?.superset?.id == item.superset.id
        if (sameSuperset) last.add(item) else blocks.add(mutableListOf(item))
    }
    return blocks.map(::OrderBlock)
}

@Composable
private fun SingleRow(
    item: WorkoutExerciseOrderItem,
    index: Int,
    count: Int,
    drag: DragReorderState,
    actions: WorkoutExerciseOrderActions,
    canDrag: Boolean,
) {
    val moveUp = stringResource(R.string.workout_exercise_move_up, item.name)
    val moveDown = stringResource(R.string.workout_exercise_move_down, item.name)
    Row(
        modifier = Modifier.fillMaxWidth().rowBackground(item.isCurrent),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrderRow(
            item = item,
            onClick = actions.onClick,
            modifier =
                Modifier.weight(1f).moveActions(moveUp, moveDown, index, count) { by ->
                    actions.onMove(item.exerciseId, by)
                },
        )
        if (canDrag) {
            DragHandle(drag, item.exerciseId, Modifier.testTag(workoutExerciseDragHandleTag(item.exerciseId)))
        }
    }
}

@Composable
private fun SupersetBlock(
    superset: SupersetLabel,
    block: OrderBlock,
    index: Int,
    shown: List<OrderBlock>,
    drag: DragReorderState,
    actions: WorkoutExerciseOrderActions,
) {
    val moveUp = stringResource(R.string.superset_move_up, superset.name)
    val moveDown = stringResource(R.string.superset_move_down, superset.name)
    val memberIds = block.ids
    val members =
        rememberMemberDragState(memberIds) { order ->
            actions.onReorder(shown.flatMap { if (it.key == block.key) order else it.ids })
        }
    val byId = block.items.associateBy { it.exerciseId }
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        SupersetHeader(
            superset = superset,
            modifier =
                Modifier.moveActions(moveUp, moveDown, index, shown.size) { by ->
                    actions.onMoveSuperset(memberIds.first(), by)
                },
            trailing = {
                if (shown.size > 1) {
                    DragHandle(drag, block.key, Modifier.testTag(supersetDragHandleTag(superset.id)))
                }
            },
        )
        val shownMembers = members.shownIds(memberIds).mapNotNull(byId::get)
        shownMembers.forEachIndexed { memberIndex, item ->
            // Keyed: a row keeps its handle's gesture when the rows change places under the finger.
            key(item.exerciseId) { MemberRow(item, memberIndex, shownMembers.size, superset, members, actions) }
        }
    }
}

/** One member of a superset block: the bar, the row and its handle for dragging within the block. */
@Composable
private fun MemberRow(
    item: WorkoutExerciseOrderItem,
    memberIndex: Int,
    memberCount: Int,
    superset: SupersetLabel,
    members: MemberDragState,
    actions: WorkoutExerciseOrderActions,
) {
    val memberUp = stringResource(R.string.workout_exercise_move_up, item.name)
    val memberDown = stringResource(R.string.workout_exercise_move_down, item.name)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .draggableMember(members, item.exerciseId)
                .rowBackground(item.isCurrent)
                .supersetBar(superset.color)
                .testTag(supersetBarTag(item.exerciseId)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrderRow(
            item = item,
            onClick = actions.onClick,
            modifier =
                Modifier.weight(1f).moveActions(memberUp, memberDown, memberIndex, memberCount) { by ->
                    actions.onMove(item.exerciseId, by)
                },
        )
        MemberDragHandle(
            members,
            item.exerciseId,
            Modifier.testTag(workoutExerciseDragHandleTag(item.exerciseId)),
        )
    }
}

/** The row has a background so a dragged row hides the ones it passes. */
@Composable
private fun Modifier.rowBackground(isCurrent: Boolean): Modifier {
    val colors = MaterialTheme.colorScheme
    return background(if (isCurrent) colors.primaryContainer else colors.surface)
}

/** Check mark, name and set count of a row, read by TalkBack as one item (with the moves as its actions, added by the caller). */
@Composable
private fun OrderRow(
    item: WorkoutExerciseOrderItem,
    onClick: ((Long) -> Unit)?,
    modifier: Modifier,
) {
    val currentDescription = stringResource(R.string.workout_exercise_current)
    val membership = supersetMembership(item.superset)
    val state = listOfNotNull(currentDescription.takeIf { item.isCurrent }, membership).joinToString(", ")
    Row(
        modifier =
            Modifier
                .let { if (onClick != null) it.clickable(role = Role.Button) { onClick(item.exerciseId) } else it }
                .heightIn(min = Spacing.MinTouchTarget)
                .semantics(mergeDescendants = true) {
                    selected = item.isCurrent
                    if (state.isNotEmpty()) stateDescription = state
                }.then(modifier)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        // The check keeps its room on every row, so the names stay aligned.
        Box(Modifier.size(Spacing.Xl), contentAlignment = Alignment.Center) {
            if (item.isCurrent) {
                Icon(
                    SetsmithIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag(workoutExerciseCheckTag(item.exerciseId)),
                )
            }
        }
        Text(text = item.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        item.count?.let { SetCountText(it) }
    }
}

@PreviewLightDark
@Composable
private fun WorkoutExerciseOrderListPreview() {
    val arms = SupersetLabel(1, "Arms", CategoryRules.palette[4], listOf(2, 3))
    SetsmithTheme {
        Surface {
            WorkoutExerciseOrderList(
                exercises =
                    listOf(
                        WorkoutExerciseOrderItem(1, "Barbell Squat", count(3, 3)),
                        WorkoutExerciseOrderItem(2, "Barbell Curl", count(1, 3), true, superset = arms),
                        WorkoutExerciseOrderItem(3, "Triceps Pushdown", count(0, 2), superset = arms),
                        WorkoutExerciseOrderItem(4, "Barbell Row", SetCount.Total(2)),
                    ),
                onReorder = {},
                onMove = { _, _ -> },
                onClick = {},
            )
        }
    }
}

private fun count(
    completed: Int,
    total: Int,
) = SetCount.CompletedOfTotal(CompletionProgress(completed, total))
