package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Test tag of the record history panel. */
const val RECORD_HISTORY_TAG = "record-history"

/** The accessible name of a trophy that opens the record history of [reps] repetitions. */
@Composable
fun recordHistoryLabel(reps: Int): String = pluralStringResource(R.plurals.record_history_trophy_label, reps, reps)

/**
 * The record history panel (a bottom sheet): the sets that were the heaviest at exactly [RecordHistoryUiState.reps]
 * repetitions when they were logged, newest first, each with its date and weight and a "Go to day" button that
 * calls [onGoToDay]. Nothing is shown while the panel is closed. A rep count without any record says so instead of
 * showing an empty list (which a set with a trophy never has, but a records row of an emptied range could).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordHistorySheet(
    state: RecordHistoryUiState,
    onGoToDay: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val reps = state.reps ?: return
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val weights = remember(state.unitSystem, locale, labels) { SetFormatter(state.unitSystem, locale, labels) }
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(RECORD_HISTORY_TAG)) {
        SectionHeader(pluralStringResource(R.plurals.record_history_title, reps, reps))
        Text(
            text =
                when {
                    state.isLoading -> stringResource(R.string.record_history_loading)
                    state.entries.isEmpty() -> pluralStringResource(R.plurals.record_history_empty, reps, reps)
                    else -> stringResource(R.string.record_history_hint)
                },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(state.entries, key = { it.id }) { set ->
                RecordHistoryRow(
                    weight = weights.weight(set.weightKg),
                    date = set.date,
                    dateText = dates.format(set.date),
                    onGoToDay = onGoToDay,
                )
            }
        }
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.padding(horizontal = Spacing.Sm).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(R.string.record_history_close))
        }
    }
}

@Composable
private fun RecordHistoryRow(
    weight: String,
    date: LocalDate,
    dateText: String,
    onGoToDay: (LocalDate) -> Unit,
) {
    val row = stringResource(R.string.record_history_row, weight, dateText)
    val goToDay = stringResource(R.string.record_history_go_to_day_description, dateText)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = Spacing.Lg, end = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text(
                text = row,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(vertical = Spacing.Sm),
            )
            TextButton(
                onClick = { onGoToDay(date) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget).semantics { contentDescription = goToDay },
            ) {
                Text(stringResource(R.string.record_history_go_to_day))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@PreviewLightDark
@Composable
private fun RecordHistorySheetPreview() {
    SetsmithTheme {
        RecordHistorySheet(
            state =
                RecordHistoryUiState(
                    reps = 5,
                    unitSystem = UnitSystem.METRIC,
                    entries =
                        listOf(
                            WorkoutSet(
                                id = 2,
                                exerciseId = 1,
                                date = LocalDate.of(2026, 11, 2),
                                weightKg = 90.0,
                                reps = 5,
                            ),
                            WorkoutSet(
                                id = 1,
                                exerciseId = 1,
                                date = LocalDate.of(2026, 9, 14),
                                weightKg = 80.0,
                                reps = 5,
                            ),
                        ),
                ),
            onGoToDay = {},
            onDismiss = {},
        )
    }
}
