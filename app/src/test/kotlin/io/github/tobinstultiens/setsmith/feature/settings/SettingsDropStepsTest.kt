package io.github.tobinstultiens.setsmith.feature.settings

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * "Drop steps" in Settings (EFF-03) on a 360 x 640 dp screen: the row after "Track effort" with the steps as its
 * summary, and its dialog, which adds, changes and removes steps within the limits (one to five steps, 5 to 95 in
 * steps of 5, largest first, none twice) and stores them only with OK.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class SettingsDropStepsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val fixture = SettingsFixture()
    private val settings = fixture.settings
    private val viewModel = fixture.viewModel()

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme { SettingsRoute(onNavigate = {}, onBack = {}, viewModel = viewModel) }
        }
    }

    private fun stored() = runBlocking { settings.dropSteps.first().percents }

    private fun open() {
        composeRule.onNodeWithText("Drop steps").performScrollTo().performClick()
    }

    private fun button(description: String) = composeRule.onNodeWithContentDescription(description)

    private fun ok() = composeRule.onNodeWithText("OK").performClick()

    @Test
    fun `the row sits after Track effort and shows the steps`() {
        setContent()
        composeRule.onNodeWithText("Drop steps").performScrollTo()
        composeRule
            .onNodeWithText(
                "Offered by the Drop button and in routines, as a share of the set's weight.",
            ).assertExists()
        // The steps at the end of the row, as in the mock-up.
        val title = composeRule.onNodeWithText("Drop steps", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val steps = composeRule.onNodeWithText("70 · 50 · 30%", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(steps.left > title.right && steps.right <= 360.dp)
        val tops =
            listOf("Track effort", "Drop steps", "Track personal records").map {
                composeRule.onNodeWithText(it).getUnclippedBoundsInRoot().top
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun `a step moves by 5 up to the step above it, and OK stores the change`() {
        setContent()
        open()
        composeRule.onNodeWithText("The Drop button offers these percentages of the set's weight.").assertExists()
        repeat(3) { button("Raise 50%".replace("50", (50 + it * 5).toString())).performClick() }
        // 65 is next to 70: it cannot pass it.
        button("Raise 65%").assertIsNotEnabled()
        button("Lower 65%").assertIsEnabled()
        assertEquals("nothing is stored before OK", listOf(70, 50, 30), stored())

        ok()
        assertEquals(listOf(70, 65, 30), stored())
        composeRule.onNodeWithText("70 · 65 · 30%").assertExists()
    }

    @Test
    fun `steps are added up to five and removed down to one`() {
        setContent()
        open()
        composeRule.onNodeWithText("Add step").performClick()
        composeRule.onNodeWithText("Add step").performClick()
        composeRule.onNodeWithText("Add step").assertIsNotEnabled()
        composeRule.onNodeWithTag(dropStepTag(4)).assertExists()

        for (percent in listOf(70, 50, 30, 25)) button("Remove $percent%").performClick()
        button("Remove 20%").assertIsNotEnabled()
        // At 5 it cannot go lower, at 95 not higher.
        repeat(3) { button("Lower ${20 - it * 5}%").performClick() }
        button("Lower 5%").assertIsNotEnabled()
        ok()
        assertEquals(listOf(5), stored())
    }

    @Test
    fun `Cancel stores nothing`() {
        runBlocking { settings.setDropSteps(DropSteps.of(listOf(80, 60))!!) }
        setContent()
        open()
        button("Remove 80%").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf(80, 60), stored())
        composeRule.onNodeWithText("80 · 60%").assertExists()
    }

    @Test
    fun `the dialog's buttons are 48 dp and its rows fit the screen with five steps`() {
        setContent()
        open()
        composeRule.onNodeWithText("Add step").performClick()
        composeRule.onNodeWithText("Add step").performClick()
        for (index in 0 until DropSteps.MAX_COUNT) {
            val row = composeRule.onNodeWithTag(dropStepTag(index)).getUnclippedBoundsInRoot()
            assertTrue("row $index inside the screen", row.left >= 0.dp && row.right <= 360.dp)
        }
        for (description in listOf("Lower 70%", "Raise 70%", "Remove 70%")) {
            val bounds = button(description).getUnclippedBoundsInRoot()
            assertTrue("$description 48 dp high: $bounds", bounds.bottom - bounds.top >= 48.dp)
        }
        composeRule.onNodeWithText("OK").assertExists()
    }
}
