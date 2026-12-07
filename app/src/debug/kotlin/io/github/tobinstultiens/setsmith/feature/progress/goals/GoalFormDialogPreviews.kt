package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate

@PreviewLightDark
@Composable
private fun GoalFormDialogPreview() {
    SetsmithTheme {
        GoalFormDialog(
            GoalFormState(
                isNew = true,
                exerciseId = 1,
                exerciseName = "Bench press",
                types = GoalType.forType(ExerciseType.WEIGHT_AND_REPS),
                type = GoalType.ESTIMATED_ONE_REP_MAX,
                target = 120.0,
                start = LocalDate.of(2026, 12, 1),
                end = LocalDate.of(2026, 11, 1),
                targetError = null,
                datesError = GoalError.END_BEFORE_START,
            ),
            GoalFormActions.None,
        )
    }
}
