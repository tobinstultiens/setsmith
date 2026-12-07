package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun FormDialogPreview() {
    SetsmithTheme {
        FormDialog(title = "Add plate", onDismiss = {}, onSave = {}) {
            Text("Fields")
        }
    }
}
