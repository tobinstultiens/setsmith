package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun LargeStepperPreview() {
    SetsmithTheme {
        Surface {
            Column {
                LargeNumberStepper(value = 67.5, onValueChange = {}, increment = 2.5, label = "Weight (kg)")
                OptionalLargeNumberStepper(
                    value = null,
                    onValueChange = {},
                    increment = 2.5,
                    label = "Weight (kg)",
                    blankText = "–",
                    note = "empty: from your last workout",
                )
                LargeRangeStepper(
                    from = RangeStepperValue(8, "Fewest reps", {}, {}),
                    to = RangeStepperValue(12, "Most reps", {}, {}),
                    label = "Reps",
                    toWord = "to",
                    blankText = "–",
                    note = "same number twice: no range",
                )
                LargeTimeEntry(seconds = 1500, onSecondsChange = {}, label = "Time")
            }
        }
    }
}
