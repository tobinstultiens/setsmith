package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun EffortChoiceRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                EffortChoiceRow("Effort", selected = null, onSelect = {}, groupDescription = "Effort, 6 to 10")
                EffortChoiceRow("Effort", selected = Effort.of(8), onSelect = {}, groupDescription = "Effort, 6 to 10")
                EffortChoiceRow(
                    "Effort",
                    selected = null,
                    onSelect = {},
                    groupDescription = "Effort, 6 to 10",
                    note = "target 8",
                    target = Effort.of(8),
                )
            }
        }
    }
}
