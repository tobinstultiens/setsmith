package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.ExerciseBlock
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnWidths
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsHeight
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsRow
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.PlannedFoot
import io.github.tobinstultiens.setsmith.shared.SupersetHeader
import io.github.tobinstultiens.setsmith.shared.rememberColumnFormatter
import io.github.tobinstultiens.setsmith.shared.setCountDescription
import io.github.tobinstultiens.setsmith.shared.setCountText
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership

/**
 * The day's exercises on the home screen, in the day's order, each as an [ExerciseBlock] on the tinted page: the
 * category dot and the name, the sets in columns without numbers. The whole block opens the exercise, or in selection
 * mode (LOG-07) selects or deselects it; a long press selects it. The exercises of a superset (LOG-11) have a bar in
 * its colour along the block and its name above the first one; a tap on the name opens [onSupersetClick].
 * [hasWorkoutLine] is whether the slim line of time and comment is shown above, which already gives the space above
 * the first block. A planned set (EFF-06) is shown in its place, grey and in italics; under the last block the foot
 * says once what grey rows are, while any is planned.
 */
@Composable
internal fun WorkoutList(
    state: HomeUiState,
    onExerciseClick: (Long) -> Unit,
    selection: HomeSelectionActions,
    hasWorkoutLine: Boolean,
    onSupersetClick: (supersetId: Long) -> Unit = {},
) {
    val selectLabel = stringResource(R.string.home_select_exercise)
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(HOME_LIST_TAG),
        contentPadding = PaddingValues(top = if (hasWorkoutLine) 0.dp else Spacing.Md),
    ) {
        for (exercise in state.exercises) {
            val id = exercise.exerciseId
            val superset = exercise.superset
            if (superset != null && superset.exerciseIds.firstOrNull() == id) {
                item(key = "superset-${superset.id}") {
                    SupersetHeader(
                        superset,
                        modifier = Modifier.padding(horizontal = Spacing.Md),
                        onClick = { onSupersetClick(superset.id) },
                    )
                }
            }
            item(key = "exercise-$id") {
                // In selection mode a tap selects or deselects the exercise; otherwise it opens it.
                val onClick = { if (state.isSelecting) selection.onToggle(id) else onExerciseClick(id) }
                HomeExerciseBlock(
                    exercise = exercise,
                    showProgress = state.showProgress,
                    showEffort = state.showEffort,
                    onClick = onClick,
                    onLongClick = { selection.onLongClick(id) },
                    longClickLabel = selectLabel,
                )
            }
        }
        if (state.exercises.any { exercise -> exercise.progress.planned > 0 }) {
            item(key = "planned") { PlannedFoot(Modifier.padding(bottom = Spacing.Md)) }
        }
    }
}

@Composable
private fun HomeExerciseBlock(
    exercise: HomeExerciseUi,
    showProgress: Boolean,
    showEffort: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    longClickLabel: String,
) {
    // The superset is said as well as shown: colour is never the only sign.
    val membership = supersetMembership(exercise.superset)
    val formatter = rememberColumnFormatter(exercise.weightUnits)
    // The marks' column only while "Track effort" is on and a set of the block has an effort (EFF-02), or the block
    // has a drop, which says "drop" there (EFF-03).
    val hasEffort = showEffort && exercise.sets.any { it.set.effort != null }
    val hasDrop = exercise.sets.any { it.isDrop }
    val hasRange = exercise.sets.any { it.set.isPlanned && it.set.plan.range != null }
    val widths =
        remember(exercise.type, hasEffort, hasDrop, hasRange, exercise.sets, formatter) {
            SetColumnWidths
                .of(SetColumns.kindsOf(exercise.type))
                .withMarks(hasEffort, hasDrop)
                .withRange(hasRange)
                .withTexts(exercise.sets.map { formatter.format(SetColumns.of(it.set, exercise.type)) })
        }
    val count = exercise.count(showProgress)
    ExerciseBlock(
        name = exercise.name,
        categoryColor = exercise.categoryColor?.let(::Color),
        modifier =
            Modifier
                .padding(start = Spacing.Md, end = Spacing.Md, bottom = Spacing.Md)
                .let { if (exercise.superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                .semantics { if (membership != null) stateDescription = membership },
        categoryName = exercise.categoryName,
        trailingText = count?.let { setCountText(it) },
        trailingDescription = count?.let { setCountDescription(it) },
        supersetColor = exercise.superset?.color?.let(::Color),
        isSelected = exercise.isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        onLongClickLabel = longClickLabel,
    ) {
        for (numbered in exercise.sets) {
            SetColumnsRow(
                texts = formatter.format(SetColumns.of(numbered.set, exercise.type)),
                widths = widths,
                height = SetColumnsHeight.Dense,
                comment = numbered.set.comment.takeIf { it.isNotEmpty() },
                isPersonalRecord = numbered.set.isPersonalRecord,
                effort = numbered.set.effort.takeIf { showEffort },
                // A drop sits under its set with an arrow and no record (EFF-03).
                isDrop = numbered.isDrop,
                isPlanned = numbered.set.isPlanned,
                dropPercent = numbered.set.dropPercent,
                number = numbered.number.takeIf { numbered.isDrop },
                // The rows paint their own background, so the selected tint of the block has to reach them.
                isSelected = exercise.isSelected,
            )
        }
    }
}

/** The test tag of the list of exercise blocks. */
internal const val HOME_LIST_TAG = "home_workout_list"
