package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun MeasurementGoalDialogPreview() {
    SetsmithTheme {
        Surface {
            MeasurementGoalDialog(
                measurementName = "Body Weight",
                current = GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 75.0),
                suggestedValue = 81.5,
                unit = ShownUnit(MeasurementUnit.KILOGRAMS),
                onSave = { _, _ -> },
                onDismiss = {},
            )
        }
    }
}
