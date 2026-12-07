package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCalculator
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun PlateCalculatorScreenPreview() {
    val target = 102.5
    SetsmithTheme {
        PlateCalculatorScreen(
            state =
                PlateCalculatorUiState(
                    isLoading = false,
                    exerciseName = "Barbell Squat",
                    unitSystem = UnitSystem.METRIC,
                    target = target,
                    bar = 20.0,
                    result = PlateCalculator.calculate(target, 20.0, DefaultPlates.platesOf(UnitSystem.METRIC)),
                    heaviestPlate = 50.0,
                    canResetBar = true,
                ),
            onBackClick = {},
            onTargetChange = {},
            onBarChange = {},
            onUseBarForExercise = {},
            onUseDefaultBar = {},
            onPlatesClick = {},
        )
    }
}
