package io.github.tobinstultiens.setsmith

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.isDark
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay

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
                }
            }
        }
    }
}
