package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** What a stepper's label line holds besides the label: see [LargeNumberStepper]. */
internal class LabelLineParts(
    val note: String? = null,
    val labelNote: String? = null,
    val chip: LabelChip? = null,
    val effortChip: EffortChip? = null,
)

/**
 * The label line of a large stepper: the label and its texts at the start, the chips at the end, laid over the line
 * and centred on it, so the line is as high with and without them while their 48 dp touch targets reach over its
 * padding. When the effort chip (EFF-07) does not fit beside the label, its note and the other chip (large fonts, a
 * long target), it goes to a line of its own under them, at the end: 48 dp high and starting under the other chip's
 * touch target, so nothing is cut and no two touch targets overlap. Start and end follow the layout direction.
 */
@Composable
internal fun LabelLine(
    label: String,
    line: LabelLineParts,
    labelIsSpoken: Boolean,
) {
    Layout(
        contents =
            listOf(
                { LabelTexts(label, line, labelIsSpoken) },
                { line.chip?.let { LabelChipView(it) } },
                { line.effortChip?.let { EffortChipView(it) } },
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg)
                .padding(top = Spacing.Md, bottom = Spacing.Xs),
    ) { (texts, chips, efforts), constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val chip = chips.firstOrNull()?.measure(loose)
        val effort = efforts.firstOrNull()?.measure(loose)
        if (effort == null) {
            // As before EFF-07: the texts keep the whole width and a chip is laid over the end.
            val textsLine = texts.first().measure(loose)
            layout(width, textsLine.height) {
                textsLine.placeRelative(0, 0)
                chip?.placeRelative(width - chip.width, (textsLine.height - chip.height) / 2)
            }
        } else {
            withEffortChip(texts.first(), chip, effort, width)
        }
    }
}

/** The label line with the effort chip [effort]: on the line at its end when everything fits, else on its own line. */
private fun MeasureScope.withEffortChip(
    texts: Measurable,
    chip: Placeable?,
    effort: Placeable,
    width: Int,
): MeasureResult {
    val gap = Spacing.Sm.roundToPx()
    val chipRoom = chip?.let { it.width + gap } ?: 0
    val effortRoom = effort.width + gap
    val oneLine = texts.maxIntrinsicWidth(Constraints.Infinity) + chipRoom + effortRoom <= width
    val textsWidth = width - chipRoom - if (oneLine) effortRoom else 0
    val textsLine = texts.measure(Constraints(maxWidth = textsWidth.coerceAtLeast(0)))
    val lineHeight = textsLine.height
    // The effort chip's own line starts where the other chip's touch target ends.
    val secondTop = lineHeight + (chip?.let { ((it.height - lineHeight) / 2).coerceAtLeast(0) } ?: 0)
    return layout(width, if (oneLine) lineHeight else secondTop + effort.height) {
        textsLine.placeRelative(0, 0)
        if (oneLine) {
            effort.placeRelative(width - effort.width, (lineHeight - effort.height) / 2)
        } else {
            effort.placeRelative(width - effort.width, secondTop)
        }
        val chipEnd = if (oneLine) width - effortRoom else width
        chip?.placeRelative(chipEnd - chip.width, (lineHeight - chip.height) / 2)
    }
}

/** The label, then the [line]'s label note directly after it and its note at the end. */
@Composable
private fun LabelTexts(
    label: String,
    line: LabelLineParts,
    labelIsSpoken: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            // The field and the buttons carry the label already: it is not a stop of its own (as the effort
            // label of EffortChoiceRow); only the label above a time entry, which has no such field, is.
            modifier =
                Modifier.alignByBaseline().semantics {
                    if (labelIsSpoken) heading() else hideFromAccessibility()
                },
        )
        if (line.labelNote != null) {
            Text(
                text = line.labelNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
            )
        }
        if (line.note != null) {
            Text(
                text = line.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
        }
    }
}
