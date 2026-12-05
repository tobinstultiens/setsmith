package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.WithAppFirstDayOfWeek
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * One choice out of [items] as a row of texts that scrolls sideways when it is too wide; the chosen one is on the
 * selected row colour and in the accent colour. Each item is at least 48 dp high.
 */
@Composable
internal fun <T> ChoiceRow(
    items: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { item ->
            val isSelected = item == selected
            ChoiceText(
                text = label(item),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                modifier =
                    Modifier.selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelect(item) },
                    ),
            )
        }
    }
}

/** Several of [items] chosen at once, such as the years of the comparison; each is ticked or unticked by a tap. */
@Composable
internal fun <T> MultiChoiceRow(
    items: List<T>,
    selected: Collection<T>,
    label: (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { item ->
            val isSelected = item in selected
            ChoiceText(
                text = label(item),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                modifier =
                    Modifier.toggleable(
                        value = isSelected,
                        role = Role.Checkbox,
                        onValueChange = { onToggle(item) },
                    ),
            )
        }
    }
}

@Composable
private fun ChoiceText(
    text: String,
    color: Color,
    background: Color,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier =
            modifier
                .heightIn(min = Spacing.MinTouchTarget)
                .background(background)
                .padding(horizontal = Spacing.Md, vertical = Spacing.Md),
    )
}

/** A small heading above a group of controls. */
@Composable
internal fun ControlTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = Spacing.Lg, end = Spacing.Lg, top = Spacing.Sm),
    )
}

/** The arrows to the previous and the next period with the period's title between them. */
@Composable
internal fun PeriodNavigator(
    title: String,
    hasNext: Boolean,
    onStep: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
    ) {
        IconButton(onClick = { onStep(-1) }) {
            Icon(SetsmithIcons.ChevronLeft, contentDescription = stringResource(R.string.analysis_previous_period))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { onStep(1) }, enabled = hasNext) {
            Icon(SetsmithIcons.ChevronRight, contentDescription = stringResource(R.string.analysis_next_period))
        }
    }
}

private enum class RangeEnd { START, END }

/** The first and last date of a custom range, each a field that opens a date picker. */
@Composable
internal fun CustomRange(
    start: LocalDate?,
    end: LocalDate?,
    formatter: AnalysisFormatter,
    onStartChange: (LocalDate) -> Unit,
    onEndChange: (LocalDate) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf<RangeEnd?>(null) }
    val any = stringResource(R.string.analysis_range_any)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        DateField(
            stringResource(R.string.analysis_range_from),
            start?.let(formatter::date) ?: any,
            { picking = RangeEnd.START },
            Modifier.weight(1f),
        )
        DateField(
            stringResource(R.string.analysis_range_to),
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
@Composable
private fun RangeDatePicker(
    initial: LocalDate?,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    WithAppFirstDayOfWeek { RangeDatePickerContent(initial = initial, onPicked = onPicked, onDismiss = onDismiss) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDatePickerContent(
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
            ) { Text(stringResource(R.string.analysis_date_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}

/** A plain message in the middle of the free space, for an empty period. */
@Composable
internal fun AnalysisMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().padding(Spacing.Xl), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun OpenCategoryHeader(category: CategoryUi) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
    ) {
        CategoryMarker(Color(category.color))
        Spacer(Modifier.width(Spacing.Sm))
        Text(
            text = stringResource(R.string.analysis_exercises_of, category.name),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
