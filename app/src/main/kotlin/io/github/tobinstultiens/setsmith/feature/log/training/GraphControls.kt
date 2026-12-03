package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The text of each range choice. */
internal fun GraphRange.label(): Int =
    when (this) {
        GraphRange.ONE_MONTH -> R.string.graph_range_1_month
        GraphRange.THREE_MONTHS -> R.string.graph_range_3_months
        GraphRange.SIX_MONTHS -> R.string.graph_range_6_months
        GraphRange.ONE_YEAR -> R.string.graph_range_1_year
        GraphRange.ALL -> R.string.graph_range_all
        GraphRange.CUSTOM -> R.string.graph_range_custom
    }

/**
 * One choice out of [items] as a row of texts that scrolls sideways when it is too wide; the chosen one is on the
 * selected row colour and in the accent colour. Each item is at least 48 dp high.
 */
@Composable
internal fun <T> ChoiceRow(
    items: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { item ->
            val isSelected = item == selected
            Text(
                text = label(item),
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .heightIn(min = Spacing.MinTouchTarget)
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(item) })
                        .padding(horizontal = Spacing.Md)
                        .padding(vertical = Spacing.Md),
            )
        }
    }
}

/** The three options of the graph, each a 48 dp row with a switch. */
@Composable
internal fun GraphOptionsSection(
    options: GraphOptions,
    onChange: (GraphOptions) -> Unit,
) {
    Column {
        OptionRow(stringResource(R.string.graph_option_points), options.showPoints) {
            onChange(options.copy(showPoints = it))
        }
        OptionRow(stringResource(R.string.graph_option_trend), options.showTrendLine) {
            onChange(options.copy(showTrendLine = it))
        }
        OptionRow(stringResource(R.string.graph_option_zero), options.startAtZero) {
            onChange(options.copy(startAtZero = it))
        }
    }
}

@Composable
private fun OptionRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = Spacing.Lg),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

private enum class RangeEnd { START, END }

/** The first and last date of the custom range, each a row that opens a date picker. */
@Composable
internal fun GraphCustomRange(
    start: LocalDate?,
    end: LocalDate?,
    formatter: GraphFormatter,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val any = stringResource(R.string.graph_range_any)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        DateField(
            stringResource(R.string.graph_range_from),
            start?.let(formatter::date) ?: any,
            { picking = RangeEnd.START },
            Modifier.weight(1f),
        )
        DateField(
            stringResource(R.string.graph_range_to),
            end?.let(formatter::date) ?: any,
            { picking = RangeEnd.END },
            Modifier.weight(1f),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    picking?.let { which ->
        RangeDatePicker(
            initial = if (which == RangeEnd.START) start else end,
            onPicked = { if (which == RangeEnd.START) onStartChange(it) else onEndChange(it) },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun DateField(
    label: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.Center,
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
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

@Composable
internal fun rememberGraphFormatter(): GraphFormatter {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    return remember(resources, locale) { GraphFormatter(resources, locale) }
}
