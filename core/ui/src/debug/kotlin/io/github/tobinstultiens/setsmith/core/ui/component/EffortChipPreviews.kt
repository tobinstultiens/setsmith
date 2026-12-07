package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun EffortChipPreview() {
    SetsmithTheme {
        Surface {
            Column {
                LargeNumberStepper(
                    value = 10.0,
                    onValueChange = {},
                    increment = 1.0,
                    label = "Reps",
                    labelNote = "target 8–12",
                    effortChip = previewChip("Effort · target 8", selected = null, target = Effort.of(8)),
                )
                LargeNumberStepper(
                    value = 10.0,
                    onValueChange = {},
                    increment = 1.0,
                    label = "Reps",
                    effortChip = previewChip("Effort 8", selected = Effort.of(8), target = null),
                )
                LargeNumberStepper(
                    value = 60.0,
                    onValueChange = {},
                    increment = 2.5,
                    label = "Weight (kg)",
                    chip = LabelChip("Try 62.5 kg", "Suggested weight 62.5 kg", {}),
                    effortChip = previewChip("Effort", selected = null, target = null),
                )
            }
        }
    }
}

private fun previewChip(
    text: String,
    selected: Effort?,
    target: Effort?,
) = EffortChip(
    text = text,
    description = text,
    openLabel = "open the choices",
    selected = selected,
    target = target,
    groupDescription = "Effort, 6 to 10",
    onSelect = {},
)
