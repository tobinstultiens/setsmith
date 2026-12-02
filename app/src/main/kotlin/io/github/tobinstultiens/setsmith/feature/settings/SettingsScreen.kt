package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey

/**
 * Entry point of the settings screen. For now it only lists "Backup and restore" (DAT-01); SET-01 adds the
 * settings themselves, and with them a ViewModel. A list of fixed entries has no state to hold.
 */
@Composable
fun SettingsRoute(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScreen(
        onBackupClick = { onNavigate(BackupKey) },
        onExportClick = { onNavigate(ExportKey) },
        onBack = onBack,
    )
}

/** The list of settings entries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackupClick: () -> Unit,
    onExportClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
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
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    SetsmithTheme {
        SettingsScreen(onBackupClick = {}, onExportClick = {}, onBack = {})
    }
}
