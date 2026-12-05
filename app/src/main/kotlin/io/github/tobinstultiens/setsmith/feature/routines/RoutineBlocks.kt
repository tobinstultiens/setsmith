package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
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
import io.github.tobinstultiens.setsmith.core.ui.component.measuredItem
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.rememberColumnReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership

/** The test tag of the block of the day [id]. */
internal fun dayBlockTag(id: Long) = "routine-day-$id"

/** The test tag of the header (name) of the day [id], which is pressed and held to move the day. */
internal fun dayHeaderTag(id: Long) = "routine-day-header-$id"

/** The test tag of the "Log all" button of the day [id]. */
internal fun logAllTag(id: Long) = "routine-day-log-$id"

/** Where a day is in the routine: its place of [count] days, whether the routine is [isEditing] and any selection. */
internal data class DayPlace(
    val index: Int,
    val count: Int,
    val isEditing: Boolean,
    val selection: DaySelectionUi?,
)

/**
 * One day as a rounded block on the tinted page: the name with "Log all" (or, in edit mode, the day's menu), a rule,
 * then its exercises as 48 dp rows (category dot, name, set count at the end). In edit mode the day is moved by
 * pressing and holding its name, the exercises by pressing and holding them within the block, and "Add exercise" ends
 * the block.
 */
@Composable
internal fun DayBlockItem(
    day: DayBlock,
    place: DayPlace,
    reorder: DragReorderState,
    state: RoutineUiState,
    actions: RoutineActions,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Md).testTag(dayBlockTag(day.id)),
        shape = RoundedCornerShape(Spacing.BlockCorner),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = BLOCK_BOTTOM_PADDING)) {
            DayHeader(day, place, reorder, actions)
            HorizontalDivider(
                modifier = Modifier.padding(bottom = Spacing.Xs / 2),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            if (day.exercises.isEmpty()) {
                Text(
                    stringResource(R.string.routine_day_no_exercises_short),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .heightIn(min = Spacing.MinTouchTarget)
                            .padding(horizontal = Spacing.Lg)
                            .padding(top = Spacing.Sm),
                )
            }
            DayExercises(day, place, state, actions)
            if (place.isEditing && place.selection == null) AddExerciseRow(day.id, actions.days)
        }
    }
}

@Composable
private fun DayHeader(
    day: DayBlock,
    place: DayPlace,
    reorder: DragReorderState,
    actions: RoutineActions,
) {
    val moveUp = stringResource(R.string.routine_day_move_up, day.name)
    val moveDown = stringResource(R.string.routine_day_move_down, day.name)
    val title =
        Modifier
            .heightIn(min = Spacing.MinTouchTarget)
            .testTag(dayHeaderTag(day.id))
            .let {
                if (place.isEditing) {
                    it
                        .dragAfterLongPress(reorder, day.id)
                        .moveActions(moveUp, moveDown, place.index, place.count) { by ->
                            actions.days.onMoveDay(day.id, by)
                        }
                } else {
                    it
                }
            }
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = Spacing.Lg, end = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Row(modifier = title.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                day.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (place.isEditing) {
            DayMenu(day, actions.days)
        } else {
            LogAllButton(
                onClick = { actions.days.onLogAll(day.id) },
                enabled = day.exercises.isNotEmpty(),
                modifier = Modifier.testTag(logAllTag(day.id)),
            )
        }
    }
}

/**
 * The tonal "Log all" of a day's header, 48 dp high: the theme's `primaryContainer` with `primary` text (Material's
 * default tonal colours come from the secondary slots, which the theme does not define, so they would be lavender).
 */
@Composable
internal fun LogAllButton(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        modifier = modifier.heightIn(min = Spacing.MinTouchTarget),
    ) {
        Text(stringResource(R.string.routine_day_log_all))
    }
}

@Composable
private fun DayMenu(
    day: DayBlock,
    actions: DayActions,
) {
    OverflowMenu(
        stringResource(R.string.routine_day_options, day.name),
        listOf(
            stringResource(R.string.routine_day_add_from_workout) to { actions.onAddFromWorkout(day.id) },
            stringResource(R.string.routine_day_rename) to { actions.onRenameDay(day.id) },
            stringResource(R.string.routine_day_delete) to { actions.onDeleteDay(day.id) },
        ),
    )
}

@Composable
private fun AddExerciseRow(
    dayId: Long,
    actions: DayActions,
) {
    TextButton(
        onClick = { actions.onAddExercise(dayId) },
        modifier = Modifier.padding(start = Spacing.Sm).heightIn(min = Spacing.MinTouchTarget),
    ) {
        Text(stringResource(R.string.routine_day_add_exercise))
    }
}

/** The exercises of the day [day] in order, with the name of each superset above its first member. */
@Composable
private fun DayExercises(
    day: DayBlock,
    place: DayPlace,
    state: RoutineUiState,
    actions: RoutineActions,
) {
    val storedIds = day.exercises.map { it.id }
    val reorder = rememberColumnReorderState(storedIds) { actions.exercises.onReorder(day.id, it) }
    val byId = day.exercises.associateBy { it.id }
    val rows = reorder.shownIds(storedIds).mapNotNull { byId[it] }
    val canMove = state.otherDays(day.id).isNotEmpty()
    for ((index, row) in rows.withIndex()) {
        // Keyed by id so that a row keeps its gesture when a drag swaps it with a neighbour.
        key(row.id) {
            val superset = row.superset
            if (superset != null && superset.exerciseIds.firstOrNull() == row.id) {
                SupersetHeader(
                    superset,
                    onClick = { actions.exercises.onSupersetEdit(superset.id) }.takeIf { place.isEditing },
                )
            }
            ExerciseRowItem(
                row = row,
                dayId = day.id,
                position = ExercisePosition(index, rows.size, canMove, place),
                reorder = reorder,
                actions = actions.exercises,
                modifier = Modifier.reorderableItem(reorder, row.id).measuredItem(reorder, row.id),
            )
        }
    }
}

private val BLOCK_BOTTOM_PADDING = Spacing.Xs + Spacing.Xs / 2
