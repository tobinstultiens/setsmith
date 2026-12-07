package io.github.tobinstultiens.setsmith.feature.log.move

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import io.github.tobinstultiens.setsmith.shared.TickSetUi
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun MoveWorkoutScreenPreview() {
    val day = LocalDate.of(2026, 12, 2)

    fun set(
        id: Long,
        weightKg: Double,
    ) = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5)
    SetsmithTheme {
        MoveWorkoutScreen(
            state =
                MoveWorkoutUiState(
                    date = day,
                    isLoading = false,
                    ticks = WorkoutTicks.of(listOf(set(1, 100.0), set(2, 102.5)), unticked = setOf(2)),
                    exercises =
                        listOf(
                            TickExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        TickSetUi(1, 1, set(1, 100.0), isTicked = true),
                                        TickSetUi(2, 2, set(2, 102.5), isTicked = false),
                                    ),
                            ),
                        ),
                ),
            actions = MoveWorkoutActions(),
        )
    }
}
