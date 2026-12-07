package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun AppDrawerSheetPreview() {
    SetsmithTheme {
        AppDrawerSheet(current = DrawerDestination.WorkoutLog, onItemClick = {})
    }
}
