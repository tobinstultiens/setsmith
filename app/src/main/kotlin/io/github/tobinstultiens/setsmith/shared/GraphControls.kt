package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.ui.component.SegmentedChoice
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/*
 * The range row of a graph, shared by the exercise graphs (PRG-03) and the body tracker's graphs (BDY-02), so both
 * offer the same choices the same way. The metric dropdown and the options menu are in GraphMenus.kt, the point line
 * under the chart in GraphPointLine.kt.
 */

/** Test tags of the range row and the two dates of a custom range. */
internal const val GRAPH_RANGE_TAG = "graph_range"
internal const val GRAPH_RANGE_START_TAG = "graph_range_start"
internal const val GRAPH_RANGE_END_TAG = "graph_range_end"

/** The short text of each range segment. */
internal fun GraphRange.label(): Int =
    when (this) {
        GraphRange.ONE_MONTH -> R.string.graph_range_1m
        GraphRange.THREE_MONTHS -> R.string.graph_range_3m
        GraphRange.SIX_MONTHS -> R.string.graph_range_6m
        GraphRange.ONE_YEAR -> R.string.graph_range_1y
        GraphRange.ALL -> R.string.graph_range_all
        GraphRange.CUSTOM -> R.string.graph_range_custom
    }

/** What TalkBack reads for each range segment. */
internal fun GraphRange.description(): Int =
    when (this) {
        GraphRange.ONE_MONTH -> R.string.graph_range_1_month
        GraphRange.THREE_MONTHS -> R.string.graph_range_3_months
        GraphRange.SIX_MONTHS -> R.string.graph_range_6_months
        GraphRange.ONE_YEAR -> R.string.graph_range_1_year
        GraphRange.ALL -> R.string.graph_range_all
        GraphRange.CUSTOM -> R.string.graph_range_custom
    }

/**
 * The range of a graph: one row of equal segments, 1m 3m 6m 1y All and a calendar segment for a custom range. While
 * the custom range is chosen, its two dates are one line under the row; each is a button that opens a date picker.
 * [formatDate] writes a date.
 */
@Composable
internal fun GraphRangeRow(
    range: GraphRange,
    start: LocalDate?,
    end: LocalDate?,
    formatDate: (LocalDate) -> String,
    onRangeChange: (GraphRange) -> Unit,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
) {
    Column {
        SegmentedChoice(
            options = GraphRange.entries,
            selected = range,
            onSelect = onRangeChange,
            label = { stringResource(it.label()) },
            groupDescription = stringResource(R.string.graph_section_range),
            icon = { if (it == GraphRange.CUSTOM) SetsmithIcons.Calendar else null },
            optionDescription = { stringResource(it.description()) },
            modifier = Modifier.padding(horizontal = Spacing.Lg).testTag(GRAPH_RANGE_TAG),
        )
        if (range == GraphRange.CUSTOM) CustomRangeLine(start, end, formatDate, onStartChange, onEndChange)
    }
}

private enum class RangeEnd { START, END }

/** The first and last date of the custom range on one line, each opening a date picker. */
@Composable
private fun CustomRangeLine(
    start: LocalDate?,
    end: LocalDate?,
    formatDate: (LocalDate) -> String,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val any = stringResource(R.string.graph_range_any)
    val startText = start?.let(formatDate) ?: any
    val endText = end?.let(formatDate) ?: any
    val startDescription = stringResource(R.string.graph_range_start_description, startText)
    val endDescription = stringResource(R.string.graph_range_end_description, endText)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DateButton(startText, startDescription, { picking = RangeEnd.START }, Modifier.testTag(GRAPH_RANGE_START_TAG))
        Text(text = stringResource(R.string.graph_range_until), color = MaterialTheme.colorScheme.onSurfaceVariant)
        DateButton(endText, endDescription, { picking = RangeEnd.END }, Modifier.testTag(GRAPH_RANGE_END_TAG))
    }
    picking?.let { which ->
        RangeDatePicker(
            initial = if (which == RangeEnd.START) start else end,
            onPicked = { if (which == RangeEnd.START) onStartChange(it) else onEndChange(it) },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun DateButton(
    text: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(horizontal = Spacing.Md),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** Material's date picker works in UTC milliseconds; this converts to and from a plain date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDatePicker(
    initial: LocalDate?,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onPicked(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.graph_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}
