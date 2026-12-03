package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import java.time.format.TextStyle

/**
 * Entry point of the settings screen. For now it only lists "Backup and restore" (DAT-01); SET-01 adds the
 * settings themselves, and with them a ViewModel. A list of fixed entries has no state to hold.
 */
@Composable
fun SettingsRoute(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        weekStart = state.weekStart,
        onWeekStartChange = viewModel::onWeekStartChange,
        markSetsComplete = state.markSetsComplete,
        onMarkSetsCompleteChange = viewModel::onMarkSetsCompleteChange,
        autoSelectNextSet = state.autoSelectNextSet,
        onAutoSelectNextSetChange = viewModel::onAutoSelectNextSetChange,
        onBackupClick = { onNavigate(BackupKey) },
        onExportClick = { onNavigate(ExportKey) },
        onBack = onBack,
        records =
            PersonalRecordSettings(
                state = state,
                onTrackChange = viewModel::onTrackRecordsChange,
                onRepCapChange = viewModel::onRepCapChange,
                onRecalculateClick = viewModel::onRecalculateClick,
            ),
    )
}

/** The list of settings entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    weekStart: WeekStart,
    onWeekStartChange: (WeekStart) -> Unit,
    onBackupClick: () -> Unit,
    onExportClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    markSetsComplete: Boolean = false,
    onMarkSetsCompleteChange: (Boolean) -> Unit = {},
    autoSelectNextSet: Boolean = false,
    onAutoSelectNextSetChange: (Boolean) -> Unit = {},
    records: PersonalRecordSettings? = null,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.destination_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            WeekStartRow(weekStart = weekStart, onWeekStartChange = onWeekStartChange)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = stringResource(R.string.settings_backup),
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onBackupClick)
                        .heightIn(min = Spacing.MinTouchTarget)
                        .wrapContentHeight()
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = stringResource(R.string.settings_export),
                style = MaterialTheme.typography.bodyLarge,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onExportClick)
                        .heightIn(min = Spacing.MinTouchTarget)
                        .wrapContentHeight()
                        .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                title = stringResource(R.string.settings_mark_sets_complete),
                summary = stringResource(R.string.settings_mark_sets_complete_summary),
                checked = markSetsComplete,
                onCheckedChange = onMarkSetsCompleteChange,
            )
            // Only offered while sets can be ticked; the stored choice is kept when it is hidden.
            if (markSetsComplete) {
                SwitchRow(
                    title = stringResource(R.string.settings_auto_select_next_set),
                    summary = stringResource(R.string.settings_auto_select_next_set_summary),
                    checked = autoSelectNextSet,
                    onCheckedChange = onAutoSelectNextSetChange,
                )
            }
            records?.let { PersonalRecordRows(it) }
        }
    }
}

/** A setting that is on or off: the whole row toggles it, and it is read out as one switch. */
@Composable
private fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** One row that shows the first day of the week and opens a menu with the three choices. */
@Composable
private fun WeekStartRow(
    weekStart: WeekStart,
    onWeekStartChange: (WeekStart) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { expanded = true }
                    .heightIn(min = Spacing.MinTouchTarget)
                    .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        ) {
            Text(text = stringResource(R.string.settings_week_start), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = weekStart.firstDay.getDisplayName(TextStyle.FULL, locale),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in WeekStart.entries) {
                DropdownMenuItem(
                    text = { Text(option.firstDay.getDisplayName(TextStyle.FULL, locale)) },
                    onClick = {
                        expanded = false
                        onWeekStartChange(option)
                    },
                    modifier = Modifier.semantics { selected = option == weekStart },
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    SetsmithTheme {
        SettingsScreen(
            weekStart = WeekStart.MONDAY,
            onWeekStartChange = {},
            onBackupClick = {},
            onExportClick = {},
            onBack = {},
        )
    }
}
