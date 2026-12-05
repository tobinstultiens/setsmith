package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A form editor that is not a screen of its own (a plate, a routine, a goal): a full-screen dialog with the same
 * [FormTopBar] as the editors that are screens, so Save and Delete are in the same place everywhere. [onDismiss] is
 * Back and the system back gesture; the [content] scrolls under the bar.
 */
@Composable
fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveEnabled: Boolean = true,
    menu: List<FormMenuItem> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column {
                FormTopBar(title, onBack = onDismiss, onSave = onSave, saveEnabled = saveEnabled, menu = menu)
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                    content = content,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FormDialogPreview() {
    SetsmithTheme {
        FormDialog(title = "Add plate", onDismiss = {}, onSave = {}) {
            Text("Fields")
        }
    }
}
