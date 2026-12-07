package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun LogRoutineDayScreenPreview() {
    val pair = SupersetLabel(1, "Arms", 0xFF7B1FA2.toInt(), listOf(2, 3))
    SetsmithTheme {
        LogRoutineDayScreen(
            state =
                LogRoutineDayUiState(
                    isLoading = false,
                    date = LocalDate.of(2026, 11, 30),
                    dayName = "Upper",
                    exercises =
                        listOf(
                            LogExerciseUi(
                                index = 0,
                                routineExerciseId = 1,
                                exerciseId = 1,
                                name = "Bench Press",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.METRIC,
                                sets =
                                    listOf(
                                        LogSetUi(0, PredefinedSetValues(100.0, 5), isTicked = true, isMissing = false),
                                        LogSetUi(1, PredefinedSetValues(), isTicked = true, isMissing = true),
                                    ),
                            ),
                            LogExerciseUi(
                                index = 1,
                                routineExerciseId = 2,
                                exerciseId = 2,
                                name = "Barbell Curl",
                                type = ExerciseType.WEIGHT_AND_REPS,
                                weightUnits = UnitSystem.IMPERIAL,
                                sets = listOf(LogSetUi(0, PredefinedSetValues(20.0, 10), false, false)),
                                superset = pair,
                            ),
                        ),
                    tickedCount = 2,
                    hasMissing = true,
                ),
            actions = LogRoutineDayActions(),
        )
    }
}
