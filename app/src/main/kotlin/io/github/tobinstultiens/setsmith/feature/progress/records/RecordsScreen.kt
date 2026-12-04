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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ActualRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecord
import io.github.tobinstultiens.setsmith.core.domain.calc.EstimatedRecords
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SegmentedChoice
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The two views of the records tab. */
private enum class RecordsView(
    val title: Int,
) {
    Actual(R.string.records_tab_actual),
    Estimated(R.string.records_tab_estimated),
}

/** The test tag of the actual record of [reps] reps. */
internal fun actualRecordTag(reps: Int) = "record-row-$reps"

/**
 * The records tab of one weight-and-reps exercise's progress screen: Actual or Estimated in a segmented choice at the
 * top, then one row per rep count. In "Actual" a row shows the rep count at the start, the heaviest weight lifted at
 * it with its unit right-aligned, the date, and the record mark; a record that the same weight at more reps matches or
 * beats is shown subdued, without the mark, and TalkBack is told why. A row is a button that calls [onRecordClick]
 * with its rep count, which opens the record history. "Estimated" lists 1RM to 15RM derived from the best estimated
 * 1RM. Both are limited to the dates of the range, which [rangeOpen] shows as a dialog ([onRangeDismiss] closes it).
 */
@Composable
fun RecordsTab(
    state: RecordsUiState,
    rangeOpen: Boolean,
    onRangeDismiss: () -> Unit,
    onStartChange: (LocalDate?) -> Unit,
    onEndChange: (LocalDate?) -> Unit,
    onRecordClick: (reps: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var view by rememberSaveable { mutableStateOf(RecordsView.Actual) }
    Column(modifier = modifier.fillMaxSize()) {
        SegmentedChoice(
            options = RecordsView.entries,
            selected = view,
            onSelect = { view = it },
            label = { stringResource(it.title) },
            modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
            groupDescription = stringResource(R.string.records_kind_group),
        )
        if (!state.isLoading) {
            when (view) {
                RecordsView.Actual -> ActualRecords(state, onRecordClick)
                RecordsView.Estimated -> EstimatedRecordsList(state)
            }
        }
    }
    if (rangeOpen) DateRangeDialog(state.start, state.end, onStartChange, onEndChange, onRangeDismiss)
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
            ActualRow(record, weights, dates.format(record.set.date), onClick = { onRecordClick(record.reps) })
        }
        item(key = "hint") {
            Text(
                text = stringResource(R.string.records_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            )
        }
    }
}

/** The weight in 20 sp with its unit in small type after it, as in the set columns. */
@Composable
private fun weightWithUnit(
    weights: WeightFormatter,
    kilograms: Double,
) = buildAnnotatedString {
    withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium)) { append(weights.number(kilograms)) }
    withStyle(SpanStyle(fontSize = 12.sp)) { append(" ${weights.unit}") }
}

/**
 * One actual record, at least 64 dp high: rep count, weight with unit and date right-aligned, the record mark (not on
 * a subdued record, which carries its reason in its TalkBack description) and a chevron.
 */
@Composable
private fun ActualRow(
    record: ActualRecord,
    weights: WeightFormatter,
    date: String,
    onClick: () -> Unit,
) {
    val reps = pluralStringResource(R.plurals.records_actual_row, record.reps, record.reps)
    val historyLabel = pluralStringResource(R.plurals.record_history_trophy_label, record.reps, record.reps)
    val value = stringResource(R.string.records_actual_value, weights.format(record.set.weightKg), date)
    val description =
        buildString {
            append(stringResource(R.string.records_actual_row_description, reps, value))
            if (record.isFaded) append(", ").append(stringResource(R.string.records_faded))
        }
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = RECORD_ROW_HEIGHT)
                    .clickable(onClickLabel = historyLabel, role = Role.Button, onClick = onClick)
                    .alpha(if (record.isFaded) SUBDUED_ALPHA else 1f)
                    .padding(start = Spacing.Lg, end = Spacing.Sm, top = Spacing.Xs, bottom = Spacing.Xs)
                    .testTag(actualRecordTag(record.reps))
                    .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = reps, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(text = weightWithUnit(weights, record.set.weightKg), textAlign = TextAlign.End)
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(modifier = Modifier.width(RECORD_MARK_WIDTH), contentAlignment = Alignment.Center) {
                if (!record.isFaded) {
                    Icon(
                        SetsmithIcons.Trophy,
                        contentDescription = stringResource(R.string.records_mark),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Icon(
                SetsmithIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(CHEVRON_SIZE),
                tint = MaterialTheme.colorScheme.outline,
            )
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
        items(estimated.byReps, key = { it.reps }) { line -> EstimatedRow(line, weights) }
    }
}

@Composable
private fun EstimatedRow(
    line: EstimatedRecord,
    weights: WeightFormatter,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Text(
                text = stringResource(R.string.records_estimated_row, line.reps),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(text = weightWithUnit(weights, line.weightKg))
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

/** The mock-up's 64 dp record row; it grows with the font size. */
private val RECORD_ROW_HEIGHT = 64.dp
private val RECORD_MARK_WIDTH = 40.dp
private val CHEVRON_SIZE = 24.dp

/** A subdued record keeps 70 % of its opacity: lower emphasis, still above the 4.5:1 text contrast. */
private const val SUBDUED_ALPHA = 0.7f

@PreviewLightDark
@Composable
private fun RecordsTabPreview() {
    val date = LocalDate.of(2026, 11, 2)
    val set = WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 90.0, reps = 4)
    SetsmithTheme {
        RecordsTab(
            state =
                RecordsUiState(
                    isLoading = false,
                    unitSystem = UnitSystem.METRIC,
                    actual = listOf(ActualRecord(4, set, isFaded = false), ActualRecord(3, set.copy(reps = 3), true)),
                    estimated = EstimatedRecords(98.19, set, listOf(EstimatedRecord(1, 98.19))),
                ),
            rangeOpen = false,
            onRangeDismiss = {},
            onStartChange = {},
            onEndChange = {},
            onRecordClick = {},
        )
    }
}
