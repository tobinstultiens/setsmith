package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsControllerCompat
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A form editor that is not a screen of its own (a plate, a routine, a goal): a full-screen dialog with the same
 * [FormTopBar] as the editors that are screens, so Save and Delete are in the same place everywhere. [onDismiss] is
 * Back and the system back gesture; the [content] scrolls under the bar.
 *
 * A dialog has its own window, so it draws edge to edge like the activity and handles the insets itself: the bar sits
 * below the status bar, the content above the navigation bar and the keyboard, and the system bar icons are dark on a
 * light surface and light on a dark one.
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
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > LIGHT_SURFACE_LUMINANCE
        SystemBarIcons(lightBars)
        Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                FormTopBar(title, onBack = onDismiss, onSave = onSave, saveEnabled = saveEnabled, menu = menu)
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                    content = content,
                )
            }
        }
    }
}

private const val LIGHT_SURFACE_LUMINANCE = 0.5f

/** Dark system bar icons when [lightBars] (a light surface behind them), light icons otherwise. */
@Composable
private fun SystemBarIcons(lightBars: Boolean) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        val controller = WindowInsetsControllerCompat(window, view)
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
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
