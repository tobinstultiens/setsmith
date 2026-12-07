package io.github.tobinstultiens.setsmith.feature.update

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun UpdateNoticePreview() {
    SetsmithTheme {
        UpdateNoticeContent(
            state = UpdateUiState(status = UpdateStatus.Ready(previewUpdate), showNotice = true),
            onInstall = {},
            onLater = {},
            onOpenSettings = {},
        )
    }
}
