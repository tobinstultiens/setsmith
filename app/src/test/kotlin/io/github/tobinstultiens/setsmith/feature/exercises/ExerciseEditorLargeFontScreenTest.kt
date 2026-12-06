package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The exercise editor at font scale 1.3 on a 360 x 640 dp screen: nothing leaves the screen or breaks in two. */
@Config(qualifiers = "w360dp-h640dp", fontScale = 1.3f)
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorLargeFontScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val harness = ExerciseEditorHarness(composeRule)

    /**
     * The text is displayed, inside the 360 dp width and, where asked, on one line. Robolectric measures glyphs with
     * a stand-in font, so how wide the text really is gets checked on a device (the pull request's screenshots); what
     * is tested here is the layout: nothing leaves the screen and the toggles do not wrap.
     */
    private fun assertWhole(
        text: String,
        singleLine: Boolean = false,
    ) {
        val node = composeRule.onNodeWithText(text).performScrollTo()
        node.assertIsDisplayed()
        val bounds = node.fetchSemanticsNode().boundsInRoot
        assertTrue("$text starts at ${bounds.left}", bounds.left >= 0f)
        assertTrue("$text ends at ${bounds.right}", bounds.right <= 360 * composeRule.density.density)
        if (singleLine) {
            val results = mutableListOf<TextLayoutResult>()
            val action = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
            check(action != null && action(results)) { "no text layout" }
            assertEquals(text, 1, results.first().lineCount)
        }
    }

    @Test
    fun `the toggles, chips, hint and More options are whole at font scale 1_3`() {
        harness.show()

        for (name in listOf("Weight", "Reps", "Distance", "Time")) assertWhole(name, singleLine = true)
        for (name in DEFAULT_CATEGORY_NAMES) assertWhole(name)
        assertWhole("Pick one or two")
        assertWhole("A set will look like")
        assertWhole("60 kg × 8")
        composeRule.onNodeWithText("More options").performScrollTo().assertHeightIsAtLeast(48.dp)
        assertWhole("Notes, link, weight unit, rest time")
        assertWhole("New")
    }

    @Test
    fun `the open More options is whole at font scale 1_3`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        assertWhole("Weight unit")
        assertWhole("App (kg)")
        assertWhole("Rest time")
        assertWhole("App default (2:00)")
    }

    @Test
    fun `the edit page's rows and line are whole at font scale 1_3`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))

        composeRule.onNode(hasSetTextAction() and hasText("Name")).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Favourite").assertIsDisplayed()
        assertWhole("2 sets are logged as Weight and reps. Changing this asks first.")
        assertWhole("Defaults")
        assertWhole("Weight step")
        assertWhole("App default (2.5 kg)")
        assertWhole("Rest time")
        assertWhole("Graph opens on")
    }
}
