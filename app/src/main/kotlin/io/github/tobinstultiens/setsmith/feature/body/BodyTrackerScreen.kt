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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalArrow
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDateTime

/** The body tracker: the enabled measurements with their latest value. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyTrackerScreen(
    state: BodyTrackerUiState,
    onBack: () -> Unit,
    onMeasurementClick: (Long) -> Unit,
    onManageClick: () -> Unit,
    onHistoryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.destination_body_tracker)) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TextButton(onClick = onHistoryClick) { Text(stringResource(R.string.body_history)) }
                    OverflowMenu(stringResource(R.string.body_manage_measurements) to onManageClick)
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> {
                // Nothing until the first state arrives, so an empty message never flashes.
            }

            state.measurements.isEmpty() -> {
                EmptyMessage(stringResource(R.string.body_none_enabled), Modifier.padding(padding))
            }

            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                    items(state.measurements, key = { it.id }) { row ->
                        TrackedMeasurementItem(row, onClick = { onMeasurementClick(row.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackedMeasurementItem(
    row: TrackedMeasurementRow,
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
                Text(text = row.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text =
                        row.latest?.let { dateTimeText(it.dateTime) } ?: stringResource(R.string.body_no_entries_short),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            row.latest?.let { LatestValueWithStatus(valueWithUnit(it.value, row.unit), row.status, row.unit) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun BodyTrackerScreenPreview() {
    SetsmithTheme {
        BodyTrackerScreen(
            state =
                BodyTrackerUiState(
                    isLoading = false,
                    measurements =
                        listOf(
                            TrackedMeasurementRow(
                                1,
                                "Body Weight",
                                ShownUnit(MeasurementUnit.KILOGRAMS),
                                EntryRow(1, 81.5, LocalDateTime.of(2026, 12, 2, 7, 30), ""),
                                GoalStatus(arrow = GoalArrow(ValueDirection.DOWN, towardsGoal = true)),
                            ),
                            TrackedMeasurementRow(2, "Body Fat", ShownUnit(MeasurementUnit.PERCENT), null),
                        ),
                ),
            onBack = {},
            onMeasurementClick = {},
            onManageClick = {},
            onHistoryClick = {},
        )
    }
}
