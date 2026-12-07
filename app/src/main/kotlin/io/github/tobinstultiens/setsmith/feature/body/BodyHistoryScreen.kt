package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tags of the combined history: its list and the filter. */
internal const val BODY_HISTORY_LIST_TAG = "body_history_list"
internal const val BODY_HISTORY_FILTER_TAG = "body_history_filter"

/** The callbacks of the combined history. */
data class BodyHistoryActions(
    val onEntryClick: (measurementId: Long, entryId: Long) -> Unit = { _, _ -> },
    val onMeasurementChange: (Long?) -> Unit = {},
    val onShowAllDates: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
)

/**
 * The History tab: the entries of all measurements under date headers, newest date first, each with its change; a
 * filter narrows it to one measurement, and a single date (from the graph) limits it to that day.
 */
@Composable
fun BodyHistoryScreen(
    state: BodyHistoryUiState,
    actions: BodyHistoryActions,
    modifier: Modifier = Modifier,
) {
    if (!state.isLoading) {
        Column(modifier = modifier.fillMaxSize()) {
            FilterRow(state, actions.onMeasurementChange)
            state.date?.let { DateRow(it, actions.onShowAllDates) }
            if (state.days.isEmpty()) {
                EmptyMessage(stringResource(R.string.body_history_empty))
            } else {
                HistoryList(state, actions)
            }
        }
    }
}

@Composable
private fun HistoryList(
    state: BodyHistoryUiState,
    actions: BodyHistoryActions,
) {
    val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(currentLocale())
    val listState = rememberLazyListState()
    ScrollToNewest(state, listState)
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag(BODY_HISTORY_LIST_TAG)) {
        for (day in state.days) {
            item(key = "day-${day.date}") { SectionHeader(day.date.format(dateFormat)) }
            items(day.rows, key = { "entry-${it.entryId}" }) { row ->
                HistoryItem(row, onClick = { actions.onEntryClick(row.measurementId, row.entryId) })
            }
        }
        if (state.hasMore) {
            // Composed only when the end of the list is reached; a longer list moves it, which asks for the next page.
            item(key = "more-${state.days.sumOf { it.rows.size }}") {
                LaunchedEffect(Unit) { actions.onLoadMore() }
            }
        }
    }
}

/**
 * Scrolls to the top when an entry has become the newest one (it is saved while the list is away or shown), so that it
 * is seen without scrolling by hand. An older entry, an edit or another page of the list does not move it: only the
 * entry at the top changing does, and the first time the list is shown (or restored) it stays where it is.
 */
@Composable
private fun ScrollToNewest(
    state: BodyHistoryUiState,
    listState: LazyListState,
) {
    val newest =
        state.days
            .firstOrNull()
            ?.rows
            ?.firstOrNull()
            ?.entryId
    var shown by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(newest) {
        if (shown != null && newest != null && newest != shown) listState.scrollToItem(0)
        shown = newest
    }
}

/** "Measurement: All measurements", tapped to choose one measurement or all. */
@Composable
private fun FilterRow(
    state: BodyHistoryUiState,
    onChange: (Long?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val all = stringResource(R.string.body_history_filter_all)
    val selected = state.filters.firstOrNull { it.id == state.selectedMeasurementId }
    Column {
        Box {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.DropdownList) { expanded = true }
                        .heightIn(min = Spacing.MinTouchTarget)
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                        .semantics(mergeDescendants = true) {}
                        .testTag(BODY_HISTORY_FILTER_TAG),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.body_history_filter_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                Text(text = selected?.name ?: all, style = MaterialTheme.typography.bodyLarge)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text(all) },
                    onClick = {
                        expanded = false
                        onChange(null)
                    },
                )
                for (option in state.filters) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (option.isEnabled) {
                                    option.name
                                } else {
                                    stringResource(R.string.body_history_filter_hidden, option.name)
                                },
                            )
                        },
                        onClick = {
                            expanded = false
                            onChange(option.id)
                        },
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The single date the list is limited to, with a button to list all dates. */
@Composable
private fun DateRow(
    date: LocalDate,
    onShowAll: () -> Unit,
) {
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale())
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = stringResource(R.string.body_history_date, date.format(format)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onShowAll) { Text(stringResource(R.string.body_history_all_dates)) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun HistoryItem(
    row: HistoryRow,
    onClick: () -> Unit,
) {
    val time = row.dateTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale()))
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                ) {
                    Text(text = valueWithUnit(row.value, row.unit), style = MaterialTheme.typography.bodyLarge)
                    row.change?.let { EntryChangeLabel(it, row.unit) }
                }
                if (row.comment.isNotEmpty()) {
                    Text(
                        text = row.comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = time,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun BodyHistoryScreenPreview() {
    val weight = ShownUnit(MeasurementUnit.KILOGRAMS)
    SetsmithTheme {
        BodyHistoryScreen(
            state =
                BodyHistoryUiState(
                    isLoading = false,
                    filters =
                        listOf(
                            HistoryFilterOption(1, "Body Weight", true),
                            HistoryFilterOption(2, "Waist", true),
                        ),
                    days =
                        listOf(
                            HistoryDay(
                                LocalDate.of(2026, 12, 2),
                                listOf(
                                    HistoryRow(
                                        3,
                                        1,
                                        "Body Weight",
                                        weight,
                                        81.5,
                                        LocalDateTime.of(2026, 12, 2, 7, 30),
                                        "After a run",
                                        EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS),
                                    ),
                                    HistoryRow(
                                        4,
                                        2,
                                        "Waist",
                                        ShownUnit(MeasurementUnit.CENTIMETRES),
                                        86.0,
                                        LocalDateTime.of(2026, 12, 2, 7, 35),
                                        "",
                                        EntryChange(null, 0.0, GoalEffect.NEUTRAL),
                                    ),
                                ),
                            ),
                        ),
                ),
            actions = BodyHistoryActions(),
        )
    }
}
