package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun RecordHistorySheetPreview() {
    SetsmithTheme {
        RecordHistorySheet(
            state =
                RecordHistoryUiState(
                    reps = 5,
                    unitSystem = UnitSystem.METRIC,
                    entries =
                        listOf(
                            WorkoutSet(
                                id = 2,
                                exerciseId = 1,
                                date = LocalDate.of(2026, 11, 2),
                                weightKg = 90.0,
                                reps = 5,
                            ),
                            WorkoutSet(
                                id = 1,
                                exerciseId = 1,
                                date = LocalDate.of(2026, 9, 14),
                                weightKg = 80.0,
                                reps = 5,
                            ),
                        ),
                ),
            onGoToDay = {},
            onDismiss = {},
        )
    }
}
