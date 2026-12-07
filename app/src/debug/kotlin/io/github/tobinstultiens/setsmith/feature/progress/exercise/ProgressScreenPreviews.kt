package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun ProgressScreenPreview() {
    SetsmithTheme {
        ProgressScreen(
            state =
                ProgressUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    categoryName = "Chest",
                    categoryColor = 0xFFE53935.toInt(),
                    tabs = ProgressTab.entries,
                    selected = ProgressTab.RECORDS,
                ),
            onBackClick = {},
            onTabClick = {},
            barAction = TopBarAction(SetsmithIcons.DateRange, "Date range: all time") {},
        ) {}
    }
}
