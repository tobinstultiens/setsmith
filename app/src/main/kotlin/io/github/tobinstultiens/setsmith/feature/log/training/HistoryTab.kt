package io.github.tobinstultiens.setsmith.feature.log.training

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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetDetails
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.component.SetRow
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.recordHistoryLabel
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** How many rows before the end of the loaded list the next page is requested. */
private const val LOAD_MORE_DISTANCE = 8

/**
 * The History tab: the past workouts of the exercise, newest first, in pages loaded as the list is scrolled.
 * A read-only state ([HistoryUiState.isReadOnly], the exercise overview) has no selecting, copying or editing; with
 * [onGoToDayClick] each workout's date row has a "Go to day" button that opens that day. With [onRecordClick] the
 * trophy of a record set of a weight-and-reps exercise is a button of its own that opens the record history of the
 * set's rep count (also in the read-only state; not while sets are being selected for a copy); the rest of the row
 * works as before.
 */
@Composable
fun HistoryTab(
    state: HistoryUiState,
    onDateClick: (LocalDate) -> Unit,
    onSetClick: (Long) -> Unit,
    onDetailsDismiss: () -> Unit,
    onEditClick: (Long) -> Unit,
    onSelectToggle: () -> Unit,
    onCopyClick: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    onGoToDayClick: ((LocalDate) -> Unit)? = null,
    onRecordClick: ((reps: Int) -> Unit)? = null,
) {
    when {
        state.isLoading -> {
            HistoryMessage(stringResource(R.string.history_loading), modifier)
        }

        state.isEmpty -> {
            EmptyHistory(modifier)
        }

        else -> {
            Column(modifier = modifier.fillMaxSize()) {
                if (!state.isReadOnly) SelectBar(state.isSelecting, onSelectToggle)
                HistoryList(
                    state = state,
                    listState = listState,
                    onDateClick = onDateClick,
                    onSetClick = onSetClick,
                    onDetailsDismiss = onDetailsDismiss,
                    onEditClick = onEditClick,
                    onLoadMore = onLoadMore,
                    onGoToDayClick = onGoToDayClick,
                    onRecordClick = onRecordClick,
                    modifier = Modifier.weight(1f),
                )
                if (state.isSelecting) CopyBar(state, onCopyClick)
            }
        }
    }
}

@Composable
private fun HistoryList(
    state: HistoryUiState,
    listState: LazyListState,
    onDateClick: (LocalDate) -> Unit,
    onSetClick: (Long) -> Unit,
    onDetailsDismiss: () -> Unit,
    onEditClick: (Long) -> Unit,
    onLoadMore: () -> Unit,
    onGoToDayClick: ((LocalDate) -> Unit)?,
    onRecordClick: ((reps: Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val type = checkNotNull(state.exerciseType)
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val setFormatter = remember(state.unitSystem, locale, labels) { SetFormatter(state.unitSystem, locale, labels) }
    val formatter = remember(state.unitSystem, locale, labels) { HistoryFormatter(state.unitSystem, locale, labels) }
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - LOAD_MORE_DISTANCE
        }
    }
    // Asks again after every page, so a short first page that does not fill the screen keeps loading.
    LaunchedEffect(nearEnd, state.days.size, state.endReached) {
        if (nearEnd && !state.endReached) onLoadMore()
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        state.days.forEach { day ->
            item(key = "day-${day.date}") {
                DayHeader(
                    date = day.date,
                    locale = locale,
                    onClick = { onDateClick(day.date) },
                    onGoToDayClick = onGoToDayClick?.let { goToDay -> { goToDay(day.date) } },
                )
            }
            if (state.totals?.date == day.date) {
                item(key = "totals-${day.date}") { TotalsPanel(state.totals.totals, formatter) }
            }
            items(day.sets, key = { it.set.id }) { numbered ->
                SetItem(
                    numbered = numbered,
                    type = type,
                    state = state,
                    setFormatter = setFormatter,
                    formatter = formatter,
                    onSetClick = onSetClick,
                    onDetailsDismiss = onDetailsDismiss,
                    onEditClick = onEditClick,
                    onRecordClick = onRecordClick,
                )
            }
        }
        if (!state.endReached) {
            item(key = "more") {
                HistoryMessage(
                    stringResource(R.string.history_loading),
                    Modifier.heightIn(min = Spacing.MinTouchTarget),
                )
            }
        }
    }
}

@Composable
private fun SetItem(
    numbered: NumberedSet,
    type: ExerciseType,
    state: HistoryUiState,
    setFormatter: SetFormatter,
    formatter: HistoryFormatter,
    onSetClick: (Long) -> Unit,
    onDetailsDismiss: () -> Unit,
    onEditClick: (Long) -> Unit,
    onRecordClick: ((reps: Int) -> Unit)?,
) {
    val set = numbered.set
    val hasHistory = type == ExerciseType.WEIGHT_AND_REPS && !state.isSelecting
    Column {
        SetRow(
            number = numbered.number,
            summary = setFormatter.format(set, type),
            onClick = { onSetClick(set.id) },
            comment = set.comment.ifEmpty { null },
            isPersonalRecord = state.showRecords && set.isPersonalRecord,
            isSelected = set.id in state.selectedSetIds,
            onRecordClick = onRecordClick?.takeIf { hasHistory }?.let { open -> { open(set.reps) } },
            recordClickLabel = recordHistoryLabel(set.reps),
        )
        if (state.details?.set?.id == set.id) {
            DetailsPanel(
                details = state.details,
                type = type,
                formatter = formatter,
                onEditClick = { onEditClick(set.id) }.takeUnless { state.isReadOnly },
                onDismiss = onDetailsDismiss,
            )
        }
    }
}

@Composable
private fun DayHeader(
    date: LocalDate,
    locale: Locale,
    onClick: () -> Unit,
    onGoToDayClick: (() -> Unit)?,
) {
    val label = stringResource(R.string.history_date_click_label)
    val text = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = Spacing.MinTouchTarget)
                        .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                        .semantics { heading() },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (onGoToDayClick != null) {
                val description = stringResource(R.string.history_go_to_day_description, text)
                TextButton(
                    onClick = onGoToDayClick,
                    modifier =
                        Modifier
                            .heightIn(min = Spacing.MinTouchTarget)
                            .padding(end = Spacing.Sm)
                            .semantics { contentDescription = description },
                ) {
                    Text(stringResource(R.string.history_go_to_day))
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun SelectBar(
    isSelecting: Boolean,
    onSelectToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelecting) {
            Text(
                text = stringResource(R.string.history_select_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = Spacing.Sm),
            )
        }
        TextButton(onClick = onSelectToggle, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(if (isSelecting) R.string.history_select_cancel else R.string.history_select))
        }
    }
}

@Composable
private fun CopyBar(
    state: HistoryUiState,
    onCopyClick: () -> Unit,
) {
    val locale = LocalLocale.current.platformLocale
    val count = state.selectedSetIds.size
    val date =
        (state.copyDate ?: return).format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale),
        )
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Button(
            onClick = onCopyClick,
            enabled = count > 0,
            modifier = Modifier.fillMaxWidth().padding(Spacing.Lg).heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(pluralStringResource(R.plurals.history_copy_action, count, count, date))
        }
    }
}

@Composable
private fun EmptyHistory(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.history_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HistoryMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@PreviewLightDark
@Composable
private fun HistoryTabPreview() {
    val day = LocalDate.of(2026, 11, 28)
    val sets =
        listOf(
            NumberedSet(1, WorkoutSet(id = 1, exerciseId = 1, date = day, weightKg = 80.0, reps = 8)),
            NumberedSet(
                2,
                WorkoutSet(id = 2, exerciseId = 1, date = day, weightKg = 82.5, reps = 6, comment = "Felt easy"),
            ),
        )
    SetsmithTheme {
        HistoryTab(
            state =
                HistoryUiState(
                    isLoading = false,
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    days = listOf(HistoryDay(day, sets)),
                    endReached = true,
                    totals = HistoryTotals(day, WorkoutTotals.of(ExerciseType.WEIGHT_AND_REPS, sets.map { it.set })),
                    details =
                        HistoryDetails(day, 2, sets[1].set, SetDetails(volumeKg = 495.0)),
                    copyDate = LocalDate.of(2026, 12, 2),
                ),
            onDateClick = {},
            onSetClick = {},
            onDetailsDismiss = {},
            onEditClick = {},
            onSelectToggle = {},
            onCopyClick = {},
            onLoadMore = {},
        )
    }
}
