package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun HistoryTabPreview() {
    val day = LocalDate.of(2026, 11, 28)
    val sets =
        listOf(
            NumberedSet(1, WorkoutSet(id = 1, exerciseId = 1, date = day, weightKg = 80.0, reps = 8)),
            NumberedSet(
                2,
                WorkoutSet(id = 2, exerciseId = 1, date = day, weightKg = 82.5, reps = 6, comment = "Felt easy"),
            ),
        )
    SetsmithTheme {
        HistoryTab(
            state =
                HistoryUiState(
                    isLoading = false,
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    days =
                        listOf(
                            HistoryDay(day, sets, WorkoutTotals.of(ExerciseType.WEIGHT_AND_REPS, sets.map { it.set })),
                        ),
                    endReached = true,
                    isSelecting = true,
                    selectedSetIds = setOf(2),
                    copyDate = LocalDate.of(2026, 12, 2),
                ),
            actions = HistoryActions(),
        )
    }
}
