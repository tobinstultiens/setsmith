package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The routines by name, each with its notes and number of days; "New routine" in the top bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineListScreen(
    state: RoutineListUiState,
    actions: RoutineListActions,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.destination_routines)) },
                navigationIcon = { BackButton(actions.onBack) },
                actions = {
                    IconButton(onClick = actions.onAdd) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.routines_add))
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> {
                Unit
            }

            state.routines.isEmpty() -> {
                EmptyMessage(stringResource(R.string.routines_empty), Modifier.padding(padding))
            }

            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                    items(state.routines, key = { it.id }) { routine ->
                        RoutineItem(routine, onClick = { actions.onRoutineClick(routine.id) })
                    }
                }
            }
        }
    }
    state.draft?.let { draft ->
        RoutineEditorDialog(
            draft = draft,
            onNameChange = actions.onNameChange,
            onNotesChange = actions.onNotesChange,
            onSave = actions.onSave,
            onDismiss = actions.onDismissDraft,
        )
    }
}

@Composable
private fun RoutineItem(
    routine: RoutineRow,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            Text(routine.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                pluralStringResource(R.plurals.routine_day_count, routine.dayCount, routine.dayCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (routine.notes.isNotEmpty()) {
                Text(
                    routine.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun RoutineListScreenPreview() {
    SetsmithTheme {
        RoutineListScreen(
            state =
                RoutineListUiState(
                    isLoading = false,
                    routines =
                        listOf(
                            RoutineRow(1, "Push / Pull / Legs", "", 3),
                            RoutineRow(2, "Upper / Lower", "Deload every fourth week.", 2),
                        ),
                ),
            actions = RoutineListActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun RoutineListScreenEmptyPreview() {
    SetsmithTheme {
        RoutineListScreen(state = RoutineListUiState(isLoading = false), actions = RoutineListActions())
    }
}
