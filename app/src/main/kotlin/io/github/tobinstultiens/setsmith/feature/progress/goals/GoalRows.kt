package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.ui.component.DragHandle
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

internal fun goalRowTag(id: Long) = "goal-row-$id"

internal fun goalDragHandleTag(id: Long) = "goal-drag-$id"

internal fun goalMenuTag(id: Long) = "goal-menu-$id"

/** "current → target" of [row] as shown, "–" without a current value. */
@Composable
internal fun currentToTarget(row: GoalRow): String {
    val formatter = goalValueFormatter()
    val measure = row.type.measure
    val current =
        row.progress.current?.let { formatter.format(it, measure, row.weightUnit, row.distanceUnit) }
            ?: stringResource(R.string.goal_no_value)
    val target = formatter.format(row.progress.target, measure, row.weightUnit, row.distanceUnit)
    return stringResource(R.string.goal_current_to_target, current, target)
}

/**
 * One goal in the list, dense: the exercise and the state on the first line, the goal type, current → target and the
 * percentage on the second, and a thin progress bar capped at 100 %. Tapping it opens what is behind the current
 * value; the menu changes or deletes it; on an exercise's own list ([showExercise] false) the first line is the goal type, since the exercise is the screen's; the handle drags it, and TalkBack offers "move up" and "move down" (without a [reorder] state, on an exercise's own list, neither).
 */
@Composable
internal fun GoalItem(
    row: GoalRow,
    index: Int,
    count: Int,
    actions: GoalsActions,
    reorder: DragReorderState?,
    modifier: Modifier = Modifier,
    showExercise: Boolean = true,
) {
    val typeName = stringResource(row.type.label())
    val moveUp = stringResource(R.string.goal_move_up, typeName, row.exerciseName)
    val moveDown = stringResource(R.string.goal_move_down, typeName, row.exerciseName)
    val percent = stringResource(R.string.goal_percent, row.progress.percent)
    // The row's own background, so a dragged row hides the rows it passes over.
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(role = Role.Button) { actions.onGoalClick(row.id) }
                    .let {
                        if (reorder !=
                            null
                        ) {
                            it.moveActions(moveUp, moveDown, index, count) { by -> actions.onMove(row.id, by) }
                        } else {
                            it
                        }
                    }.testTag(goalRowTag(row.id))
                    .padding(start = Spacing.Lg, top = Spacing.Sm, bottom = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showExercise) row.exerciseName else typeName,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(row.progress.state.label()),
                        style = MaterialTheme.typography.labelMedium,
                        color = row.progress.state.color(),
                        modifier = Modifier.padding(start = Spacing.Sm),
                    )
                }
                Text(
                    text =
                        if (showExercise) {
                            stringResource(R.string.goal_summary, typeName, currentToTarget(row), percent)
                        } else {
                            stringResource(R.string.goal_summary_short, currentToTarget(row), percent)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GoalProgressBar(row.progress)
            }
            GoalMenu(row, typeName, actions)
            // Dragging needs a finger; TalkBack users move rows with the custom actions above.
            if (reorder != null) DragHandle(reorder, row.id, Modifier.testTag(goalDragHandleTag(row.id)))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun GoalState.color(): Color =
    when (this) {
        GoalState.REACHED -> MaterialTheme.colorScheme.primary
        GoalState.ENDED -> MaterialTheme.colorScheme.error
        GoalState.NOT_STARTED, GoalState.IN_PROGRESS -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/** A thin bar of [GoalProgress.barFraction], announced as a percentage of the target. */
@Composable
private fun GoalProgressBar(progress: GoalProgress) {
    val description = stringResource(R.string.goal_progress_description, progress.percent)
    val fraction = progress.barFraction.toFloat()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(Spacing.Xs)
                .background(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                },
    ) {
        if (fraction > 0f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall),
            )
        }
    }
}

@Composable
private fun GoalMenu(
    row: GoalRow,
    typeName: String,
    actions: GoalsActions,
) {
    var open by rememberSaveable(row.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag(goalMenuTag(row.id))) {
            Icon(
                SetsmithIcons.MoreVert,
                contentDescription = stringResource(R.string.goal_more, typeName, row.exerciseName),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.goal_change)) },
                onClick = {
                    open = false
                    actions.onChangeClick(row.id)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.goal_delete)) },
                onClick = {
                    open = false
                    actions.onDeleteClick(row.id)
                },
            )
        }
    }
}
