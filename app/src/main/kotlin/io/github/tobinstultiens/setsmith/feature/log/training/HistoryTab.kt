package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.calc.SetDetails
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnWidths
import io.github.tobinstultiens.setsmith.core.ui.component.SetColumnsRow
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.recordHistoryLabel
import io.github.tobinstultiens.setsmith.shared.rememberColumnFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate

/** How many rows before the end of the loaded list the next page is requested. */
private const val LOAD_MORE_DISTANCE = 8

/**
 * What the History tab can ask for. The actions with a nullable callback are null where there is no such action: the
 * day's "View workout" ([onGoToDayClick]), "Edit sets" and "Copy sets", a set's "Copy", and the record history.
 */
class HistoryActions(
    val onDateClick: (LocalDate) -> Unit = {},
    val onSetClick: (Long) -> Unit = {},
    val onSetLongClick: (Long) -> Unit = {},
    val onSelectionCancel: () -> Unit = {},
    val onDetailsDismiss: () -> Unit = {},
    val onEditClick: (Long) -> Unit = {},
    val onCopyClick: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onGoToDayClick: ((LocalDate) -> Unit)? = null,
    val onEditDayClick: ((LocalDate) -> Unit)? = null,
    val onCopyDayClick: ((LocalDate) -> Unit)? = null,
    val onCopySetClick: ((Long) -> Unit)? = null,
    val onRecordClick: ((reps: Int) -> Unit)? = null,
)

/**
 * The History tab: the past workouts of the exercise, newest first, in pages loaded as the list is scrolled. Each
 * day has a [DayHeader] (weekday and date, its totals, a tap opens the day's totals and its actions
 * in a panel under it: "View workout", "Edit sets" and "Copy sets" where [HistoryActions] has them) and its sets as touch [SetColumnsRow]s like the Track tab's, a set's comment
 * under its row. Tapping a set shows its details with "Edit set" and "Copy"; pressing and holding one starts selecting sets to
 * copy (a [SelectionBar] with the count, "Copy" and a cancel; Back cancels; TalkBack has "Select" on a set). A
 * read-only state ([HistoryUiState.isReadOnly], the exercise overview) has no selecting, copying or editing. With
 * [HistoryActions.onRecordClick] the trophy of a record set of a weight-and-reps exercise is a button of its own that
 * opens the record history of the set's rep count (also in the read-only state; not while selecting).
 */
@Composable
fun HistoryTab(
    state: HistoryUiState,
    actions: HistoryActions,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    // Back ends the selection before it leaves the screen.
    BackHandler(enabled = state.isSelecting, onBack = actions.onSelectionCancel)
    when {
        state.isLoading -> {
            HistoryMessage(stringResource(R.string.history_loading), modifier)
        }

        state.isEmpty -> {
            EmptyHistory(modifier)
        }

        else -> {
            Column(modifier = modifier.fillMaxSize()) {
                if (state.isSelecting) {
                    SelectionBar(
                        count = state.selectedSetIds.size,
                        copyDate = state.copyDate,
                        onCopyClick = actions.onCopyClick,
                        onCancelClick = actions.onSelectionCancel,
                    )
                }
                HistoryList(state, actions, listState, Modifier.weight(1f))
            }
        }
    }
}

/**
 * The column widths of the History list, one list for all loaded days: with the marks' column while "Track effort" is
 * on and a set has an effort, or a set is a drop, and knowing the texts of all its sets so every row fits its values
 * alike (issue 173).
 */
@Composable
private fun historyColumnWidths(
    type: ExerciseType,
    state: HistoryUiState,
    formatter: SetColumnFormatter,
): SetColumnWidths {
    val hasEffort = state.showEffort && state.days.any { day -> day.sets.any { it.set.effort != null } }
    val hasDrop = state.days.any { day -> day.sets.any { it.isDrop } }
    return remember(type, hasEffort, hasDrop, state.days, formatter) {
        SetColumnWidths
            .of(SetColumns.kindsOf(type))
            .withMarks(hasEffort, hasDrop)
            .withTexts(state.days.flatMap { day -> day.sets.map { formatter.format(SetColumns.of(it.set, type)) } })
    }
}

@Composable
private fun HistoryList(
    state: HistoryUiState,
    actions: HistoryActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val type = checkNotNull(state.exerciseType)
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val formatter = remember(state.unitSystem, locale, labels) { HistoryFormatter(state.unitSystem, locale, labels) }
    val columnFormatter = rememberColumnFormatter(state.unitSystem)
    val columns = historyColumnWidths(type, state, columnFormatter)
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - LOAD_MORE_DISTANCE
        }
    }
    // Asks again after every page, so a short first page that does not fill the screen keeps loading.
    LaunchedEffect(nearEnd, state.days.size, state.endReached) {
        if (nearEnd && !state.endReached) actions.onLoadMore()
    }
    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        state.days.forEach { day ->
            item(key = "day-${day.date}") {
                DayHeader(
                    title = dayTitle(day.date, locale, state.currentYear),
                    summary = daySummary(day.totals, formatter),
                    onClick = { actions.onDateClick(day.date) },
                )
            }
            state.totals?.takeIf { it.date == day.date }?.let { open ->
                item(key = "totals-${day.date}") {
                    DayTotalsPanel(open, dayTitle(open.date, locale, state.currentYear), formatter, actions)
                }
            }
            items(day.sets, key = { it.set.id }) { numbered ->
                SetItem(
                    numbered = numbered,
                    type = type,
                    state = state,
                    columns = TrackColumns(type, columns, columnFormatter),
                    formatter = formatter,
                    actions = actions,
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
private fun DayTotalsPanel(
    open: HistoryTotals,
    title: String,
    formatter: HistoryFormatter,
    actions: HistoryActions,
) {
    TotalsPanel(
        title = title,
        totals = open.totals,
        formatter = formatter,
        onViewClick = actions.onGoToDayClick?.let { view -> { view(open.date) } },
        onEditClick = actions.onEditDayClick?.let { edit -> { edit(open.date) } },
        onCopyClick = actions.onCopyDayClick?.let { copy -> { copy(open.date) } },
        onDismiss = { actions.onDateClick(open.date) },
    )
}

/**
 * One set of a day: a touch row in the Track tab's columns (the comment marker only when the set has a comment, its
 * text under the row), and under it the details panel when this set's details are open.
 */
@Composable
private fun SetItem(
    numbered: NumberedSet,
    type: ExerciseType,
    state: HistoryUiState,
    columns: TrackColumns,
    formatter: HistoryFormatter,
    actions: HistoryActions,
) {
    val set = numbered.set
    val canSelect = !state.isReadOnly
    val selectLabel = stringResource(R.string.history_select_action)
    val hasHistory = type == ExerciseType.WEIGHT_AND_REPS && !state.isSelecting
    Column {
        SetColumnsRow(
            texts = columns.formatter.format(SetColumns.of(set, columns.type)),
            widths = columns.widths,
            number = numbered.number,
            comment = set.comment.ifEmpty { null },
            showComment = true,
            isPersonalRecord = state.showRecords && set.isPersonalRecord,
            effort = set.effort.takeIf { state.showEffort },
            isDrop = numbered.isDrop,
            // A drop is selected with its set (EFF-03).
            isSelected = set.id in state.selectedSetIds || (numbered.isDrop && set.parentSetId in state.selectedSetIds),
            onClick = { actions.onSetClick(set.id) },
            // Without selecting (the overview) a long press is swallowed: it must not count as a click.
            onLongClick = if (canSelect) ({ actions.onSetLongClick(set.id) }) else ({}),
            onLongClickLabel = selectLabel.takeIf { canSelect },
            onRecordClick = actions.onRecordClick?.takeIf { hasHistory }?.let { open -> { open(set.reps) } },
            recordClickLabel = recordHistoryLabel(set.reps),
            contentModifier =
                if (canSelect && !state.isSelecting) {
                    Modifier.semantics {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(selectLabel) {
                                    actions.onSetLongClick(set.id)
                                    true
                                },
                            )
                    }
                } else {
                    Modifier
                },
        )
        if (state.details?.set?.id == set.id) {
            DetailsPanel(
                details = state.details,
                type = type,
                formatter = formatter,
                onEditClick = { actions.onEditClick(set.id) }.takeUnless { state.isReadOnly },
                onCopyClick = actions.onCopySetClick?.takeUnless { state.isReadOnly }?.let { copy -> { copy(set.id) } },
                onDismiss = actions.onDetailsDismiss,
            )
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
                    days =
                        listOf(
                            HistoryDay(day, sets, WorkoutTotals.of(ExerciseType.WEIGHT_AND_REPS, sets.map { it.set })),
                        ),
                    endReached = true,
                    isSelecting = true,
                    selectedSetIds = setOf(2),
                    copyDate = LocalDate.of(2026, 12, 2),
                ),
            actions = HistoryActions(),
        )
    }
}
