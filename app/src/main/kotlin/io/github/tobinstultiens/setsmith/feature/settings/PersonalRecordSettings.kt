package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** What the personal record rows of the settings screen show and how they report changes (PRG-02). */
data class PersonalRecordSettings(
    val state: SettingsUiState,
    val onTrackChange: (Boolean) -> Unit,
    val onRepCapChange: (Int) -> Unit,
    val onRecalculateClick: () -> Unit,
)

/** The section "Personal records": the switch, the rep cap of the estimated 1RM and "Recalculate". */
@Composable
internal fun PersonalRecordRows(settings: PersonalRecordSettings) {
    val state = settings.state
    SectionHeader(stringResource(R.string.settings_records_header))
    TrackRecordsRow(state.trackRecords, settings.onTrackChange)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    RepCapRow(state.repCap, settings.onRepCapChange)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    RecalculateRow(state.recalculation, settings.onRecalculateClick)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun TrackRecordsRow(
    track: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Switch) { onChange(!track) }
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .semantics(mergeDescendants = true) {
                    toggleableState = if (track) ToggleableState.On else ToggleableState.Off
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.settings_track_records), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(R.string.settings_track_records_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // The row is the tap target; the switch only shows the state.
        Switch(checked = track, onCheckedChange = null)
    }
}

@Composable
private fun RepCapRow(
    cap: Int,
    onChange: (Int) -> Unit,
) {
    val value = pluralStringResource(R.plurals.settings_rep_cap_value, cap, cap)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = Spacing.Lg, end = Spacing.Sm)
                .semantics(mergeDescendants = true) { stateDescription = value },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(vertical = Spacing.Md)) {
            Text(text = stringResource(R.string.settings_rep_cap), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onChange(cap - 1) }, enabled = cap > 1) {
            Icon(SetsmithIcons.Remove, contentDescription = stringResource(R.string.settings_rep_cap_decrease))
        }
        IconButton(onClick = { onChange(cap + 1) }, enabled = cap < OneRepMax.MAX_RECORD_REPS) {
            Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.settings_rep_cap_increase))
        }
    }
}

@Composable
private fun RecalculateRow(
    recalculation: Recalculation,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = recalculation != Recalculation.Running, role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    ) {
        Text(
            text = stringResource(R.string.settings_recalculate_records),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text =
                when (recalculation) {
                    Recalculation.Idle -> {
                        stringResource(R.string.settings_recalculate_records_summary)
                    }

                    Recalculation.Running -> {
                        stringResource(R.string.settings_recalculating_records)
                    }

                    is Recalculation.Done -> {
                        stringResource(R.string.settings_recalculated_records, recalculation.changedMarks)
                    }
                },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
