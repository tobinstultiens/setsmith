package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDateTime

/**
 * One measurement's screen: its goal (BDY-02), tapped to change it, and its entries, newest first, each with its change from
 * the entry before and the latest with the goal's remaining difference; with actions to open the graph, add an entry and reset the measurement.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementHistoryScreen(
    state: MeasurementHistoryUiState,
    actions: MeasurementHistoryActions,
    modifier: Modifier = Modifier,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var editGoal by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(actions.onBack) },
                actions = {
                    TextButton(onClick = actions.onGraph, enabled = state.unit != null) {
                        Text(stringResource(R.string.body_graph))
                    }
                    IconButton(onClick = actions.onAddEntry, enabled = state.unit != null) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.body_add_entry))
                    }
                    OverflowMenu(stringResource(R.string.body_reset) to { confirmReset = true })
                },
            )
        },
    ) { padding ->
        val unit = state.unit
        if (!state.isLoading && unit != null) {
            HistoryContent(
                state = state,
                unit = unit,
                onGoalClick = { editGoal = true },
                onEntryClick = actions.onEntryClick,
                modifier = Modifier.padding(padding),
            )
            if (editGoal) {
                MeasurementGoalDialog(
                    measurementName = state.name,
                    current = state.goal,
                    suggestedValue = state.entries.firstOrNull()?.value,
                    unit = unit,
                    onSave = { kind, value ->
                        editGoal = false
                        actions.onSetGoal(kind, value)
                    },
                    onDismiss = { editGoal = false },
                )
            }
        }
    }
    if (confirmReset) {
        ConfirmationDialog(
            title = stringResource(R.string.body_reset_title, state.name),
            message = stringResource(R.string.body_reset_message, state.name),
            confirmLabel = stringResource(R.string.body_reset),
            dismissLabel = stringResource(R.string.body_cancel),
            onConfirm = {
                confirmReset = false
                actions.onReset()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

/** The goal row and the entries, newest first, each with its change; the latest carries the remaining difference. */
@Composable
private fun HistoryContent(
    state: MeasurementHistoryUiState,
    unit: ShownUnit,
    onGoalClick: () -> Unit,
    onEntryClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        GoalRow(state.goal, unit, onClick = onGoalClick)
        if (state.entries.isEmpty()) {
            EmptyMessage(stringResource(R.string.body_no_entries))
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(state.entries, key = { _, entry -> entry.id }) { index, entry ->
                    EntryItem(
                        entry = entry,
                        unit = unit,
                        status = if (index == 0) state.status else GoalStatus(),
                        onClick = { onEntryClick(entry.id) },
                    )
                }
            }
        }
    }
}

/** The measurement's goal; tapping it opens the goal dialog. */
@Composable
private fun GoalRow(
    goal: GoalSummary,
    unit: ShownUnit,
    onClick: () -> Unit,
) {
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
            Text(
                text = stringResource(R.string.body_goal),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(text = goalText(goal, unit), style = MaterialTheme.typography.bodyLarge)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EntryItem(
    entry: EntryRow,
    unit: ShownUnit,
    status: GoalStatus,
    onClick: () -> Unit,
) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                ) {
                    Text(text = valueWithUnit(entry.value, unit), style = MaterialTheme.typography.bodyLarge)
                    entry.change?.let { EntryChangeLabel(it, unit, Modifier.padding(start = Spacing.Sm)) }
                }
                status.remaining?.let {
                    Text(
                        text = remainingText(it, unit),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.comment.isNotEmpty()) {
                    Text(
                        text = entry.comment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = dateTimeText(entry.dateTime),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun MeasurementHistoryScreenPreview() {
    SetsmithTheme {
        MeasurementHistoryScreen(
            state =
                MeasurementHistoryUiState(
                    isLoading = false,
                    name = "Body Weight",
                    unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                    entries =
                        listOf(
                            EntryRow(2, 81.5, LocalDateTime.of(2026, 12, 2, 7, 30), "After a run"),
                            EntryRow(1, 82.1, LocalDateTime.of(2026, 11, 25, 7, 45), ""),
                        ),
                    goal = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 79.2),
                    status = GoalStatus(remaining = GoalRemaining.ToGo(2.3, ValueDirection.DOWN)),
                ),
            actions = MeasurementHistoryActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun MeasurementHistoryArrowPreview() {
    SetsmithTheme {
        MeasurementHistoryScreen(
            state =
                MeasurementHistoryUiState(
                    isLoading = false,
                    name = "Waist",
                    unit = ShownUnit(MeasurementUnit.CENTIMETRES),
                    entries =
                        listOf(
                            EntryRow(
                                2,
                                86.0,
                                LocalDateTime.of(2026, 12, 2, 7, 30),
                                "",
                                EntryChange(ValueDirection.UP, 1.0, GoalEffect.AWAY),
                            ),
                            EntryRow(1, 85.0, LocalDateTime.of(2026, 11, 25, 7, 30), ""),
                        ),
                    goal = GoalSummary(MeasurementGoalKind.DECREASE),
                ),
            actions = MeasurementHistoryActions(),
        )
    }
}
