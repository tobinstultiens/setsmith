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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDateTime

/** One measurement's entries, newest first, with actions to add an entry and to reset the measurement. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementHistoryScreen(
    state: MeasurementHistoryUiState,
    onBack: () -> Unit,
    onAddEntry: () -> Unit,
    onEntryClick: (Long) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(state.name) },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconButton(onClick = onAddEntry, enabled = state.unit != null) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.body_add_entry))
                    }
                    OverflowMenu(stringResource(R.string.body_reset) to { confirmReset = true })
                },
            )
        },
    ) { padding ->
        val unit = state.unit
        when {
            state.isLoading || unit == null -> {
                // Nothing until the first state arrives, so an empty message never flashes.
            }

            state.entries.isEmpty() -> {
                EmptyMessage(stringResource(R.string.body_no_entries), Modifier.padding(padding))
            }

            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                    items(state.entries, key = { it.id }) { entry ->
                        EntryItem(entry, unit, onClick = { onEntryClick(entry.id) })
                    }
                }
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
                onReset()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun EntryItem(
    entry: EntryRow,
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
            Column(modifier = Modifier.weight(1f)) {
                Text(text = valueWithUnit(entry.value, unit), style = MaterialTheme.typography.bodyLarge)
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
                ),
            onBack = {},
            onAddEntry = {},
            onEntryClick = {},
            onReset = {},
        )
    }
}
