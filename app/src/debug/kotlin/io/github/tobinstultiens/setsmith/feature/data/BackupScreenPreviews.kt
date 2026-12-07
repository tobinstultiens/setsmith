package io.github.tobinstultiens.setsmith.feature.data

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.Instant

@PreviewLightDark
@Composable
private fun BackupScreenPreview() {
    SetsmithTheme {
        BackupScreen(
            state =
                BackupUiState(
                    message = BackupMessage.RestoreRefused(RestoreRefusal.NEWER_SCHEMA),
                    automatic =
                        AutomaticBackupUiState(
                            folderName = "Drive/Setsmith",
                            health =
                                AutomaticBackupHealth.FolderUnavailable(
                                    FolderProblem.PERMISSION_LOST,
                                    lastSuccessAt = Instant.parse("2026-11-30T19:45:00Z"),
                                ),
                        ),
                ),
            onBack = {},
            onBackUpClick = {},
            onShareClick = {},
            onRestoreClick = {},
            onRestoreConfirm = {},
            onRestoreDismiss = {},
            onChooseFolderClick = {},
            onBackUpNowClick = {},
            onTurnOffAutomaticClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun BackupScreenConfirmPreview() {
    SetsmithTheme {
        BackupScreen(
            state =
                BackupUiState(
                    restoreCandidate = BackupSummary(Instant.parse("2026-11-30T18:45:00Z"), "0.1.0", 1, true),
                ),
            onBack = {},
            onBackUpClick = {},
            onShareClick = {},
            onRestoreClick = {},
            onRestoreConfirm = {},
            onRestoreDismiss = {},
            onChooseFolderClick = {},
            onBackUpNowClick = {},
            onTurnOffAutomaticClick = {},
        )
    }
}
