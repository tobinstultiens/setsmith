package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryMatch
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The calendar: a month grid or the list of workouts, the filter with its banner, and the panel of the tapped day.
 * As a date picker it shows only the month grid under the title "Pick a date".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    actions: CalendarActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isPicker) R.string.calendar_title_pick else R.string.calendar_title))
                },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    TextButton(onClick = actions.onTodayClick) { Text(stringResource(R.string.calendar_action_today)) }
                    if (!state.isPicker) OptionsMenu(state, actions)
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (!state.isPicker) {
                ControlsRow(state, actions)
                WorkoutStepRow(state, actions)
                if (state.filter.isActive) FilterBanner(state.filter, actions.onFilterClear)
            }
            when (state.view) {
                // On a small screen the grid and the panel scroll together; the list scrolls by itself.
                CalendarView.MONTH -> {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        MonthContent(state, actions)
                    }
                }

                CalendarView.LIST -> {
                    ListContent(state, actions)
                }
            }
        }
    }
    if (state.filter.isDialogOpen) FilterDialog(state.filter, actions)
}

/** The switch between month and list, and the filter. */
@Composable
private fun ControlsRow(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val showList = state.view == CalendarView.MONTH
        TextButton(
            onClick = { actions.onViewChange(if (showList) CalendarView.LIST else CalendarView.MONTH) },
            modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
        ) {
            Text(stringResource(if (showList) R.string.calendar_show_list else R.string.calendar_show_month))
        }
        TextButton(onClick = actions.onFilterClick, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(R.string.calendar_filter))
        }
    }
}

/** Shows that a filter limits the calendar, what it is, and clears it in one tap. */
@Composable
private fun FilterBanner(
    filter: CalendarFilterUi,
    onClear: () -> Unit,
) {
    val summary = filterSummary(filter)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { stateDescription = summary }
                .padding(start = Spacing.Lg, end = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.Xs)) {
            Text(
                text = stringResource(R.string.calendar_filter_active),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = summary, style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = onClear, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
            Text(stringResource(R.string.calendar_filter_clear))
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun filterSummary(filter: CalendarFilterUi): String {
    val parts = mutableListOf<String>()
    if (filter.selectedCategoryNames.isNotEmpty()) {
        val names = filter.selectedCategoryNames.joinToString(", ")
        parts +=
            stringResource(
                if (filter.categoryMatch == CategoryMatch.ALL) {
                    R.string.calendar_filter_summary_categories_all
                } else {
                    R.string.calendar_filter_summary_categories_any
                },
                names,
            )
    }
    filter.selectedExercise?.let { exercise ->
        val criteria = mutableListOf(exercise.name)
        if (filter.showWeight && filter.weightText.isNotBlank()) {
            criteria +=
                stringResource(
                    R.string.calendar_filter_summary_criterion_weight,
                    filter.weightText,
                    weightUnitLabel(filter.weightUnit),
                )
        }
        if (filter.showReps && filter.repsText.isNotBlank()) {
            criteria += stringResource(R.string.calendar_filter_summary_criterion_reps, filter.repsText)
        }
        parts += criteria.joinToString(", ")
    }
    return parts.joinToString(" + ")
}

/** The overflow menu with the display options, shown as checkable entries. */
@Composable
private fun OptionsMenu(
    state: CalendarUiState,
    actions: CalendarActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.calendar_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val options = state.options
            if (state.view == CalendarView.MONTH) {
                OptionItem(R.string.calendar_option_one_dot, options.oneDot, actions.onOneDotChange)
            } else {
                OptionItem(R.string.calendar_option_list_dots, options.listShowDots, actions.onListShowDotsChange)
                OptionItem(
                    R.string.calendar_option_list_category_names,
                    options.listShowCategoryNames,
                    actions.onListShowCategoryNamesChange,
                )
                OptionItem(R.string.calendar_option_list_sets, options.listShowSets, actions.onListShowSetsChange)
            }
        }
    }
}

@Composable
private fun OptionItem(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Checkbox(checked = checked, onCheckedChange = null) },
        onClick = { onChange(!checked) },
    )
}

/** The month name with its year in the device language, "December 2026". */
@Composable
internal fun monthTitle(month: YearMonth): String {
    val locale = LocalConfiguration.current.locales[0]
    return month.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
}

/** "3 workouts" for the header. */
@Composable
internal fun workoutCountText(count: Int): String = pluralStringResource(R.plurals.calendar_workout_count, count, count)

/** The header: previous arrow, the title and count, next arrow. */
@Composable
internal fun CalendarHeader(
    title: String,
    count: Int,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onPrevious != null) {
            IconButton(onClick = onPrevious) {
                Icon(SetsmithIcons.ChevronLeft, contentDescription = stringResource(R.string.calendar_previous_month))
            }
        }
        Column(
            modifier = Modifier.weight(1f).heightIn(min = Spacing.MinTouchTarget).padding(vertical = Spacing.Xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = workoutCountText(count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onNext != null) {
            IconButton(onClick = onNext) {
                Icon(SetsmithIcons.ChevronRight, contentDescription = stringResource(R.string.calendar_next_month))
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@PreviewLightDark
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        CalendarScreen(
            state =
                CalendarUiState(
                    isPicker = false,
                    month = YearMonth.of(2026, 12),
                    today = today,
                    selectedDate = today,
                    isLoading = false,
                    workoutCount = 2,
                    dots =
                        mapOf(
                            today to
                                DayDotsUi(listOf(0xFFE53935.toInt(), 0xFF1E88E5.toInt()), 0, listOf("Chest", "Back")),
                            today.minusDays(3) to DayDotsUi(listOf(0xFF6D4C41.toInt()), 0, listOf("Legs")),
                        ),
                    panel = DayPanelUi(today, emptyList(), "Short on time."),
                ),
            actions = CalendarActions(),
        )
    }
}
