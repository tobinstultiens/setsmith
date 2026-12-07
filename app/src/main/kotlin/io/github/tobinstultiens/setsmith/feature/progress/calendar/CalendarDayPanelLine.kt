package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.supersetBar
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetMembership
import io.github.tobinstultiens.setsmith.shared.unitLabels

internal val ExerciseLineHeight = Spacing.MinTouchTarget
internal val ExerciseLinePadding = Spacing.Sm
private val SUMMARY_SIZE = 13.sp

@Composable
private fun summaryStyle(): TextStyle = MaterialTheme.typography.bodySmall.copy(fontSize = SUMMARY_SIZE)

/** "4 sets · top 67.5 kg × 5" for each of [exercises]: the end of its line in the panel. */
@Composable
internal fun exerciseSummaries(exercises: List<CalendarExerciseUi>): List<String> {
    val locale = LocalConfiguration.current.locales[0]
    val labels = unitLabels()
    val formatters =
        remember(locale, labels) { UnitSystem.entries.associateWith { SetFormatter(it, locale, labels) } }
    return exercises.map { exercise ->
        val sets = pluralStringResource(R.plurals.calendar_exercise_sets, exercise.setCount, exercise.setCount)
        val top = exercise.topSet?.let { formatters.getValue(exercise.weightUnit).format(it, exercise.type) }
        if (top != null) stringResource(R.string.calendar_exercise_summary_top, sets, top) else sets
    }
}

/**
 * The height in px of each exercise line, with its name wrapped to two lines at most and on one line, in a block
 * [blockWidth] px wide. Measured apart from the drawn lines, so whether a name is shortened cannot change what decides
 * it (#146).
 */
@Composable
internal fun rememberNameLines(
    exercises: List<CalendarExerciseUi>,
    summaries: List<String>,
    blockWidth: Int,
): List<DayPanelFit.NameLines> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nameStyle = MaterialTheme.typography.bodyLarge
    val summaryStyle = summaryStyle()
    return remember(exercises, summaries, blockWidth, measurer, density, nameStyle, summaryStyle) {
        with(density) {
            val minLine = ExerciseLineHeight.roundToPx()
            val padding = (ExerciseLinePadding * 2).roundToPx()
            val fixed = (Spacing.Lg * 2 + Spacing.Md).roundToPx()
            exercises.mapIndexed { index, exercise ->
                val summary = measurer.measure(summaries[index], summaryStyle, maxLines = 1, softWrap = false)
                val width = (blockWidth - fixed - summary.size.width).coerceAtLeast(1)

                fun height(lines: Int) =
                    measurer
                        .measure(
                            exercise.name,
                            nameStyle,
                            overflow = TextOverflow.Ellipsis,
                            maxLines = lines,
                            constraints = Constraints(maxWidth = width),
                        ).size.height
                DayPanelFit.NameLines(
                    wrapped = maxOf(minLine, height(2) + padding),
                    single = maxOf(minLine, height(1) + padding),
                )
            }
        }
    }
}

/**
 * How much taller the first exercise line of [panel] is with its name wrapped than on one line, in a block
 * [blockWidth] px wide: the room the grid may give up so the name can show whole (#146). 0 where the name fits one line
 * or a workout comment comes first.
 */
@Composable
internal fun firstNameWrapExtra(
    panel: DayPanelUi?,
    blockWidth: Int,
): Dp {
    val exercises = panel?.exercises.orEmpty().take(1)
    val names = rememberNameLines(exercises, exerciseSummaries(exercises), blockWidth)
    val extra = names.firstOrNull()?.let { it.wrapped - it.single } ?: 0
    return if (panel?.comment != null || extra <= 0) 0.dp else with(LocalDensity.current) { extra.toDp() } + 1.dp
}

/**
 * One exercise: its name at the start (on one line with an ellipsis where [shortName], else wrapping to two lines),
 * [summary] at the end; a tap opens its overview. TalkBack reads the whole name either way.
 */
@Composable
internal fun ExerciseLine(
    exercise: CalendarExerciseUi,
    summary: String,
    shortName: Boolean,
    onClick: (exerciseId: Long) -> Unit,
    modifier: Modifier,
) {
    val superset = exercise.superset
    val membership = supersetMembership(superset)
    val label = stringResource(R.string.calendar_panel_open_exercise, exercise.name)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ExerciseLineHeight)
                .supersetBar(superset?.color)
                .let { if (superset != null) it.testTag(supersetBarTag(exercise.exerciseId)) else it }
                .clickable(onClickLabel = label, role = Role.Button) { onClick(exercise.exerciseId) }
                .semantics { if (membership != null) stateDescription = membership }
                // A name that wraps keeps 8 dp to the line's edges, so it never touches the block's edge (#146).
                .padding(horizontal = Spacing.Lg, vertical = ExerciseLinePadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exercise.name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (shortName) 1 else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = summary,
            style = summaryStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}
