package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCalculator
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun SetCalculatorScreenPreview() {
    val rows = SetCalculator.rows(73.26, RoundingStep.NONE)
    SetsmithTheme {
        SetCalculatorScreen(
            state =
                SetCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Bench press",
                    unitSystem = UnitSystem.METRIC,
                    maximum = 73.26,
                    bestEstimate = 73.26,
                    heaviest = null,
                    rows = rows,
                    selectedRow = SetCalculatorRows.standard(75.0),
                    selectedWeight = rows.first { it.percent == 75.0 }.weight,
                    canAddSets = true,
                ),
            onBackClick = {},
            onMaximumChange = {},
            onUseBestEstimate = {},
            onUseHeaviest = {},
            onCustomPercentChange = {},
            onRoundingChange = {},
            onRowClick = {},
            onAddRepsChange = {},
            onAddClick = {},
            onAddedShown = {},
        )
    }
}
