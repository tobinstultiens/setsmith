package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun PlatesScreenPreview() {
    SetsmithTheme {
        PlatesScreen(
            state =
                PlatesUiState(
                    isLoading = false,
                    unit = UnitSystem.METRIC,
                    plates =
                        DefaultPlates
                            .platesOf(UnitSystem.METRIC)
                            .mapIndexed { index, plate -> plate.copy(id = index + 1L, isEnabled = index != 2) },
                ),
            onBackClick = {},
            actions = PlatesActions(),
        )
    }
}
