package io.github.tobinstultiens.setsmith.feature.data.export

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun ExportScreenPreview() {
    SetsmithTheme {
        ExportScreen(
            state =
                ExportUiState(
                    start = LocalDate.of(2026, 11, 1),
                    message = ExportMessage.Exported(ExportKind.WORKOUTS, 42),
                ),
            onBack = {},
            onStartChanged = {},
            onEndChanged = {},
            onSaveClick = {},
            onShareClick = {},
        )
    }
}
