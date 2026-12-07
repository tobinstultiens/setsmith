package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun OptionalNumberStepperPreview() {
    SetsmithTheme {
        Surface {
            OptionalNumberStepper(value = null, onValueChange = {}, increment = 2.5, label = "Weight")
        }
    }
}

@PreviewLightDark
@Composable
private fun NumberStepperPreview() {
    SetsmithTheme {
        Surface {
            NumberStepper(value = 82.5, onValueChange = {}, increment = 2.5, label = "Weight")
        }
    }
}
