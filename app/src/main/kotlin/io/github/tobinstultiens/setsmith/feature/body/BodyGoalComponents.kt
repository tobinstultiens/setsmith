package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalArrow
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.successColor

/** Quarter turn of the back arrow, which then points up (and the opposite turn points down). */
private const val ARROW_UP_DEGREES = 90f

/**
 * The arrow of an increase or decrease goal (BDY-02): up or down for the change from the entry before, green when it
 * goes the goal's way and red when it goes against it. The colour is never the only signal: TalkBack reads, for
 * example, "up, towards your goal".
 */
@Composable
internal fun GoalArrowIcon(
    arrow: GoalArrow,
    modifier: Modifier = Modifier,
) {
    val description =
        stringResource(
            when (arrow.direction) {
                ValueDirection.UP -> {
                    if (arrow.towardsGoal) R.string.body_arrow_up_towards else R.string.body_arrow_up_away
                }

                ValueDirection.DOWN -> {
                    if (arrow.towardsGoal) R.string.body_arrow_down_towards else R.string.body_arrow_down_away
                }
            },
        )
    Icon(
        SetsmithIcons.ArrowBack,
        contentDescription = description,
        tint = if (arrow.towardsGoal) successColor else MaterialTheme.colorScheme.error,
        modifier = modifier.rotate(if (arrow.direction == ValueDirection.UP) ARROW_UP_DEGREES else -ARROW_UP_DEGREES),
    )
}

/**
 * "2.3 kg to go down" or "Goal reached"; [inline] gives "goal reached" for the middle of a sentence ("80 kg, goal
 * reached").
 */
@Composable
internal fun remainingText(
    remaining: GoalRemaining,
    unit: ShownUnit,
    inline: Boolean = false,
): String =
    when (remaining) {
        GoalRemaining.Reached -> {
            stringResource(if (inline) R.string.body_goal_reached_inline else R.string.body_goal_reached)
        }

        is GoalRemaining.ToGo -> {
            stringResource(
                if (remaining.direction ==
                    ValueDirection.UP
                ) {
                    R.string.body_goal_to_go_up
                } else {
                    R.string.body_goal_to_go_down
                },
                valueWithUnit(remaining.amount, unit),
            )
        }
    }

/** The name of a goal kind as the goal dialog offers it. */
@Composable
internal fun goalKindLabel(kind: MeasurementGoalKind): String =
    stringResource(
        when (kind) {
            MeasurementGoalKind.NONE -> R.string.body_goal_none
            MeasurementGoalKind.INCREASE -> R.string.body_goal_increase
            MeasurementGoalKind.DECREASE -> R.string.body_goal_decrease
            MeasurementGoalKind.SPECIFIC_VALUE -> R.string.body_goal_specific_value
        },
    )

/** A goal as one short text: "No goal", "Increase", "Decrease" or the value with its unit ("75 kg"). */
@Composable
internal fun goalText(
    goal: GoalSummary,
    unit: ShownUnit,
): String =
    goal.value?.takeIf { goal.kind == MeasurementGoalKind.SPECIFIC_VALUE }?.let { valueWithUnit(it, unit) }
        ?: goalKindLabel(goal.kind)

/**
 * The latest value with its goal status at the end of a row: the value and the arrow on one line, the remaining
 * difference under it. Both parts are optional; the caller merges the row for TalkBack.
 */
@Composable
internal fun LatestValueWithStatus(
    value: String,
    status: GoalStatus,
    unit: ShownUnit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            Text(text = value, style = MaterialTheme.typography.bodyLarge)
            status.arrow?.let { GoalArrowIcon(it) }
        }
        status.remaining?.let {
            Text(
                text = remainingText(it, unit),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}
