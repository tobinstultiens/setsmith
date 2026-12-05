package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.successColor

/** Quarter turn of the back arrow, which then points up (and the opposite turn points down). */
private const val ARROW_UP_DEGREES = 90f

/** The arrow of the compact label, as large as the small type beside it. */
private val COMPACT_ARROW_SIZE = 16.dp

/** Green for a change towards the goal, red for one away from it, the usual secondary colour otherwise. */
@Composable
private fun effectColor(effect: GoalEffect): Color =
    when (effect) {
        GoalEffect.TOWARDS -> successColor
        GoalEffect.AWAY -> MaterialTheme.colorScheme.error
        GoalEffect.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/**
 * The arrow of a change: up or down, coloured by [effect]. The colour is never the only signal: TalkBack reads, for
 * example, "up, towards your goal", or just "up" without a goal.
 */
@Composable
private fun ChangeArrow(
    direction: ValueDirection,
    effect: GoalEffect,
    compact: Boolean,
) {
    val up = direction == ValueDirection.UP
    val description =
        stringResource(
            when (effect) {
                GoalEffect.TOWARDS -> if (up) R.string.body_arrow_up_towards else R.string.body_arrow_down_towards
                GoalEffect.AWAY -> if (up) R.string.body_arrow_up_away else R.string.body_arrow_down_away
                GoalEffect.NEUTRAL -> if (up) R.string.body_arrow_up else R.string.body_arrow_down
            },
        )
    Icon(
        SetsmithIcons.ArrowBack,
        contentDescription = description,
        tint = effectColor(effect),
        modifier =
            Modifier
                .size(if (compact) COMPACT_ARROW_SIZE else Spacing.Xl)
                .rotate(if (up) ARROW_UP_DEGREES else -ARROW_UP_DEGREES),
    )
}

/**
 * The signed change in the measurement's unit, such as "-0.5 kg", with its arrow; "No change" without an arrow. With
 * [compact] (the Track tab's rows) the arrow is 16 dp and the text small.
 */
@Composable
internal fun EntryChangeLabel(
    change: EntryChange,
    unit: ShownUnit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium
    val direction = change.direction
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        if (direction == null) {
            Text(
                text = stringResource(R.string.body_change_none),
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                softWrap = false,
            )
        } else {
            ChangeArrow(direction, change.effect, compact)
            Text(
                text =
                    stringResource(
                        if (direction == ValueDirection.UP) R.string.body_change_up else R.string.body_change_down,
                        valueWithUnit(change.amount, unit),
                    ),
                style = style,
                color = effectColor(change.effect),
                softWrap = false,
            )
        }
    }
}

/** "today", "yesterday", "3 days ago", "2 weeks ago" or "4 months ago". */
@Composable
internal fun entryAgeText(age: EntryAge): String =
    when (age) {
        EntryAge.Today -> stringResource(R.string.body_age_today)
        EntryAge.Yesterday -> stringResource(R.string.body_age_yesterday)
        is EntryAge.Days -> pluralStringResource(R.plurals.body_age_days, age.count, age.count)
        is EntryAge.Weeks -> pluralStringResource(R.plurals.body_age_weeks, age.count, age.count)
        is EntryAge.Months -> pluralStringResource(R.plurals.body_age_months, age.count, age.count)
    }
