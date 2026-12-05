package io.github.tobinstultiens.setsmith.feature.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.InstallProblem
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFixtures
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.domain.update.VerificationFailure
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The section "Updates" of Settings (UPD-01) in each state, and its switch and "Check now". */
@Config(qualifiers = "w400dp-h1200dp")
@RunWith(RobolectricTestRunner::class)
class UpdatesSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val update = UpdateFixtures.update()
    private var state by mutableStateOf(UpdateUiState(installedVersion = "1.0.0"))
    private val clicks = mutableListOf<String>()

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    UpdatesSectionContent(
                        state,
                        UpdatesActions(
                            onAutoCheckChange = { clicks += "auto $it" },
                            onCheckNow = { clicks += "check" },
                            onDownload = { clicks += "download" },
                            onInstall = { clicks += "install" },
                            onOpenSettings = { clicks += "settings" },
                        ),
                    )
                }
            }
        }
    }

    private fun shows(text: String) =
        composeRule.onNodeWithText(text, substring = true).performScrollTo().assertIsDisplayed()

    @Test
    fun `each state is said in plain words with its action`() {
        setContent()
        shows("Installed version")
        shows("1.0.0")
        shows("Not checked yet")

        state = state.copy(status = UpdateStatus.Checking)
        shows("Checking for updates…")

        state = state.copy(status = UpdateStatus.UpToDate)
        shows("Setsmith is up to date.")

        state = state.copy(status = UpdateStatus.Available(update))
        shows("Version 1.1.0 is available (8.0 MB).")
        composeRule.onNodeWithText("Download").performScrollTo().performClick()

        state = state.copy(status = UpdateStatus.Downloading(update, 3_000_000, 8_000_000))
        shows("Downloading version 1.1.0: 3.0 MB of 8.0 MB")

        state = state.copy(status = UpdateStatus.Verifying(update))
        shows("Checking the download of version 1.1.0…")

        state = state.copy(status = UpdateStatus.Ready(update))
        shows("Version 1.1.0 is downloaded, checked and ready to install.")
        composeRule.onNodeWithText("Install").performScrollTo().performClick()

        state = state.copy(status = UpdateStatus.Ready(update, InstallProblem.PERMISSION_NEEDED))
        shows("allow Setsmith to install apps")
        composeRule.onNodeWithText("Open settings").performScrollTo().performClick()

        state = state.copy(status = UpdateStatus.Installing(update))
        shows("Installing version 1.1.0…")
        // An install may never send its result: Check now stays usable to get out of it.
        composeRule.onNodeWithText("Check now").performScrollTo().assertIsEnabled()

        state = state.copy(status = UpdateStatus.Ready(update, InstallProblem.INTERRUPTED))
        shows("Android did not finish or confirm it")

        assertEquals(listOf("download", "install", "settings"), clicks)
    }

    @Test
    fun `failures say why, and a refused file says which check failed`() {
        setContent()
        state = state.copy(status = UpdateStatus.Failed(UpdateFailure.OFFLINE))
        shows("no connection")
        state = state.copy(status = UpdateStatus.Failed(UpdateFailure.RATE_LIMITED))
        shows("GitHub refuses more requests for now")
        state =
            state.copy(status = UpdateStatus.Failed(UpdateFailure.NOT_VERIFIED, VerificationFailure.CHECKSUM_MISMATCH))
        shows("could not be verified and was deleted. Its checksum differs from the published one.")
        state =
            state.copy(status = UpdateStatus.Failed(UpdateFailure.NOT_VERIFIED, VerificationFailure.SIGNATURE_MISMATCH))
        shows("not signed with the same key as the installed app")
        state = state.copy(status = UpdateStatus.Failed(UpdateFailure.INSTALL_REJECTED))
        shows("Android refused to install the update")
        state = state.copy(status = UpdateStatus.Failed(UpdateFailure.INTERNAL))
        shows("Something went wrong in the updater")
    }

    @Test
    fun `the release notes of a found update can be read as plain text`() {
        setContent()
        state = state.copy(status = UpdateStatus.Ready(update))
        shows("What's new in version 1.1.0")
        shows("What's Changed\n• Faster start")
    }

    @Test
    fun `a build without updates says so and cannot check`() {
        setContent()
        state = state.copy(status = UpdateStatus.Unavailable)
        shows("Updates are off in this build")
        composeRule.onNodeWithText("Check now").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `the switch and Check now reach the updater, and a manual failure is shown`() {
        val rig = UpdateTestRig().start()
        rig.source.answer = Fetched.Failure(UpdateFailure.TIMEOUT)
        val viewModel = rig.viewModel()
        composeRule.setContent {
            SetsmithTheme { Column(Modifier.verticalScroll(rememberScrollState())) { UpdatesSection(viewModel) } }
        }
        val switch = composeRule.onNodeWithText("Check for updates automatically").performScrollTo()
        switch.assertIsOn()
        switch.performClick()
        composeRule.waitForIdle()
        assertFalse(rig.preferences.autoCheck.value)
        composeRule.onNodeWithText("Check for updates automatically").assertIsOff()

        composeRule.onNodeWithText("Check now").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, rig.source.calls)
        shows("GitHub did not answer in time.")
    }
}
