package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun TrainingScreenPreview() {
    val date = LocalDate.of(2026, 12, 2)
    SetsmithTheme {
        TrainingScreen(
            state =
                TrainingUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    exerciseType = ExerciseType.WEIGHT_AND_REPS,
                    weight = 82.5,
                    reps = 8,
                    canSave = true,
                    selectedSetId = 2,
                    sets =
                        listOf(
                            NumberedSet(1, WorkoutSet(id = 1, exerciseId = 1, date = date, weightKg = 80.0, reps = 8)),
                            NumberedSet(
                                2,
                                WorkoutSet(
                                    id = 2,
                                    exerciseId = 1,
                                    date = date,
                                    weightKg = 82.5,
                                    reps = 6,
                                    comment = "Felt easy",
                                ),
                            ),
                        ),
                ),
            onBackClick = {},
            onWeightChange = {},
            onRepsChange = {},
            onDistanceChange = {},
            onDistanceUnitChange = {},
            onDurationChange = {},
            onSaveClick = {},
            onClearClick = {},
            onUpdateClick = {},
            onDeleteClick = {},
            onDeleteConfirm = {},
            onDeleteDismiss = {},
            onSetClick = {},
            onCommentClick = {},
            onCommentChange = {},
            onCommentSave = {},
            onCommentDelete = {},
            onCommentDismiss = {},
            historyTab = {},
        )
    }
}
