package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryDeletionRules
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryRangeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Delete workout history in bulk (DAT-04). Stateless: everything comes from [state]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteHistoryScreen(
    state: DeleteHistoryUiState,
    actions: DeleteHistoryActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.delete_history_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Paragraph(stringResource(R.string.delete_history_intro))
            ChoiceSection(state, actions)
            CountsSection(state)
            BackupSection(state.automaticBackup, actions.onBackupClick)
            Button(
                onClick = actions.onDeleteClick,
                enabled = state.canDelete,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                        .heightIn(min = Spacing.MinTouchTarget),
            ) { Text(stringResource(R.string.delete_history_action)) }
            Status(state)
        }
    }
    state.confirmation?.let { ConfirmationStep(it, state.typedWord, state.isDeleting, actions) }
}

@Composable
private fun ChoiceSection(
    state: DeleteHistoryUiState,
    actions: DeleteHistoryActions,
) {
    SectionHeader(stringResource(R.string.delete_history_section_choice))
    Column(modifier = Modifier.selectableGroup()) {
        ChoiceRow(R.string.delete_history_choice_all, state.choice == HistoryChoice.ALL) {
            actions.onChoiceSelected(HistoryChoice.ALL)
        }
        ChoiceRow(R.string.delete_history_choice_range, state.choice == HistoryChoice.RANGE) {
            actions.onChoiceSelected(HistoryChoice.RANGE)
        }
        if (state.choice == HistoryChoice.RANGE) {
            PickRow(
                stringResource(R.string.delete_history_range_start),
                state.rangeStart?.let {
                    formatDate(it)
                },
                R.string.delete_history_range_pick,
                actions.onPickStart,
            )
            PickRow(
                stringResource(R.string.delete_history_range_end),
                state.rangeEnd?.let {
                    formatDate(it)
                },
                R.string.delete_history_range_pick,
                actions.onPickEnd,
            )
            val problem = state.rangeProblem
            Paragraph(
                text = stringResource(problem?.let(::rangeProblemText) ?: R.string.delete_history_range_hint),
                isError = problem == HistoryRangeProblem.END_BEFORE_START,
            )
        }
        ChoiceRow(R.string.delete_history_choice_exercise, state.choice == HistoryChoice.EXERCISE) {
            actions.onChoiceSelected(HistoryChoice.EXERCISE)
        }
        if (state.choice == HistoryChoice.EXERCISE) {
            PickRow(
                stringResource(R.string.delete_history_exercise),
                state.exerciseName,
                R.string.delete_history_exercise_pick,
                actions.onPickExercise,
            )
        }
    }
    val covers =
        when (state.choice) {
            HistoryChoice.ALL -> R.string.delete_history_covers_all
            HistoryChoice.RANGE -> R.string.delete_history_covers_range
            HistoryChoice.EXERCISE -> R.string.delete_history_covers_exercise
            null -> null
        }
    covers?.let { Paragraph(stringResource(it)) }
    Paragraph(stringResource(R.string.delete_history_kept))
}

private fun rangeProblemText(problem: HistoryRangeProblem): Int =
    when (problem) {
        HistoryRangeProblem.MISSING_START -> R.string.delete_history_range_missing_start
        HistoryRangeProblem.MISSING_END -> R.string.delete_history_range_missing_end
        HistoryRangeProblem.END_BEFORE_START -> R.string.delete_history_range_end_before_start
    }

@Composable
private fun CountsSection(state: DeleteHistoryUiState) {
    SectionHeader(stringResource(R.string.delete_history_section_counts))
    val counts = state.counts
    when {
        state.scope == null -> Paragraph(stringResource(R.string.delete_history_counts_choose))
        counts == null -> Paragraph(stringResource(R.string.delete_history_counting))
        counts.isEmpty -> Paragraph(stringResource(R.string.delete_history_counts_nothing))
        else -> countLines(counts, state.scope).forEach { Paragraph(it) }
    }
}

@Composable
private fun BackupSection(
    info: AutomaticBackupInfo,
    onBackupClick: () -> Unit,
) {
    SectionHeader(stringResource(R.string.delete_history_section_backup))
    Paragraph(stringResource(R.string.delete_history_backup_hint))
    Text(
        text = stringResource(R.string.delete_history_backup_link),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onBackupClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    )
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    val last = info.lastSuccessAt
    Paragraph(
        when {
            !info.isOn -> stringResource(R.string.delete_history_backup_off)
            last == null -> stringResource(R.string.delete_history_backup_none_yet)
            else -> stringResource(R.string.delete_history_backup_last, formatDateTime(last))
        },
    )
    if (info.isOn) Paragraph(stringResource(R.string.delete_history_backup_rotation))
}

/** The result of the last delete, or the delete running. Announced when it changes. */
@Composable
private fun Status(state: DeleteHistoryUiState) {
    val modifier =
        Modifier
            .fillMaxWidth()
            .padding(Spacing.Lg)
            .semantics { liveRegion = LiveRegionMode.Polite }
    if (state.isDeleting) {
        Column(modifier = modifier) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.delete_history_deleting), style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val text =
        when (val result = state.result ?: return) {
            is DeleteHistoryResult.Deleted -> {
                val removed = result.removed
                stringResource(
                    R.string.delete_history_done,
                    pluralStringResource(R.plurals.delete_history_count_sets, removed.sets, removed.sets),
                    pluralStringResource(
                        R.plurals.delete_history_count_workout_comments,
                        removed.workoutComments,
                        removed.workoutComments,
                    ),
                )
            }

            DeleteHistoryResult.Changed -> {
                stringResource(R.string.delete_history_changed)
            }
        }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color =
            if (state.result is DeleteHistoryResult.Changed) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        modifier = modifier,
    )
}

@PreviewLightDark
@Composable
private fun DeleteHistoryScreenPreview() {
    SetsmithTheme {
        DeleteHistoryScreen(
            state =
                DeleteHistoryUiState(
                    choice = HistoryChoice.RANGE,
                    rangeStart = LocalDate.of(2026, 11, 1),
                    rangeEnd = LocalDate.of(2026, 11, 30),
                    scope = HistoryScope.DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
                    counts = HistoryCounts(sets = 42, setsWithComments = 3, emptiedDays = 9, workoutComments = 2),
                    automaticBackup =
                        AutomaticBackupInfo(
                            isOn = true,
                            lastSuccessAt = Instant.parse("2026-11-30T19:45:00Z"),
                        ),
                ),
            actions = DeleteHistoryActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun DeleteHistoryConfirmationPreview() {
    SetsmithTheme {
        DeleteHistoryScreen(
            state =
                DeleteHistoryUiState(
                    choice = HistoryChoice.ALL,
                    scope = HistoryScope.All,
                    counts = HistoryCounts(sets = 1200, setsWithComments = 40, emptiedDays = 180, workoutComments = 12),
                    confirmation =
                        HistoryConfirmation(
                            HistoryScope.All,
                            HistoryCounts(sets = 1200, setsWithComments = 40, emptiedDays = 180, workoutComments = 12),
                        ),
                    typedWord = "DEL",
                ),
            actions = DeleteHistoryActions(),
        )
    }
}
