package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun CopyWorkoutScreenPreview() {
    val day = LocalDate.of(2026, 11, 30)

    fun set(
        id: Long,
        weightKg: Double,
    ) = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5)
    SetsmithTheme {
        CopyWorkoutScreen(
            state =
                CopyWorkoutUiState(
                    source = day,
                    target = day.plusDays(2),
                    isLoading = false,
                    exercises =
                        listOf(
                            CopyExerciseUi(
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        CopySetUi(1, set(1, 100.0), SetValues(weightKg = 97.5, reps = 5), true, true),
                                        CopySetUi(
                                            2,
                                            set(2, 102.5),
                                            SetValues(weightKg = 102.5, reps = 5),
                                            false,
                                            false,
                                        ),
                                    ),
                            ),
                            CopyExerciseUi(
                                exerciseId = 2,
                                name = "Running",
                                type = ExerciseType.DISTANCE_AND_TIME,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        CopySetUi(
                                            1,
                                            set(3, 0.0),
                                            SetValues(
                                                distanceMetres = 5000.0,
                                                distanceUnit = DistanceUnit.KILOMETRES,
                                                durationSeconds = 1500,
                                            ),
                                            isTicked = true,
                                            isChanged = false,
                                        ),
                                    ),
                            ),
                        ),
                ),
            actions = CopyWorkoutActions(),
        )
    }
}
