package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumnValue
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnWidths
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsRow
import io.github.tobinstultiens.setsmith.core.ui.component.setRowBackground
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.rememberColumnFormatter
import io.github.tobinstultiens.setsmith.shared.rememberPlanSummaryFormatter
import io.github.tobinstultiens.setsmith.shared.supersetBar

/** The test tag of the row of the set [setIndex] of the exercise at [exerciseIndex] in the review. */
internal fun logSetTag(
    exerciseIndex: Int,
    setIndex: Int,
) = "routine-log-set-$exerciseIndex-$setIndex"

/**
 * The set columns of one exercise of the "Log all" review (UI-13, #144): its [formatter] in the exercise's unit and the
 * [widths] of all its sets, so its rows line up and give way alike (issue 173). The reps column has room for a rep
 * range, and the marks' column is there when a set of the exercise has a target effort.
 */
internal class ReviewColumns(
    val formatter: SetColumnFormatter,
    val widths: SetColumnWidths,
)

@Composable
internal fun rememberReviewColumns(exercise: LogExerciseUi): ReviewColumns {
    val formatter = rememberColumnFormatter(exercise.weightUnits)
    return remember(exercise.type, exercise.sets, formatter) {
        val summaries = exercise.sets.map { it.summary }
        ReviewColumns(
            formatter,
            SetColumnWidths
                .of(SetColumns.kindsOf(exercise.type))
                .withRange(summaries.any { it.range != null })
                .withMarks(effort = summaries.any { it.effort != null }, drops = false)
                .withTexts(summaries.map { formatter.format(SetColumns.of(it, exercise.type)) }),
        )
    }
}

/**
 * A set of the "Log all" review as it will be logged, in the set columns with a check box: its number, its values (a
 * rep range in the reps' place, a blank value as a dash), its target effort "@8" in the marks' column and, under them,
 * its planned drops ("then drop to 70%, 50%"); tapping the row opens the editor. A set lacking a value has the error
 * tint and says so under its values.
 *
 * TalkBack reads the row and its box as one checkbox, "Log set 2, 60 kg, 8 to 12 reps, target effort 8, then drop to
 * 70%, 50%, checked": a double tap ticks or unticks it, and the action "Change set 2" opens the editor.
 */
@Composable
internal fun LogSetRow(
    exercise: LogExerciseUi,
    set: LogSetUi,
    columns: ReviewColumns,
    actions: LogRoutineDayActions,
) {
    val plan = rememberPlanSummaryFormatter(exercise.weightUnits).format(set.summary, exercise.type)
    val values = SetColumns.of(set.summary, exercise.type)
    val texts = columns.formatter.format(values)
    val missing = stringResource(R.string.routine_log_missing).takeIf { set.isMissing }
    val description =
        listOfNotNull(
            stringResource(R.string.routine_log_tick_set, set.number),
            texts.first?.spoken?.takeUnless { values.first is SetColumnValue.Blank },
            texts.second.spoken.takeUnless { values.second is SetColumnValue.Blank },
            plan.markSpoken,
            plan.detail,
            missing,
        ).joinToString(", ")
    val changeLabel = stringResource(R.string.routine_log_change_set, set.number)
    val edit = { actions.onSetClick(exercise.index, set.index) }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(setRowBackground(set.isMissing))
                .supersetBar(exercise.superset?.color)
                .logSetSemantics(
                    tag = logSetTag(exercise.index, set.index),
                    description = description,
                    isTicked = set.isTicked,
                    onTick = { actions.onSetTickChange(exercise.index, set.index, it) },
                    changeLabel = changeLabel,
                    onChange = edit,
                ),
    ) {
        SetColumnsRow(
            texts = texts,
            widths = columns.widths,
            number = set.number,
            effort = set.summary.effort,
            isError = set.isMissing,
            onClick = edit,
            trailing = {
                Checkbox(
                    checked = set.isTicked,
                    onCheckedChange = { actions.onSetTickChange(exercise.index, set.index, it) },
                    modifier = Modifier.padding(end = Spacing.Sm),
                )
            },
        )
        plan.detail?.let { DetailLine(it, MaterialTheme.colorScheme.onSurfaceVariant, edit) }
        missing?.let { DetailLine(it, MaterialTheme.colorScheme.error, edit) }
        // A thin rule under each set, as the review drew before and the Track tab draws under its rows.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The set as one TalkBack checkbox: double tap ticks or unticks it, the custom action opens the editor. */
private fun Modifier.logSetSemantics(
    tag: String,
    description: String,
    isTicked: Boolean,
    onTick: (Boolean) -> Unit,
    changeLabel: String,
    onChange: () -> Unit,
): Modifier =
    clearAndSetSemantics {
        testTag = tag
        contentDescription = description
        role = Role.Checkbox
        toggleableState = ToggleableState(isTicked)
        onClick {
            onTick(!isTicked)
            true
        }
        customActions =
            listOf(
                CustomAccessibilityAction(changeLabel) {
                    onChange()
                    true
                },
            )
    }

/**
 * A line under a set's values (its planned drops, or that a value is missing), where a comment would be: after the
 * row's comment place and the set number's place. Tapping it opens the editor, like the row.
 */
@Composable
private fun DetailLine(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = DetailLineStart, end = Spacing.Lg, bottom = Spacing.Sm),
    )
}

/** Where the lines under a set's values start: after the 48 dp comment place and the set number's place. */
private val DetailLineStart = Spacing.MinTouchTarget + Spacing.Xl + Spacing.Sm
