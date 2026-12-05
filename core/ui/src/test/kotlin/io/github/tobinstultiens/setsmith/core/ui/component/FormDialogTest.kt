package io.github.tobinstultiens.setsmith.core.ui.component

import android.view.View
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsControllerCompat
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class FormDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun appearanceIn(mode: ThemeMode): Pair<Boolean, Boolean> {
        var view: View? = null
        composeRule.setContent {
            SetsmithTheme(themeMode = mode) {
                FormDialog(title = "Add plate", onDismiss = {}, onSave = {}) {
                    view = LocalView.current
                    Text("Fields")
                }
            }
        }
        composeRule.waitForIdle()
        val dialogView = checkNotNull(view)
        val window = (dialogView.parent as DialogWindowProvider).window
        val controller = WindowInsetsControllerCompat(window, dialogView)
        return controller.isAppearanceLightStatusBars to controller.isAppearanceLightNavigationBars
    }

    @Test
    fun `a light dialog gets dark system bar icons`() {
        assertEquals(true to true, appearanceIn(ThemeMode.LIGHT))
    }

    @Test
    fun `a dark dialog gets light system bar icons`() {
        assertEquals(false to false, appearanceIn(ThemeMode.DARK))
    }
}
