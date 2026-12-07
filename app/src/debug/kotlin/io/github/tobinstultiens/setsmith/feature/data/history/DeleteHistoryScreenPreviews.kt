package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.Instant
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun DeleteHistoryScreenPreview() {
    SetsmithTheme {
        DeleteHistoryScreen(
            state =
                DeleteHistoryUiState(
                    choice = HistoryChoice.RANGE,
                    rangeStart = LocalDate.of(2026, 11, 1),
                    rangeEnd = LocalDate.of(2026, 11, 30),
                    scope = HistoryScope.DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
                    counts = HistoryCounts(sets = 42, setsWithComments = 3, emptiedDays = 9, workoutComments = 2),
                    automaticBackup =
                        AutomaticBackupInfo(
                            isOn = true,
                            lastSuccessAt = Instant.parse("2026-11-30T19:45:00Z"),
                        ),
                ),
            actions = DeleteHistoryActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun DeleteHistoryConfirmationPreview() {
    SetsmithTheme {
        DeleteHistoryScreen(
            state =
                DeleteHistoryUiState(
                    choice = HistoryChoice.ALL,
                    scope = HistoryScope.All,
                    counts = HistoryCounts(sets = 1200, setsWithComments = 40, emptiedDays = 180, workoutComments = 12),
                    confirmation =
                        HistoryConfirmation(
                            HistoryScope.All,
                            HistoryCounts(sets = 1200, setsWithComments = 40, emptiedDays = 180, workoutComments = 12),
                        ),
                    typedWord = "DEL",
                ),
            actions = DeleteHistoryActions(),
        )
    }
}
