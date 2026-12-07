package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun TypeChangeConfirmationPreview() {
    SetsmithTheme {
        TypeChangeConfirmation(
            PendingTypeChange(
                TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 12, 2, 1, deletedGoals = 2),
                countsChanged = false,
            ),
            previewActions,
        )
    }
}

@PreviewLightDark
@Composable
private fun WeightUnitQuestionPreview() {
    SetsmithTheme { WeightUnitQuestion(PendingUnitChange(UnitSystem.METRIC, UnitSystem.IMPERIAL), previewActions) }
}

@PreviewLightDark
@Composable
private fun DeleteConfirmationPreview() {
    SetsmithTheme {
        DeleteConfirmation(
            "Barbell Bench Press",
            PendingExerciseDeletion(ExerciseContents(37, 2, 3), false),
            previewActions,
        )
    }
}
