package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun DayExercisesSheetPreview() {
    SetsmithTheme {
        DayExercisesSheet(
            state =
                TrainingUiState(
                    markSetsComplete = true,
                    dayExercises =
                        listOf(
                            DayExerciseUi(1, "Barbell Bench Press", CompletionProgress(2, 3), isCurrent = true),
                            DayExerciseUi(2, "Barbell Squat", CompletionProgress(0, 3), isCurrent = false),
                        ),
                ),
            onDismiss = {},
            onExerciseClick = {},
        )
    }
}
