package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.dragAfterLongPress
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership

/** The test tag of the row (the item that is pressed and held to move it) of the routine exercise [id]. */
internal fun exerciseRowTag(id: Long) = "routine-exercise-$id"

/** The test tag of the menu button of the routine exercise [id] in edit mode. */
internal fun exerciseMenuTag(id: Long) = "routine-exercise-menu-$id"

/** Where an exercise is among the [count] of its day, whether it can move to another day, and the day's place. */
internal data class ExercisePosition(
    val index: Int,
    val count: Int,
    val canMove: Boolean,
    val place: DayPlace,
)

/**
 * An exercise of a day: category dot, name and the set count at the end ("3 sets", "No sets yet"). Outside edit mode a
 * tap opens the exercise for the selected day. In edit mode a tap opens its predefined sets, pressing and holding
 * moves it within the day, and a menu holds "Move to another day", "Superset" and "Remove"; while exercises are being
 * selected for a superset a tap selects. The superset is shown by a bar in its colour and said by TalkBack.
 */
@Composable
internal fun ExerciseRowItem(
    row: DayExerciseRow,
    dayId: Long,
    position: ExercisePosition,
    reorder: DragReorderState,
    actions: ExerciseActions,
    modifier: Modifier,
) {
    val place = position.place
    val colors = MaterialTheme.colorScheme
    val selecting = place.selection != null
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(if (row.isSelected) colors.primaryContainer else colors.surface)
                .supersetBar(row.superset?.color)
                .let { if (row.superset != null) it.testTag(supersetBarTag(row.id)) else it },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseItem(row, dayId, position, reorder, actions, Modifier.weight(1f))
        if (place.isEditing && !selecting) ExerciseMenu(row, position.canMove, actions)
    }
}

/** The item itself: dot, name and set count, which is tapped, pressed and held, and read by TalkBack as one. */
@Composable
private fun ExerciseItem(
    row: DayExerciseRow,
    dayId: Long,
    position: ExercisePosition,
    reorder: DragReorderState,
    actions: ExerciseActions,
    modifier: Modifier,
) {
    val place = position.place
    val moveUp = stringResource(R.string.routine_exercise_move_up, row.name)
    val moveDown = stringResource(R.string.routine_exercise_move_down, row.name)
    val membership = supersetMembership(row.superset)
    val selecting = place.selection != null
    val onClick: () -> Unit =
        when {
            selecting -> ({ actions.onToggleSelected(row.id) })
            place.isEditing -> ({ actions.onSetsClick(row.id) })
            else -> ({ actions.onExerciseClick(row) })
        }
    val clickLabel = if (place.isEditing && !selecting) stringResource(R.string.routine_exercise_sets_open) else null
    val editing =
        if (place.isEditing) {
            Modifier
                .dragAfterLongPress(reorder, row.id)
        } else {
            Modifier
        }
    Row(
        modifier =
            modifier
                .heightIn(min = EXERCISE_ROW_HEIGHT)
                .testTag(exerciseRowTag(row.id))
                .then(editing)
                .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                .semantics(mergeDescendants = true) {
                    selected = row.isSelected
                    if (membership != null) stateDescription = membership
                }.then(
                    if (place.isEditing) {
                        Modifier.moveActions(moveUp, moveDown, position.index, position.count) { by ->
                            actions.onMove(dayId, row.id, by)
                        }
                    } else {
                        Modifier
                    },
                ).padding(start = Spacing.Lg, end = if (place.isEditing) Spacing.Xs else Spacing.Lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        CategoryMarker(color = Color(row.categoryColor))
        Text(
            row.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            setCountText(row.setCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun setCountText(count: Int): String =
    if (count > 0) {
        pluralStringResource(R.plurals.routine_exercise_sets, count, count)
    } else {
        stringResource(R.string.routine_exercise_no_sets)
    }

@Composable
private fun ExerciseMenu(
    row: DayExerciseRow,
    canMove: Boolean,
    actions: ExerciseActions,
) {
    val items =
        listOfNotNull(
            (stringResource(R.string.routine_exercise_move) to { actions.onMoveClick(row.id) }).takeIf { canMove },
            stringResource(R.string.routine_exercise_superset) to { actions.onSelectClick(row.id) },
            stringResource(R.string.routine_exercise_remove) to { actions.onRemove(row.id) },
        )
    Row(modifier = Modifier.height(EXERCISE_ROW_HEIGHT).testTag(exerciseMenuTag(row.id))) {
        OverflowMenu(stringResource(R.string.routine_exercise_options, row.name), items)
    }
}

/** An exercise row: 44 to 48 dp in the mock-up; 48 dp as every tappable row is. */
internal val EXERCISE_ROW_HEIGHT = Spacing.MinTouchTarget
