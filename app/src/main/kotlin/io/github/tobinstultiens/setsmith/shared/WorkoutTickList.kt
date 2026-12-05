package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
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
    val isAllTicked: Boolean get() = sets.all { it.isTicked }

    val isNoneTicked: Boolean get() = sets.none { it.isTicked }
}

/** One set of a tick list, numbered from 1 within its exercise; [set] is what the row shows, [note] its comment. */
data class TickSetUi(
    val id: Long,
    val number: Int,
    val set: WorkoutSet,
    val isTicked: Boolean,
    val note: String? = null,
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
 * with a box each. Every box is 48 dp. [header] is the first item of the list, above the blocks.
 */
@Composable
fun WorkoutTickList(
    exercises: List<TickExerciseUi>,
    actions: TickListActions,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    LazyColumn(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
        item(key = "header") { header() }
        items(exercises, key = { "exercise-${it.exerciseId}" }) { exercise ->
            TickExerciseBlock(exercise, actions)
        }
    }
}

@Composable
private fun TickExerciseBlock(
    exercise: TickExerciseUi,
    actions: TickListActions,
) {
    val formatter = rememberColumnFormatter(exercise.weightUnits)
    val widths = remember(exercise.type) { SetColumnWidths.of(SetColumns.kindsOf(exercise.type)) }
    ExerciseBlock(
        name = exercise.name,
        categoryColor = null,
        modifier = Modifier.padding(start = Spacing.Md, end = Spacing.Md, bottom = Spacing.Md),
        headerAction = { ExerciseTick(exercise, actions) },
    ) {
        for (set in exercise.sets) {
            val texts = formatter.format(SetColumns.of(set.set, exercise.type))
            val comment = set.note ?: set.set.comment.takeIf { it.isNotBlank() }
            val onClick = actions.onSetClick
            if (onClick == null) {
                ToggleSetRow(set, texts, widths, comment, actions)
            } else {
                // The row opens the editor and the box ticks: two actions, so two controls.
                SetColumnsRow(
                    texts = texts,
                    widths = widths,
                    number = set.number,
                    comment = comment,
                    showComment = true,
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

/**
 * A set whose row is its only control: the whole row, box included, is one checkbox for TalkBack and for touch
 * ("Share set 2, 7.5 kg, 2 reps"), 48 dp high. The box inside only shows the state.
 */
@Composable
private fun ToggleSetRow(
    set: TickSetUi,
    texts: SetColumnTexts,
    widths: SetColumnWidths,
    comment: String?,
    actions: TickListActions,
) {
    val description =
        listOfNotNull(actions.setDescription(set.number), texts.first?.spoken, texts.second.spoken, comment)
            .joinToString(", ")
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
                widths = widths,
                number = set.number,
                comment = comment,
                showComment = true,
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
