package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMaxCalculator
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun OneRepMaxCalculatorScreenPreview() {
    val result = OneRepMaxCalculator.result(59.0, 8, RoundingStep.NONE)
    SetsmithTheme {
        OneRepMaxCalculatorScreen(
            state =
                OneRepMaxCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
                    unitSystem = UnitSystem.METRIC,
                    weight = 59.0,
                    reps = 8,
                    result = result,
                    selectedReps = 5,
                    selectedWeight = result?.table?.first { it.reps == 5 }?.weightKg,
                    canAddSets = true,
                ),
            onBackClick = {},
            onWeightChange = {},
            onRepsChange = {},
            onRoundingChange = {},
            onRowClick = {},
            onAddRepsChange = {},
            onAddClick = {},
            onAddedShown = {},
        )
    }
}
