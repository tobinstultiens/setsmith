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

/**
 * The column widths of the set list [sets] of an exercise of [type], one per list so the rows line up; with the marks'
 * column while "Track effort" is on ([showEffort]) and a set has an effort (EFF-02), or a set has a drop (EFF-03), and
 * knowing the texts of all its sets as [formatter] writes them, so they fit alike (issue 173). Measuring those texts
 * is not free: the caller remembers the result on these inputs (every row measures again for a new one).
 */
internal fun trackColumnWidths(
    type: ExerciseType,
    sets: List<NumberedSet>,
    showEffort: Boolean,
    formatter: SetColumnFormatter,
): SetColumnWidths =
    SetColumnWidths
        .of(SetColumns.kindsOf(type))
        .withMarks(
            effort = showEffort && sets.any { it.set.effort != null },
            drops = sets.any { it.isDrop },
        ).withRange(sets.any { it.set.isPlanned && it.set.plan.range != null })
        .withTexts(sets.map { formatter.format(SetColumns.of(it.set, type)) })

/**
 * [trackColumnWidths] of the Track tab's list (null without an exercise type), remembered on what decides them, so
 * typing in the fields above the list does not make every row measure the list's texts again (issue 173).
 */
@Composable
internal fun rememberTrackColumnWidths(
    state: TrainingUiState,
    formatter: SetColumnFormatter,
): SetColumnWidths? =
    remember(state.exerciseType, state.sets, state.showEffort, formatter) {
        state.exerciseType?.let { trackColumnWidths(it, state.sets, state.showEffort, formatter) }
    }

/** [sets] (in chain order) as chains: each set with the drops shown under it (EFF-03). */
internal fun trackChains(sets: List<NumberedSet>): List<List<NumberedSet>> =
    sets.fold(mutableListOf<MutableList<NumberedSet>>()) { chains, numbered ->
        if (numbered.isDrop && chains.isNotEmpty()) chains.last() += numbered else chains += mutableListOf(numbered)
        chains
    }

/**
 * [chains] as the list shows them: while one is dragged the rows follow the finger, and the numbers stay with the
 * places (renumbered on the drop); a chain's drops keep the number of its set.
 */
internal fun shownChains(
    drag: DragReorderState,
    chains: List<List<NumberedSet>>,
): List<List<NumberedSet>> {
    val byId = chains.associateBy { it.first().set.id }
    return drag.shownIds(chains.map { it.first().set.id }).mapIndexedNotNull { index, id ->
        byId[id]?.map { it.copy(number = index + 1) }
    }
}

/** What the rows of the Track tab's list do. */
internal class TrackRowActions(
    val onSetClick: (Long) -> Unit,
    val onCommentClick: (Long) -> Unit,
    val onSetCompletedChange: (Long, Boolean) -> Unit,
    val onSetMove: (setId: Long, by: Int) -> Unit,
    val onRecordClick: (reps: Int) -> Unit,
)

/**
 * One set and its drops at [place] (index and count of the shown chains), one item of the list: dragging the set
 * moves its drops along, and a drop cannot be dragged or moved on its own (EFF-03). A drop is selected, its comment
 * changed, like a set's; it has no checkbox and no record mark.
 */
@Composable
internal fun TrackChainRows(
    chain: List<NumberedSet>,
    columns: TrackColumns,
    place: Pair<Int, Int>,
    state: TrainingUiState,
    drag: DragReorderState,
    actions: TrackRowActions,
) {
    val head = chain.first()
    Column(modifier = Modifier.reorderableItem(drag, head.set.id)) {
        for (numbered in chain) {
            TrackSetRow(numbered, columns, place, state, drag, actions)
        }
    }
}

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
 * (which calls [TrackRowActions.onRecordClick] with the set's rep count) and the checkbox are buttons of their own. A
 * thin divider ends the row, as in the Track mock-up; it moves with the row while it is dragged. A drop (EFF-03) is
 * drawn as one ([NumberedSet.isDrop]) and has no drag and no moves of its own.
 */
@Composable
private fun TrackSetRow(
    numbered: NumberedSet,
    columns: TrackColumns,
    place: Pair<Int, Int>,
    state: TrainingUiState,
    drag: DragReorderState,
    actions: TrackRowActions,
) {
    val id = numbered.set.id
    val moveUp = stringResource(R.string.training_set_move_up, numbered.number)
    val moveDown = stringResource(R.string.training_set_move_down, numbered.number)
    // The trophy opens the record history of the set's rep count; only weight and reps exercises have one.
    val hasHistory = state.exerciseType == ExerciseType.WEIGHT_AND_REPS
    val onRecordClick = actions.onRecordClick
    val onSetCompletedChange = actions.onSetCompletedChange
    Column {
        SetColumnsRow(
            texts = columns.formatter.format(SetColumns.of(numbered.set, columns.type)),
            widths = columns.widths,
            number = numbered.number,
            comment = numbered.set.comment.ifEmpty { null },
            showComment = true,
            isPersonalRecord = state.showRecords && numbered.set.isPersonalRecord,
            effort = numbered.set.effort.takeIf { state.showEffort },
            isDrop = numbered.isDrop,
            // A planned set (EFF-06) in its place, its values grey and in italics; it is made done by Save.
            isPlanned = numbered.set.isPlanned,
            // A planned drop shows its percentage where a drop says "drop" (EFF-04).
            dropPercent = numbered.set.dropPercent,
            isSelected = id == state.selectedSetId,
            onClick = { actions.onSetClick(id) },
            onCommentClick = { actions.onCommentClick(id) },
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
                if (numbered.isDrop) {
                    Modifier
                } else {
                    Modifier
                        .dragAfterLongPress(drag, id)
                        .moveActions(moveUp, moveDown, place.first, place.second) { by -> actions.onSetMove(id, by) }
                },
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
