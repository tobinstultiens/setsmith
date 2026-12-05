package io.github.tobinstultiens.setsmith.feature.update

import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.update.InstallProblem
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFixtures
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The Home notice of a verified update (UPD-01): only when ready, Install, Later, and the unknown-sources setting. */
@RunWith(RobolectricTestRunner::class)
class UpdateNoticeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val update = UpdateFixtures.update()

    @Test
    fun `the notice is shown only for a ready update the user did not put off`() {
        var state by mutableStateOf(UpdateUiState())
        composeRule.setContent {
            SetsmithTheme { UpdateNoticeContent(state, onInstall = {}, onLater = {}, onOpenSettings = {}) }
        }
        val hidden =
            listOf(
                UpdateUiState(status = UpdateStatus.Idle),
                UpdateUiState(status = UpdateStatus.Checking),
                UpdateUiState(status = UpdateStatus.Available(update)),
                UpdateUiState(status = UpdateStatus.Downloading(update, 1, 2)),
                UpdateUiState(status = UpdateStatus.Verifying(update)),
                UpdateUiState(status = UpdateStatus.Installing(update)),
                UpdateUiState(status = UpdateStatus.Failed(UpdateFailure.NOT_VERIFIED)),
                UpdateUiState(status = UpdateStatus.Ready(update), showNotice = false),
            )
        hidden.forEach {
            state = it
            composeRule.onNodeWithText("Version 1.1.0 is ready").assertDoesNotExist()
        }
        state = UpdateUiState(status = UpdateStatus.Ready(update), showNotice = true)
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertIsDisplayed()
        composeRule.onNodeWithText("Install").assertIsDisplayed()
        composeRule.onNodeWithText("Later").assertIsDisplayed()
    }

    @Test
    fun `Install hands the update to the installer, and nothing installs before`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        composeRule.setContent { SetsmithTheme { UpdateNotice(viewModel = rig.viewModel()) } }
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertIsDisplayed()
        assertTrue(rig.installer.installed.isEmpty())
        composeRule.onNodeWithText("Install").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(rig.update.version), rig.installer.installed.map { it.update.version })
    }

    @Test
    fun `Later hides the notice`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        composeRule.setContent { SetsmithTheme { UpdateNotice(viewModel = rig.viewModel()) } }
        composeRule.onNodeWithText("Later").performClick()
        composeRule.onNodeWithText("Version 1.1.0 is ready").assertDoesNotExist()
        assertTrue(rig.installer.installed.isEmpty())
    }

    @Test
    fun `without the permission to install apps the notice explains it and opens the system setting`() {
        val rig = UpdateTestRig(readyAtStart = true).start()
        rig.installer.allowed = false
        composeRule.setContent { SetsmithTheme { UpdateNotice(viewModel = rig.viewModel()) } }
        composeRule.onNodeWithText("Install").performClick()
        val explanation =
            "To install the update, allow Setsmith to install apps in the system setting that opens, " +
                "then come back and tap Install."
        composeRule.onNodeWithText(explanation).assertIsDisplayed()
        assertTrue(rig.installer.installed.isEmpty())
        composeRule.onNodeWithText("Open settings").performClick()
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val opened: Intent = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, opened.action)
        assertEquals("package:${app.packageName}", opened.dataString)
    }

    @Test
    fun `a cancelled install says that nothing changed`() {
        composeRule.setContent {
            SetsmithTheme {
                UpdateNoticeContent(
                    UpdateUiState(status = UpdateStatus.Ready(update, InstallProblem.CANCELLED), showNotice = true),
                    onInstall = {},
                    onLater = {},
                    onOpenSettings = {},
                )
            }
        }
        composeRule
            .onNodeWithText("Install cancelled. The installed version and your data are unchanged.")
            .assertIsDisplayed()
    }
}
