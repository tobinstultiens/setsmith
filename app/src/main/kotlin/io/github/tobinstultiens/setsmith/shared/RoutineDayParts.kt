package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContainerColor
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContentColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/*
 * The parts of a routine's day block that the routine screen and the exercise picker's routine view share, so the two
 * look and read alike: the rounded block, its rule, the exercise line (category dot, name, set count) and the tonal
 * "Log all". The routine screen adds editing on top of them; the picker's view is [RoutineDayBlockView].
 */

/** The test tag of the block of the day [id]. */
fun routineDayTag(id: Long) = "routine-day-$id"

/** The test tag of the "Log all" button of the day [id]. */
fun routineLogAllTag(id: Long) = "routine-day-log-$id"

/** The test tag of the row of the routine exercise [id]. */
fun routineExerciseTag(id: Long) = "routine-exercise-$id"

/** The rounded block of a day on the tinted page: a surface with [content] and the block's bottom padding. */
@Composable
internal fun RoutineBlockSurface(
    dayId: Long,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Md).testTag(routineDayTag(dayId)),
        shape = RoundedCornerShape(Spacing.BlockCorner),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = Spacing.Xs + Spacing.Xs / 2), content = content)
    }
}

/** The rule under a day's header. */
@Composable
internal fun RoutineBlockRule() {
    HorizontalDivider(
        modifier = Modifier.padding(bottom = Spacing.Xs / 2),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/** The line of a day without exercises. */
@Composable
internal fun RoutineDayEmptyText(text: String = stringResource(R.string.routine_day_no_exercises_short)) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg)
                .padding(top = Spacing.Sm),
    )
}

/** The name of a day in its block's header. */
@Composable
internal fun RoutineDayName(
    name: String,
    modifier: Modifier = Modifier,
) {
    Text(
        name,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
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
                disabledContainerColor = disabledButtonContainerColor,
                disabledContentColor = disabledButtonContentColor,
            ),
        modifier = modifier.heightIn(min = Spacing.MinTouchTarget),
    ) {
        Text(stringResource(R.string.routine_day_log_all))
    }
}

/**
 * What an exercise line of a day says: its category dot, its name and its set count at the end ("3 sets"). An exercise
 * whose sets plan a range, an effort target or drops (EFF-04, [plan]) lists them under its name, one line per set in
 * small grey type, with the summary of the plan list ("1  – kg × 8–12 reps  @8", "then drop to 50%" under it).
 */
@Composable
internal fun RowScope.RoutineExerciseSummary(
    categoryColor: Int,
    name: String,
    setCount: Int,
    plan: ExercisePlanUi? = null,
) {
    CategoryMarker(color = Color(categoryColor))
    Column(modifier = Modifier.weight(1f).padding(vertical = if (plan != null) Spacing.Xs else 0.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (plan != null) PlanLines(plan)
    }
    Text(
        if (setCount > 0) {
            pluralStringResource(R.plurals.routine_exercise_sets, setCount, setCount)
        } else {
            stringResource(R.string.routine_exercise_no_sets)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

/** The plan lines of an exercise's sets under its name (EFF-04), built by [PlanSummaryFormatter]. */
@Composable
private fun PlanLines(plan: ExercisePlanUi) {
    val formatter = rememberPlanSummaryFormatter(plan.weightUnits)
    val style = MaterialTheme.typography.bodySmall
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    plan.sets.forEachIndexed { index, summary ->
        val line = formatter.format(summary, plan.type)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
            Text((index + 1).toString(), style = style, color = grey, modifier = Modifier.widthIn(min = Spacing.Md))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(line.text, style = style, color = grey)
                line.detail?.let { Text(it, style = style, color = grey) }
            }
            line.mark?.let {
                Text(
                    it,
                    style = style,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { contentDescription = line.markSpoken ?: it },
                )
            }
        }
    }
}
