package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Fewest and most segments of a [SegmentedChoice]. */
const val SEGMENTED_CHOICE_MIN = 2
const val SEGMENTED_CHOICE_MAX = 6

/**
 * A choice of one of two to six [options] in a row of equal segments across the full width (a graph's range, the
 * Actual and Estimated records). The [selected] segment has the accent container colour and a check mark, so colour is
 * not the only sign; TalkBack reads each segment as a radio button with its state, and the row as one group named
 * [groupDescription]. Each segment is at least 48 dp high and its [label] may wrap onto a second line. [options] must
 * have between [SEGMENTED_CHOICE_MIN] and [SEGMENTED_CHOICE_MAX] items. A segment whose [icon] is not null shows the
 * icon instead of its text (a calendar for a custom range); [optionDescription] is what TalkBack reads for a segment
 * instead of its text, which an icon segment needs ("Custom range") and a short text may want ("1 month" for "1m").
 */
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    groupDescription: String? = null,
    icon: (T) -> ImageVector? = { null },
    optionDescription: @Composable (T) -> String? = { null },
) {
    require(options.size in SEGMENTED_CHOICE_MIN..SEGMENTED_CHOICE_MAX) { "A segmented choice has 2 to 6 segments" }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Spacing.MinTouchTarget / 2)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(shape)
                .border(1.dp, colors.outlineVariant, shape)
                .selectableGroup()
                .semantics { if (groupDescription != null) contentDescription = groupDescription },
    ) {
        options.forEachIndexed { index, option ->
            if (index > 0) Divider()
            Segment(
                isSelected = option == selected,
                onClick = { onSelect(option) },
                label = label(option),
                icon = icon(option),
                description = optionDescription(option),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One segment: the check of the chosen one, then the icon or the text. */
@Composable
private fun Segment(
    isSelected: Boolean,
    onClick: () -> Unit,
    label: String,
    icon: ImageVector?,
    description: String?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val contentColor = if (isSelected) colors.primary else colors.onSurfaceVariant
    Row(
        modifier =
            modifier
                .fillMaxHeight()
                .heightIn(min = Spacing.MinTouchTarget)
                .background(if (isSelected) colors.primaryContainer else colors.surface)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .semantics { if (description != null) contentDescription = description }
                .padding(horizontal = Spacing.Xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelected) {
            Icon(
                SetsmithIcons.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(CHECK_SIZE),
            )
        }
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(ICON_SIZE))
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun Divider() {
    Box(Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
}

private val CHECK_SIZE = 18.dp
private val ICON_SIZE = 20.dp

@PreviewLightDark
@Composable
private fun SegmentedChoicePreview() {
    SetsmithTheme {
        Surface {
            Column(Modifier.padding(Spacing.Lg)) {
                SegmentedChoice(listOf("Actual", "Estimated"), "Actual", {}, { it })
                SegmentedChoice(listOf("1M", "3M", "6M", "1Y", "2Y", "All"), "6M", {}, { it })
                SegmentedChoice(
                    listOf("1m", "3m", "6m", "1y", "All", "Custom"),
                    "Custom",
                    {},
                    { it },
                    icon = { if (it == "Custom") SetsmithIcons.Calendar else null },
                )
            }
        }
    }
}
