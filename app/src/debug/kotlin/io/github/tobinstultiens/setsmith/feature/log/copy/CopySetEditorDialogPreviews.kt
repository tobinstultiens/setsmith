package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun CopySetEditorDialogPreview() {
    SetsmithTheme {
        CopySetEditorDialog(
            CopySetEditorUi(
                setId = 1,
                number = 2,
                exerciseName = "Bench Press",
                type = ExerciseType.WEIGHT_AND_REPS,
                weightUnits = UnitSystem.METRIC,
                weightIncrement = 2.5,
                weight = 97.5,
                reps = 5,
                distance = 0.0,
                distanceUnit = DistanceUnit.METRES,
                durationSeconds = 0,
                error = null,
            ),
            CopySetEditorActions(),
        )
    }
}
