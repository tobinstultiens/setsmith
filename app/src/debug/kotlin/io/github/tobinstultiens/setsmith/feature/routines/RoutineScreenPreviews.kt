package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.SupersetLabel

private val previewPair = SupersetLabel(1, "Pull pair", 0xFF7B1FA2.toInt(), listOf(2, 3))

private val previewState =
    RoutineUiState(
        isLoading = false,
        routines = listOf(RoutineChoice(1, "Upper Lower", true), RoutineChoice(2, "Push Pull Legs", false)),
        routineId = 1,
        name = "Upper Lower",
        notes = "Four days a week",
        days =
            listOf(
                DayBlock(
                    1,
                    "Upper",
                    listOf(
                        DayExerciseRow(1, 1, "Barbell Bench Press", "Chest", 0xFFE53935.toInt(), 3),
                        DayExerciseRow(2, 7, "Barbell Row", "Back", 0xFF1E88E5.toInt(), 3, superset = previewPair),
                        DayExerciseRow(3, 8, "Pull-up", "Back", 0xFF1E88E5.toInt(), 0, superset = previewPair),
                    ),
                ),
                DayBlock(2, "Lower", listOf(DayExerciseRow(4, 9, "Barbell Squat", "Legs", 0xFF6D4C41.toInt(), 4))),
            ),
    )

@PreviewLightDark
@Composable
private fun RoutineScreenPreview() {
    SetsmithTheme { RoutineScreen(state = previewState, actions = RoutineActions()) }
}

@PreviewLightDark
@Composable
private fun RoutineScreenEditPreview() {
    SetsmithTheme { RoutineScreen(state = previewState.copy(isEditing = true), actions = RoutineActions()) }
}

@PreviewLightDark
@Composable
private fun RoutineScreenEmptyPreview() {
    SetsmithTheme { RoutineScreen(state = RoutineUiState(isLoading = false), actions = RoutineActions()) }
}
