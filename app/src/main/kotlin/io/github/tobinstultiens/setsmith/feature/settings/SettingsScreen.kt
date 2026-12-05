package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.BackupKey
import io.github.tobinstultiens.setsmith.navigation.DeleteHistoryKey
import io.github.tobinstultiens.setsmith.navigation.ExportKey
import io.github.tobinstultiens.setsmith.navigation.PlatesKey

/**
 * Entry point of the settings screen (SET-01): every option of the app on one screen. The Data rows open the
 * backup, export and delete history screens, and the Plates row the plate list (TLS-03), through their navigation
 * keys.
 */
@Composable
fun SettingsRoute(
    onNavigate: (NavKey) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    updatesSection: @Composable () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        actions =
            settingsActions(
                viewModel = viewModel,
                onBackupClick = { onNavigate(BackupKey) },
                onExportClick = { onNavigate(ExportKey) },
                onDeleteHistoryClick = { onNavigate(DeleteHistoryKey) },
                onPlatesClick = { onNavigate(PlatesKey()) },
            ),
        onBack = onBack,
        updatesSection = updatesSection,
    )
}

/** The settings, one section after the other, each option one row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    updatesSection: @Composable () -> Unit = {},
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
            GeneralSection(state.general, actions)
            HomeSection(state.home, state.share, actions)
            WorkoutSection(state.workout, actions)
            RestTimerSection(state.restTimer, actions)
            ExercisesSection(state.exercises, actions)
            DataSection(actions)
            updatesSection()
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    SetsmithTheme {
        SettingsScreen(state = SettingsUiState(), actions = SettingsActions(), onBack = {})
    }
}
