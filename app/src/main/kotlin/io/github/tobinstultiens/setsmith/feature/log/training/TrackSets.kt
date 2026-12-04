package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.DragReorderState
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnWidths
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsRow
import io.github.tobinstultiens.setsmith.core.ui.component.dragAfterLongPress
import io.github.tobinstultiens.setsmith.core.ui.component.moveActions
import io.github.tobinstultiens.setsmith.core.ui.component.reorderableItem
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.recordHistoryLabel
import io.github.tobinstultiens.setsmith.shared.unitLabels

/** The formatter of the set columns of the Track tab, for the unit system the exercise's weights are shown in. */
@Composable
internal fun rememberColumnFormatter(unitSystem: UnitSystem): SetColumnFormatter {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val blank = stringResource(R.string.predefined_set_blank)
    return remember(unitSystem, locale, labels, blank) {
        SetColumnFormatter(SetValueFormat(unitSystem, locale, labels), blank)
    }
}

/** The column widths of the set list of an exercise of [type], one per list so the rows line up. */
internal fun trackColumnWidths(type: ExerciseType): SetColumnWidths = SetColumnWidths.of(SetColumns.kindsOf(type))

/** The hint under the set list: tapping selects a set, pressing and holding reorders. */
@Composable
internal fun SetsHint() {
    Text(
        text = stringResource(R.string.training_sets_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    )
}

/**
 * One set on the Track tab, at [place] (index and count of the shown sets), as a touch row in columns: comment marker,
 * set number, values, record mark, and the checkbox while "Mark sets complete" is on. Tapping the row selects the set;
 * pressing and holding it drags it to another place (LOG-07; no mode, no handle), and TalkBack offers "Move set N up"
 * and "Move set N down" on the row. The comment marker, the trophy of a record set of a weight-and-reps exercise
 * (which calls [onRecordClick] with the set's rep count) and the checkbox are buttons of their own. A thin divider
 * ends the row, as in the Track mock-up; it moves with the row while it is dragged.
 */
@Composable
internal fun TrackSetRow(
    numbered: NumberedSet,
    columns: TrackColumns,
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
    val moveUp = stringResource(R.string.training_set_move_up, numbered.number)
    val moveDown = stringResource(R.string.training_set_move_down, numbered.number)
    // The trophy opens the record history of the set's rep count; only weight and reps exercises have one.
    val hasHistory = state.exerciseType == ExerciseType.WEIGHT_AND_REPS
    Column(modifier = Modifier.reorderableItem(drag, id)) {
        SetColumnsRow(
            texts = columns.formatter.format(SetColumns.of(numbered.set, columns.type)),
            widths = columns.widths,
            number = numbered.number,
            comment = numbered.set.comment.ifEmpty { null },
            showComment = true,
            isPersonalRecord = state.showRecords && numbered.set.isPersonalRecord,
            isSelected = id == state.selectedSetId,
            onClick = { onSetClick(id) },
            onCommentClick = { onCommentClick(id) },
            onRecordClick = if (hasHistory) ({ onRecordClick(numbered.set.reps) }) else null,
            recordClickLabel = recordHistoryLabel(numbered.set.reps),
            isCompleted = numbered.set.isCompleted,
            onCompletedChange =
                if (state.markSetsComplete) {
                    { checked -> onSetCompletedChange(id, checked) }
                } else {
                    null
                },
            contentModifier =
                Modifier
                    .dragAfterLongPress(drag, id)
                    .moveActions(moveUp, moveDown, place.first, place.second) { by -> onSetMove(id, by) },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** What every set row of the Track tab's list shares: the exercise type, its column widths and the formatter. */
internal class TrackColumns(
    val type: ExerciseType,
    val widths: SetColumnWidths,
    val formatter: SetColumnFormatter,
)
