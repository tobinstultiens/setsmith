package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tobinstultiens.setsmith.TextInputProbe
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the exercise editor's text fields ask of the keyboard (#192), read from the focused field's `EditorInfo`. */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorKeyboardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val harness = ExerciseEditorHarness(composeRule)

    private fun focus(label: String) {
        composeRule.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `the exercise name capitalises every word`() {
        harness.show()
        focus("Name")
        assertTrue(TextInputProbe.capitalisesWords())
    }

    @Test
    fun `the notes capitalise sentences`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        focus("Notes")
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `the link capitalises nothing`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        focus("Link")
        assertTrue(TextInputProbe.capitalisesNothing())
    }

    @Test
    fun `the name of a new category capitalises the first word`() {
        harness.show()
        composeRule.onNodeWithContentDescription("New category").performClick()
        composeRule.waitForIdle()
        TextInputProbe.focusAllWindows()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasText("Name") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        assertTrue(TextInputProbe.capitalisesSentences())
    }
}
