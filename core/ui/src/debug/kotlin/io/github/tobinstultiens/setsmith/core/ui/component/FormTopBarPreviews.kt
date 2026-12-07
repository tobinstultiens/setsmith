package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun FormTopBarPreview() {
    SetsmithTheme {
        FormTopBar(
            title = "Edit exercise",
            onBack = {},
            onSave = {},
            menu = listOf(FormMenuItem("Delete", {}, destructive = true)),
        )
    }
}
