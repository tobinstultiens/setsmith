package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ExerciseBlock
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnWidths
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsRow
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * One exercise of a day in a tick list ([WorkoutTickList]): its [sets] in the day's order, shown in [weightUnits].
 * The ticks themselves are the domain's `WorkoutTicks`; this is only what a screen shows of them.
 */
data class TickExerciseUi(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val sets: List<TickSetUi>,
) {
    private val tickable: List<TickSetUi> get() = sets.filter { it.isTickable }

    val isAllTicked: Boolean get() = tickable.all { it.isTicked }

    val isNoneTicked: Boolean get() = tickable.none { it.isTicked }

    /** Whether a set of the exercise has a box: the exercise's own box is shown only then. */
    val hasTickable: Boolean get() = sets.any { it.isTickable && !it.isDrop }
}

/**
 * One set of a tick list, numbered from 1 within its exercise; [set] is what the row shows, [note] its comment. A drop
 * ([isDrop], EFF-03) carries its set's number, follows its set and has no tick of its own. A planned set (EFF-06,
 * `set.isPlanned`) is shown grey and in italics; where it cannot be chosen ([isTickable] false: the share review,
 * whose text leaves planned sets out) it has no box.
 */
data class TickSetUi(
    val id: Long,
    val number: Int,
    val set: WorkoutSet,
    val isTicked: Boolean,
    val note: String? = null,
    val isDrop: Boolean = false,
    val isTickable: Boolean = true,
)

/**
 * What a tick list does and how it is named for TalkBack. [onSetClick] is what tapping the row of a set does; without
 * it the row ticks and unticks the set like its box (the share review), with it the box is the only way to tick (the
 * copy screen opens its editor). [setDescription] and [exerciseDescription] name the boxes: "Copy set 2", "Copy Row".
 */
class TickListActions(
    val onSetTickChange: (setId: Long, ticked: Boolean) -> Unit,
    val onExerciseTickToggle: (exerciseId: Long) -> Unit,
    val setDescription: (number: Int) -> String,
    val exerciseDescription: (name: String) -> String,
    val onSetClick: ((setId: Long) -> Unit)? = null,
)

/**
 * The tick list of a workout (GAP-01), shared by "Copy workout", "Share workout" and any later screen that picks a
 * part of a day: one rounded block per exercise on the page background, its name and a tri-state box that ticks all
 * of its sets or unticks them all (a tap on a partly ticked exercise ticks all), then its sets in the set columns
 * with a box each. Every box is 48 dp. With [showEffort] ("Track effort", EFF-02) a set with an effort shows its
 * marker "@8". A drop (EFF-03) is shown under its set with an arrow, has no box of its own and is ticked with its set.
 * A planned set (EFF-06) is grey and in italics, read as "planned". [header] is the first item of the list, above the
 * blocks.
 */
@Composable
fun WorkoutTickList(
    exercises: List<TickExerciseUi>,
    actions: TickListActions,
    showEffort: Boolean,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    LazyColumn(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        item(key = "header") { header() }
        items(exercises, key = { "exercise-${it.exerciseId}" }) { exercise ->
            TickExerciseBlock(exercise, actions, showEffort)
        }
    }
}

@Composable
private fun TickExerciseBlock(
    exercise: TickExerciseUi,
    actions: TickListActions,
    showEffort: Boolean,
) {
    val formatter = rememberColumnFormatter(exercise.weightUnits)
    // The marks' column only when a set of the block has an effort to show or the block has a drop.
    val hasEffort = showEffort && exercise.sets.any { it.set.effort != null }
    val hasDrop = exercise.sets.any { it.isDrop }
    // Each column as wide as its widest text in the block, a rep range of a planned set included (issue 173).
    val widths =
        remember(exercise.type, hasEffort, hasDrop, exercise.sets, formatter) {
            SetColumnWidths
                .of(SetColumns.kindsOf(exercise.type))
                .withMarks(hasEffort, hasDrop)
                .withTexts(exercise.sets.map { formatter.format(SetColumns.of(it.set, exercise.type)) })
        }
    ExerciseBlock(
        name = exercise.name,
        categoryColor = null,
        modifier = Modifier.padding(start = Spacing.Md, end = Spacing.Md, bottom = Spacing.Md),
        headerAction = if (exercise.hasTickable) ({ ExerciseTick(exercise, actions) }) else null,
    ) {
        for (set in exercise.sets) {
            val texts = formatter.format(SetColumns.of(set.set, exercise.type))
            val comment = set.note ?: set.set.comment.takeIf { it.isNotBlank() }
            val effort = set.set.effort.takeIf { showEffort }
            val onClick = actions.onSetClick
            if (set.isDrop || !set.isTickable) {
                DropTickRow(set, TickRowContent(texts, widths, comment, effort), onClick)
            } else if (onClick == null) {
                ToggleSetRow(set, TickRowContent(texts, widths, comment, effort), actions)
            } else {
                // The row opens the editor and the box ticks: two actions, so two controls.
                SetColumnsRow(
                    texts = texts,
                    widths = widths,
                    number = set.number,
                    comment = comment,
                    showComment = true,
                    effort = effort,
                    isPlanned = set.set.isPlanned,
                    onClick = { onClick(set.id) },
                    trailing = {
                        val description = actions.setDescription(set.number)
                        Checkbox(
                            checked = set.isTicked,
                            onCheckedChange = { actions.onSetTickChange(set.id, it) },
                            modifier =
                                Modifier
                                    .padding(
                                        end = Spacing.Sm,
                                    ).semantics { contentDescription = description },
                        )
                    },
                )
            }
        }
    }
}

/**
 * The exercise's box: a tap ticks all its sets while not all is ticked (tick all) and unticks them all while all is
 * ticked (untick all); partly ticked shows as such.
 */
@Composable
private fun ExerciseTick(
    exercise: TickExerciseUi,
    actions: TickListActions,
) {
    val state =
        when {
            exercise.isAllTicked -> ToggleableState.On
            exercise.isNoneTicked -> ToggleableState.Off
            else -> ToggleableState.Indeterminate
        }
    val description = actions.exerciseDescription(exercise.name)
    Box(
        modifier =
            Modifier
                .size(Spacing.MinTouchTarget)
                .triStateToggleable(
                    state = state,
                    role = Role.Checkbox,
                    onClick = { actions.onExerciseTickToggle(exercise.exerciseId) },
                ).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        TriStateCheckbox(state = state, onClick = null)
    }
}

/** What the row of a set in a tick list shows: its [texts] in the list's [widths], its [comment] and its [effort]. */
private class TickRowContent(
    val texts: SetColumnTexts,
    val widths: SetColumnWidths,
    val comment: String?,
    val effort: Effort?,
)

/**
 * A drop in a tick list: under its set with the arrow, no box of its own (an empty place keeps the columns in line),
 * ticked with its set. Where a tap on a row opens an editor ([onClick], the copy screen) it opens the drop's. A set that
 * cannot be chosen (a planned set in the share review) is shown the same way, with its number.
 */
@Composable
private fun DropTickRow(
    set: TickSetUi,
    content: TickRowContent,
    onClick: ((setId: Long) -> Unit)?,
) {
    SetColumnsRow(
        texts = content.texts,
        widths = content.widths,
        number = set.number,
        comment = content.comment,
        showComment = true,
        effort = content.effort,
        isDrop = set.isDrop,
        isPlanned = set.set.isPlanned,
        dropPercent = set.set.dropPercent,
        onClick = onClick?.let { { it(set.id) } },
        trailing = { Spacer(Modifier.padding(end = Spacing.Sm).size(Spacing.MinTouchTarget)) },
    )
}

/**
 * A set whose row is its only control: the whole row, box included, is one checkbox for TalkBack and for touch
 * ("Share set 2, 7.5 kg, 2 reps, effort 8"), 48 dp high. The box inside only shows the state.
 */
@Composable
private fun ToggleSetRow(
    set: TickSetUi,
    content: TickRowContent,
    actions: TickListActions,
) {
    val texts = content.texts
    val comment = content.comment
    val effort = content.effort?.let { stringResource(R.string.tick_set_effort, it.value) }
    val planned = stringResource(R.string.tick_set_planned).takeIf { set.set.isPlanned }
    val description =
        listOfNotNull(
            actions.setDescription(set.number),
            planned,
            texts.first?.spoken,
            texts.second.spoken,
            effort,
            comment,
        ).joinToString(", ")
    Box(
        modifier =
            Modifier
                .toggleable(
                    value = set.isTicked,
                    role = Role.Checkbox,
                    onValueChange = { actions.onSetTickChange(set.id, it) },
                ).semantics { contentDescription = description },
    ) {
        Box(modifier = Modifier.clearAndSetSemantics { }) {
            SetColumnsRow(
                texts = texts,
                widths = content.widths,
                number = set.number,
                comment = comment,
                showComment = true,
                effort = content.effort,
                isPlanned = set.set.isPlanned,
                trailing = {
                    Box(
                        modifier = Modifier.padding(end = Spacing.Sm).size(Spacing.MinTouchTarget),
                        contentAlignment = Alignment.Center,
                    ) {
                        Checkbox(checked = set.isTicked, onCheckedChange = null)
                    }
                },
            )
        }
    }
}
