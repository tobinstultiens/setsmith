package io.github.tobinstultiens.setsmith

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.isDark
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay

/** Tells the user, at start, that the last restore could not be completed and the data from before it was kept. */
@Composable
private fun RestoreFailedDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore_failed_title)) },
        text = { Text(stringResource(R.string.backup_message_previous_restore_failed)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.restore_failed_ok)) } },
    )
}

/** The only activity; every screen is a Navigation 3 entry hosted by [SetsmithNavDisplay]. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            (state as? MainUiState.Ready)?.let { ready ->
                val dark = ready.themeMode.isDark(isSystemInDarkTheme())
                // Keep the system bar icons readable when the chosen theme differs from the device's.
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle =
                            if (dark) {
                                SystemBarStyle.dark(Color.TRANSPARENT)
                            } else {
                                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                            },
                        navigationBarStyle =
                            if (dark) {
                                SystemBarStyle.dark(Color.TRANSPARENT)
                            } else {
                                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                            },
                    )
                    onDispose {}
                }
                SetsmithTheme(themeMode = ready.themeMode) {
                    SetsmithNavDisplay()
                    if (ready.restoreFailed) RestoreFailedDialog(onDismiss = viewModel::onRestoreFailureShown)
                }
            }
        }
    }
}
