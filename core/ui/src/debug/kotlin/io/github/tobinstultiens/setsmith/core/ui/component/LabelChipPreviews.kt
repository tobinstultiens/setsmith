package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun LabelChipPreview() {
    SetsmithTheme {
        Surface {
            LargeNumberStepper(
                value = 60.0,
                onValueChange = {},
                increment = 2.5,
                label = "Weight (kg)",
                chip = LabelChip("Try 62.5 kg", "Suggested weight 62.5 kg", {}),
            )
        }
    }
}
