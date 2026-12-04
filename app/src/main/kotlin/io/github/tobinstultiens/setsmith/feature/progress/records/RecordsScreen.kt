package io.github.tobinstultiens.setsmith.feature.progress.records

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ActualRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecords
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class RecordsTab(
    val title: Int,
) {
    Actual(R.string.records_tab_actual),
    Estimated(R.string.records_tab_estimated),
}

/**
 * The records of one weight-and-reps exercise: the heaviest weight lifted at each rep count ("Actual", a record
 * beaten by the same or more weight at more reps is faded) and 1RM to 15RM derived from the best estimated 1RM
 * ("Estimated"), both limited to the dates chosen at the top. A row of the actual records, faded or not, is a button
 * that calls [onRecordClick] with its rep count, which opens the record history; the estimated rows are not. The
 * menu in the top bar has "Statistics" ([onStatisticsClick]), the way to them until the progress screen has its own
 * tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(
    state: RecordsUiState,
    onBackClick: () -> Unit,
    onStartChange: (LocalDate?) -> Unit,
    onEndChange: (LocalDate?) -> Unit,
    onRecordClick: (reps: Int) -> Unit,
    modifier: Modifier = Modifier,
    onStatisticsClick: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.records_title, state.exerciseName)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { RecordsMenu(onStatisticsClick) },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            DateRangeSection(state.start, state.end, onStartChange, onEndChange)
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                RecordsTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                        text = { Text(stringResource(tab.title)) },
                    )
                }
            }
            if (!state.isLoading) {
                when (RecordsTab.entries[selectedTab]) {
                    RecordsTab.Actual -> ActualRecords(state, onRecordClick)
                    RecordsTab.Estimated -> EstimatedRecordsList(state)
                }
            }
        }
    }
}

/** The overflow menu of the records screen: the exercise's statistics. */
@Composable
private fun RecordsMenu(onStatisticsClick: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.training_menu_statistics)) },
                onClick = {
                    expanded = false
                    onStatisticsClick()
                },
            )
        }
    }
}

@Composable
private fun ActualRecords(
    state: RecordsUiState,
    onRecordClick: (reps: Int) -> Unit,
) {
    val weights = rememberWeightFormatter(state.unitSystem)
    val dates = dateFormat()
    if (state.actual.isEmpty()) {
        Empty(stringResource(R.string.records_empty))
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(state.actual, key = { it.reps }) { record ->
            ActualRow(
                record = record,
                weight = weights.format(record.set.weightKg),
                date = dates.format(record.set.date),
                onClick = { onRecordClick(record.reps) },
            )
        }
    }
}

@Composable
private fun ActualRow(
    record: ActualRecord,
    weight: String,
    date: String,
    onClick: () -> Unit,
) {
    val reps = pluralStringResource(R.plurals.records_actual_row, record.reps, record.reps)
    val historyLabel = pluralStringResource(R.plurals.record_history_trophy_label, record.reps, record.reps)
    val value = stringResource(R.string.records_actual_value, weight, date)
    val faded = stringResource(R.string.records_faded)
    val description =
        buildString {
            append(stringResource(R.string.records_actual_row_description, reps, value))
            if (record.isFaded) append(", ").append(faded)
        }
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .clickable(onClickLabel = historyLabel, role = Role.Button, onClick = onClick)
                    .alpha(if (record.isFaded) FADED_ALPHA else 1f)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = reps,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(text = value, style = MaterialTheme.typography.bodyLarge)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun EstimatedRecordsList(state: RecordsUiState) {
    val estimated = state.estimated
    if (estimated == null) {
        Empty(stringResource(R.string.records_empty_estimated))
        return
    }
    val weights = rememberWeightFormatter(state.unitSystem)
    val labels = unitLabels()
    val locale = LocalLocale.current.platformLocale
    val setFormatter = SetFormatter(state.unitSystem, locale, labels)
    val dates = dateFormat()
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "source") {
            val source = estimated.source
            Column(modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)) {
                Text(
                    text =
                        stringResource(
                            R.string.records_estimated_source,
                            setFormatter.format(source, ExerciseType.WEIGHT_AND_REPS),
                            dates.format(source.date),
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = pluralStringResource(R.plurals.records_cap_note, state.repCap, state.repCap),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        items(estimated.byReps, key = { it.reps }) { line -> EstimatedRow(line, weights.format(line.weightKg)) }
    }
}

@Composable
private fun EstimatedRow(
    line: EstimatedRecord,
    weight: String,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = stringResource(R.string.records_estimated_row, line.reps),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(text = weight, style = MaterialTheme.typography.bodyLarge)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Empty(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun dateFormat(): DateTimeFormatter =
    DateTimeFormatter
        .ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(LocalConfiguration.current.locales[0])

private const val FADED_ALPHA = 0.45f

@PreviewLightDark
@Composable
private fun RecordsScreenPreview() {
    val date = LocalDate.of(2026, 11, 2)
    val set = WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 90.0, reps = 4)
    SetsmithTheme {
        RecordsScreen(
            state =
                RecordsUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
                    unitSystem = UnitSystem.METRIC,
                    actual = listOf(ActualRecord(4, set, isFaded = false), ActualRecord(3, set.copy(reps = 3), true)),
                    estimated = EstimatedRecords(98.19, set, listOf(EstimatedRecord(1, 98.19))),
                ),
            onBackClick = {},
            onStartChange = {},
            onEndChange = {},
            onRecordClick = {},
        )
    }
}
