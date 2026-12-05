package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tag of the Track tab's list; each row is tagged `body_track_row_<measurement id>`. */
internal const val BODY_TRACK_LIST_TAG = "body_track_list"

internal fun trackRowTag(id: Long) = "body_track_row_$id"

/** The height of a row of the list, as the mock-up of the body tracker sets it. */
private val TrackRowMinHeight = 68.dp

/** Tabular figures, so the values of the rows line up. */
private const val TABULAR_FIGURES = "tnum"

/**
 * The Track tab: the measurements that are shown, each as one row, in the user's order. A row is the name and how long
 * ago the last entry was at the start; the last value with its unit and, under it, the change from the entry before at
 * the end. Tapping a row adds an entry to that measurement.
 */
@Composable
internal fun TrackTab(
    state: BodyTrackerUiState,
    onMeasurementClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.isLoading -> {
            // Nothing until the first state arrives, so an empty message never flashes.
        }

        state.measurements.isEmpty() -> {
            EmptyMessage(stringResource(R.string.body_none_enabled), modifier)
        }

        else -> {
            LazyColumn(modifier = modifier.fillMaxSize().testTag(BODY_TRACK_LIST_TAG)) {
                items(state.measurements, key = { it.id }) { row ->
                    TrackedMeasurementItem(row, onClick = { onMeasurementClick(row.id) })
                }
                item(key = "hint") {
                    Text(
                        text = stringResource(R.string.body_track_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackedMeasurementItem(
    row: TrackedMeasurementRow,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .defaultMinSize(minHeight = TrackRowMinHeight)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)
                    .semantics(mergeDescendants = true) {}
                    .testTag(trackRowTag(row.id)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.age?.let { entryAgeText(it) } ?: stringResource(R.string.body_no_entries_short),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            row.latest?.let { latest ->
                Column(horizontalAlignment = Alignment.End) {
                    LatestValue(latest.value, row.unit)
                    row.change?.let { EntryChangeLabel(it, row.unit, compact = true) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The value in larger type with its unit beside it in small type: "81.4 kg". */
@Composable
private fun LatestValue(
    value: Double,
    unit: ShownUnit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text(
            text = NumberStepperLogic.format(value, currentLocale()),
            style =
                MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = TABULAR_FIGURES,
                ),
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = unitLabel(unit),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
