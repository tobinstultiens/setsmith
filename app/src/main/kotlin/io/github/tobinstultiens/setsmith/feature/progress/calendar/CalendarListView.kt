package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Tag of the list of workouts, for tests. */
internal const val WORKOUT_LIST_TAG = "calendar-workout-list"

/** The list view: the number of workouts shown, the workouts newest first, and below them the panel of the tapped one. */
@Composable
internal fun ColumnScope.ListContent(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    CalendarHeader(
        title = stringResource(R.string.calendar_title),
        count = state.workoutCount,
        onPrevious = null,
        onNext = null,
    )
    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (state.entries.isEmpty() && !state.hasEarlier) {
            if (!state.isLoading) {
                Text(
                    text = stringResource(R.string.calendar_list_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(Spacing.Lg),
                )
            }
        } else {
            val listState = rememberLazyListState()
            // A workout reached with the previous or next workout control is scrolled into view when it is not.
            LaunchedEffect(state.selectedDate, state.entries.size) {
                val index = state.entries.indexOfFirst { it.date == state.selectedDate }
                if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
                    listState.scrollToItem(index)
                }
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize().testTag(WORKOUT_LIST_TAG)) {
                items(state.entries, key = { it.date.toString() }) { entry ->
                    EntryRow(entry, state, onClick = { actions.onDayClick(entry.date) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (state.hasEarlier) {
                    item(key = "load-earlier") {
                        TextButton(
                            onClick = actions.onLoadEarlier,
                            modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
                        ) {
                            Text(stringResource(R.string.calendar_list_load_earlier))
                        }
                    }
                }
            }
        }
    }
    if (state.panel != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DayPanelSection(state, actions, scrollable = true, modifier = Modifier.heightIn(max = PanelMaxHeight))
    }
}

private val PanelMaxHeight = 300.dp

@Composable
private fun EntryRow(
    entry: CalendarEntryUi,
    state: CalendarUiState,
    onClick: () -> Unit,
) {
    val options = state.options
    val isSelected = entry.date == state.selectedDate
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(vertical = Spacing.Sm),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.Lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text(
                text = longDate(entry.date),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (options.listShowDots) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    modifier = Modifier.semantics {},
                ) {
                    for (color in entry.dots.colors) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .testTag("calendar-list-dot-${entry.date}"),
                        )
                    }
                }
            }
        }
        if (options.listShowCategoryNames && entry.dots.categoryNames.isNotEmpty()) {
            Text(
                text = entry.dots.categoryNames.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg),
            )
        }
        if (options.listShowSets) ExerciseSets(entry.exercises)
    }
}
