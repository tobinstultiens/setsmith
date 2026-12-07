package io.github.tobinstultiens.setsmith.feature.tools

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateCount
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun PlateBarPreview() {
    val kilograms = DefaultPlates.kilograms
    SetsmithTheme {
        Surface {
            PlateBar(
                plates =
                    listOf(
                        PlateCount(25.0, 2, kilograms[1].color),
                        PlateCount(10.0, 1, kilograms[4].color),
                        PlateCount(2.5, 1, kilograms[6].color),
                        PlateCount(1.25, 1, kilograms[7].color),
                    ),
                heaviest = 50.0,
                description = "",
            )
        }
    }
}
