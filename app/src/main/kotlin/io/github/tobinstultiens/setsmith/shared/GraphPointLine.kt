package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tags of the line under a graph: the arrows, the value and the middle that opens the day. */
internal const val GRAPH_PREVIOUS_TAG = "graph_previous"
internal const val GRAPH_NEXT_TAG = "graph_next"
internal const val GRAPH_SELECTION_TAG = "graph_selection"
internal const val GRAPH_OPEN_DAY_TAG = "graph_open_day"

/**
 * What the line under a graph shows about the selected point.
 *
 * @property value the point's value with what it came from in brackets, "77.6 kg (67.5 kg × 5)" or "4 sets" for
 *   an exercise, "81.5 kg (Body Weight)" for the body graph; built by the caller.
 * @property date the point's date, written for the screen.
 * @property index the place of the point in the series, [count] the length of the series; the arrows are off at the
 *   ends.
 * @property previousDescription what TalkBack reads for the arrows (rep counts name them differently).
 * @property openDescription what TalkBack reads for the middle: the value, the day, and that it opens that day.
 */
internal data class GraphPointLineState(
    val value: String,
    val date: String,
    val index: Int,
    val count: Int,
    val previousDescription: String,
    val nextDescription: String,
    val openDescription: String,
)

/**
 * The selected point under a chart (UI-06): the previous and next arrows (48 dp targets, off at the ends) and between
 * them the value with what it came from and, under it, the date with "Open day"; tapping the middle opens that day.
 * With no point selected ([point] null) the middle says how to select one and the arrows are off.
 */
@Composable
internal fun GraphPointLine(
    point: GraphPointLineState?,
    onStep: (by: Int) -> Unit,
    onOpenDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StepButton(
                previous = true,
                description = point?.previousDescription ?: stringResource(R.string.graph_previous_point),
                enabled = point != null && point.index > 0,
                onClick = { onStep(-1) },
            )
            if (point == null) {
                Text(
                    text = stringResource(R.string.graph_hint_tap),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = Spacing.Sm).testTag(GRAPH_SELECTION_TAG),
                )
            } else {
                SelectedMiddle(point, onOpenDay, Modifier.weight(1f))
            }
            StepButton(
                previous = false,
                description = point?.nextDescription ?: stringResource(R.string.graph_next_point),
                enabled = point != null && point.index < point.count - 1,
                onClick = { onStep(1) },
            )
        }
    }
}

@Composable
private fun StepButton(
    previous: Boolean,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.testTag(if (previous) GRAPH_PREVIOUS_TAG else GRAPH_NEXT_TAG),
    ) {
        Icon(
            if (previous) SetsmithIcons.ChevronLeft else SetsmithIcons.ChevronRight,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun SelectedMiddle(
    point: GraphPointLineState,
    onOpenDay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onOpenDay)
                .semantics(mergeDescendants = true) { contentDescription = point.openDescription }
                .padding(vertical = Spacing.Xs)
                .testTag(GRAPH_OPEN_DAY_TAG),
    ) {
        Text(
            text = point.value,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag(GRAPH_SELECTION_TAG),
        )
        Text(
            text = stringResource(R.string.graph_date_and_open_day, point.date),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }
}
