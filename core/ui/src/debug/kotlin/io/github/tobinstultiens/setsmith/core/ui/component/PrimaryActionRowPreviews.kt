package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun PrimaryActionRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                PrimaryActionRow(
                    first = PrimaryAction("Save", {}),
                    second = PrimaryAction("Clear", {}, PrimaryActionStyle.Tonal),
                )
                PrimaryActionRow(
                    first = PrimaryAction("Update", {}),
                    second = PrimaryAction("Delete", {}, PrimaryActionStyle.Destructive),
                )
                PrimaryActionRow(first = PrimaryAction("Log all", {}))
                PrimaryActionRow(
                    first = PrimaryAction("Save", {}),
                    second = PrimaryAction("Drop", {}, PrimaryActionStyle.Outlined),
                    third = PrimaryAction("Clear", {}, PrimaryActionStyle.Tonal),
                )
            }
        }
    }
}
