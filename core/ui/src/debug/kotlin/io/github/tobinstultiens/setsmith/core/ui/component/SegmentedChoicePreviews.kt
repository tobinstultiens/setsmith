package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

@PreviewLightDark
@Composable
private fun SegmentedChoicePreview() {
    SetsmithTheme {
        Surface {
            Column(Modifier.padding(Spacing.Lg)) {
                SegmentedChoice(listOf("Actual", "Estimated"), "Actual", {}, { it })
                SegmentedChoice(listOf("1M", "3M", "6M", "1Y", "2Y", "All"), "6M", {}, { it })
                SegmentedChoice(
                    listOf("1m", "3m", "6m", "1y", "All", "Custom"),
                    "Custom",
                    {},
                    { it },
                    icon = { if (it == "Custom") SetsmithIcons.Calendar else null },
                )
            }
        }
    }
}
