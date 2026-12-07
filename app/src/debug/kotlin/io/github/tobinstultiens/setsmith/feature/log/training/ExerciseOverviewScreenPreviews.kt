package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun ExerciseOverviewPreview() {
    SetsmithTheme {
        ExerciseOverviewScreen(
            state =
                ExerciseOverviewUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    exerciseNotes = "Elbows tucked",
                ),
            actions = ExerciseOverviewActions(),
            historyTab = {},
            graphTab = {},
        )
    }
}
