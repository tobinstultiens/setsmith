package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A row to pick one effort of 6 to 10 or none (EFF-02): [label] at the start in the accent colour, the five choices
 * at the end as round 48 dp buttons. At most one is [selected]; tapping another calls [onSelect] with it, tapping the
 * chosen one calls it with null (the row is optional). The chosen one is filled in the accent colour, the others are
 * outlined. TalkBack reads the choices as one group named [groupDescription] ("Effort, 6 to 10"), each by its
 * number with its selected state; [label] is only drawn, the group's name says it. At 360 dp the row is one line up
 * to font scale 1.3; when the label and the choices do not fit one line (larger fonts) the choices go under the
 * label instead of cutting it. The plan form's target effort (EFF-04); the Track tab offers the same choices from the
 * [EffortChip] on a label line instead (EFF-07). The choices are [EffortChoices].
 *
 * A [note] stands under the label in small secondary type ("target 8" on the Track tab, "target for this set" in a
 * routine's plan); a longer one wraps under the label instead of pushing the choices off the label's line. The [target] (EFF-04, mock-up `Main.dc.html`) is drawn with a dashed
 * accent outline while it is not chosen, and TalkBack reads it as "8, the target".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffortChoiceRow(
    label: String,
    selected: Effort?,
    onSelect: (Effort?) -> Unit,
    groupDescription: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    target: Effort? = null,
) {
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // The group's name says "Effort" and the target choice says it is the target; TalkBack skips the drawn label
        // and note so they are not read twice.
        // The label's column takes what the choices leave on the line, so a longer note ("target for this set")
        // wraps under the label instead of pushing the choices to the next line; only a label too wide for that
        // room (large fonts) puts them under it.
        Column(modifier = Modifier.weight(1f, fill = false).padding(end = Spacing.Sm)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.semantics { hideFromAccessibility() },
            )
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
            }
        }
        EffortChoices(selected = selected, onSelect = onSelect, groupDescription = groupDescription, target = target)
    }
}

/**
 * The five choices 6 to 10 of an effort, one implementation for the plan form's [EffortChoiceRow] and the pop-up of
 * the Track tab's [EffortChip] (EFF-07): each a 48 dp circle with its number, 4 dp apart, the [selected] one filled in
 * the accent colour, the others outlined, the [target] (while not chosen) with a dashed accent outline and read "8, the
 * target". A tap on another calls [onSelect] with it, a tap on the chosen one with null. TalkBack reads one group named
 * [groupDescription] ("Effort, 6 to 10") and each choice by its number with "selected" or "not selected".
 */
@Composable
fun EffortChoices(
    selected: Effort?,
    onSelect: (Effort?) -> Unit,
    groupDescription: String,
    modifier: Modifier = Modifier,
    target: Effort? = null,
) {
    Row(
        modifier = modifier.selectableGroup().semantics { contentDescription = groupDescription },
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        for (effort in Effort.all) {
            EffortChoice(
                effort = effort,
                isSelected = effort == selected,
                isTarget = effort == target,
                onClick = { onSelect(if (effort == selected) null else effort) },
            )
        }
    }
}

/**
 * One choice: its number in a 48 dp circle, filled in the accent colour when chosen, else outlined; the target, not
 * chosen, has a dashed accent outline.
 */
@Composable
private fun EffortChoice(
    effort: Effort,
    isSelected: Boolean,
    isTarget: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dashed = isTarget && !isSelected
    val targetDescription = stringResource(R.string.effort_choice_target, effort.value)
    Box(
        modifier =
            Modifier
                .size(Spacing.MinTouchTarget)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else colors.surface)
                .then(
                    if (dashed) {
                        Modifier.dashedCircle(colors.primary)
                    } else {
                        Modifier.border(1.dp, if (isSelected) colors.primary else colors.outline, CircleShape)
                    },
                )
                // No radio button role: Android gives a chosen radio button no click action, and a tap on the chosen
                // effort has to clear it, with TalkBack too. TalkBack reads "8, selected" or "8, not selected".
                .selectable(selected = isSelected, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = effort.value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = if (isSelected) colors.onPrimary else colors.onSurface,
            maxLines = 1,
            softWrap = false,
            // The target is read "8, the target" in the place of its number.
            modifier =
                if (isTarget) Modifier.clearAndSetSemantics { contentDescription = targetDescription } else Modifier,
        )
    }
}

/** A 1 dp dashed circle in [color] just inside the bounds: the target's outline. */
private fun Modifier.dashedCircle(color: Color): Modifier =
    drawBehind {
        val stroke = 1.dp.toPx()
        drawCircle(
            color = color,
            radius = size.minDimension / 2 - stroke / 2,
            style = dashedStroke(stroke),
        )
    }

/** A [width] wide dashed stroke: the outline of a target (the choice here, the [EffortChip] without an effort). */
internal fun dashedStroke(width: Float): Stroke =
    Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH * width, GAP * width)))

private const val DASH = 4f
private const val GAP = 3f
