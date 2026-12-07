package io.github.tobinstultiens.setsmith.feature.update

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.Instant

@PreviewLightDark
@Composable
private fun UpdatesSectionPreview() {
    SetsmithTheme {
        Surface {
            Column {
                UpdatesSectionContent(
                    state =
                        UpdateUiState(
                            installedVersion = "0.2.0",
                            lastCheck = Instant.parse("2026-12-05T09:30:00Z"),
                            status = UpdateStatus.Downloading(previewUpdate, 3_000_000, 8_579_029),
                        ),
                    actions = UpdatesActions(),
                )
            }
        }
    }
}
