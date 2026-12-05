package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/*
 * The metric dropdown and the options menu of a graph (UI-06), shared by the exercise graphs and the body tracker's
 * graph: one field, full width, beside an options button.
 */

/** Test tags of the options button and of its items. */
internal const val GRAPH_OPTIONS_TAG = "graph_options"
internal const val GRAPH_OPTION_POINTS_TAG = "graph_option_points"
internal const val GRAPH_OPTION_TREND_TAG = "graph_option_trend"
internal const val GRAPH_OPTION_ZERO_TAG = "graph_option_zero"
internal const val GRAPH_OPTION_SHARE_TAG = "graph_option_share"

/** Test tag of the metric field; its items are tagged `graph_metric_item_<text>`. */
internal const val GRAPH_METRIC_TAG = "graph_metric"

/** The test tag of the item with [text] of the dropdown tagged [fieldTag]. */
internal fun dropdownItemTag(
    fieldTag: String,
    text: String,
): String = "${fieldTag}_item_$text"

private val CheckSize = 24.dp
private val FieldLineWidth = 2.dp

/**
 * The row of controls above a chart: the field made by [metric] (given the weight that makes it fill the row) and the
 * options button, which opens a menu with Points, Trend line and Start y axis at zero (checkable) and, with [onShare],
 * the action Share.
 */
@Composable
internal fun GraphControlsRow(
    options: GraphOptions,
    onOptionsChange: (GraphOptions) -> Unit,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
    shareEnabled: Boolean = true,
    metric: @Composable (Modifier) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = Spacing.Lg, end = Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        metric(Modifier.weight(1f))
        GraphOptionsMenu(options, onOptionsChange, onShare, shareEnabled)
    }
}

/**
 * A field that opens a menu of [items], the [selected] one marked: a small [label] above the current item's text and
 * a caret. [description] is what TalkBack reads for the field, for example "Graph: Estimated 1RM, change".
 */
@Composable
internal fun <T> GraphDropdownField(
    label: String,
    description: String,
    items: List<T>,
    selected: T?,
    itemText: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box(modifier = modifier) {
        GraphFieldFace(
            label = label,
            value = selected?.let { itemText(it) }.orEmpty(),
            description = description,
            onClick = { expanded = true },
            modifier = Modifier.testTag(tag),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                val text = itemText(item)
                val isSelected = item == selected
                DropdownMenuItem(
                    text = { Text(text) },
                    leadingIcon = { CheckSlot(isSelected) },
                    onClick = {
                        expanded = false
                        onSelect(item)
                    },
                    modifier =
                        Modifier
                            .semantics { this.selected = isSelected }
                            .testTag(dropdownItemTag(tag, text)),
                )
            }
        }
    }
}

/**
 * A field of the same look that offers no choice (the body tracker's graph shows one measurement): no caret, not
 * clickable, read as "[label]: [value]".
 */
@Composable
internal fun GraphStaticField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GraphFieldFace(label, value, "$label: $value", onClick = null, modifier = modifier)
}

/** The field as drawn: a tinted rounded box with the accent line under it, the label above the value, a caret. */
@Composable
private fun GraphFieldFace(
    label: String,
    value: String,
    description: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val lineColor: Color = MaterialTheme.colorScheme.primary
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .clip(RoundedCornerShape(Spacing.BlockCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .drawBehind {
                    val width = FieldLineWidth.toPx()
                    val y = size.height - width / 2
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), width)
                }.then(
                    if (onClick !=
                        null
                    ) {
                        Modifier.clickable(role = Role.DropdownList, onClick = onClick)
                    } else {
                        Modifier
                    },
                ).semantics { contentDescription = description }
                .padding(start = Spacing.Md, end = Spacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClick != null) {
            Icon(
                SetsmithIcons.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The check of the chosen or switched-on item; an empty slot of the same size for the others, so texts line up. */
@Composable
private fun CheckSlot(visible: Boolean) {
    if (visible) {
        Icon(SetsmithIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    } else {
        Spacer(Modifier.size(CheckSize))
    }
}

/** The options button (Tune) and its menu. A checkable item reads as a checkbox with its state. */
@Composable
private fun GraphOptionsMenu(
    options: GraphOptions,
    onChange: (GraphOptions) -> Unit,
    onShare: (() -> Unit)?,
    shareEnabled: Boolean,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.testTag(GRAPH_OPTIONS_TAG)) {
            Icon(SetsmithIcons.Tune, contentDescription = stringResource(R.string.graph_options_description))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CheckableItem(R.string.graph_option_points, options.showPoints, GRAPH_OPTION_POINTS_TAG) {
                expanded = false
                onChange(options.copy(showPoints = it))
            }
            CheckableItem(R.string.graph_option_trend, options.showTrendLine, GRAPH_OPTION_TREND_TAG) {
                expanded = false
                onChange(options.copy(showTrendLine = it))
            }
            CheckableItem(R.string.graph_option_zero, options.startAtZero, GRAPH_OPTION_ZERO_TAG) {
                expanded = false
                onChange(options.copy(startAtZero = it))
            }
            if (onShare != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.graph_share)) },
                    leadingIcon = { CheckSlot(false) },
                    enabled = shareEnabled,
                    onClick = {
                        expanded = false
                        onShare()
                    },
                    modifier = Modifier.testTag(GRAPH_OPTION_SHARE_TAG),
                )
            }
        }
    }
}

@Composable
private fun CheckableItem(
    label: Int,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { CheckSlot(checked) },
        onClick = { onChange(!checked) },
        modifier =
            Modifier
                .semantics {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(checked)
                }.testTag(tag),
    )
}
