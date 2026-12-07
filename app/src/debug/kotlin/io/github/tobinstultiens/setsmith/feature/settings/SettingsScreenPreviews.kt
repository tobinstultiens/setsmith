package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    SetsmithTheme {
        SettingsScreen(state = SettingsUiState(), actions = SettingsActions(), onBack = {})
    }
}
