package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun GoalsScreenPreview() {
    SetsmithTheme {
        GoalsScreen(
            state =
                GoalsUiState(
                    isLoading = false,
                    rows =
                        listOf(
                            previewRow(1, GoalType.ESTIMATED_ONE_REP_MAX, 98.19, 110.0, GoalState.IN_PROGRESS),
                            previewRow(2, GoalType.MAX_WEIGHT, 90.0, 90.0, GoalState.REACHED),
                            previewRow(3, GoalType.WORKOUT_VOLUME, null, 2000.0, GoalState.NOT_STARTED),
                            previewRow(4, GoalType.WORKOUT_REPS, 50.0, 60.0, GoalState.ENDED),
                        ),
                ),
            actions = previewGoalsActions,
        )
    }
}

@PreviewLightDark
@Composable
private fun GoalsScreenEmptyPreview() {
    SetsmithTheme { GoalsScreen(state = GoalsUiState(isLoading = false), actions = previewGoalsActions) }
}
