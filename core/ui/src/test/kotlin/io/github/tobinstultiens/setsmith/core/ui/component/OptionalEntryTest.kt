package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [OptionalNumberStepper] and [OptionalTimeEntry]: an empty field is a blank value (null), not zero. */
@RunWith(RobolectricTestRunner::class)
class OptionalEntryTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var weight by mutableStateOf<Double?>(null)
    private var seconds by mutableStateOf<Long?>(null)

    private fun setContent() {
        composeRule.setContent {
            SetsmithTheme {
                OptionalNumberStepper(
                    value = weight,
                    onValueChange = { weight = it },
                    increment = 2.5,
                    label = "Weight",
                )
                OptionalTimeEntry(seconds = seconds, onSecondsChange = { seconds = it })
            }
        }
    }

    private fun field(name: String) = composeRule.onNodeWithContentDescription(name)

    @Test
    fun `a blank value shows empty fields`() {
        setContent()

        field("Weight").assertTextEquals("")
        field("Hours").assertTextEquals("")
        field("Minutes").assertTextEquals("")
        field("Seconds").assertTextEquals("")
        assertNull(weight)
        assertNull(seconds)
    }

    @Test
    fun `emptying the number field makes it blank and plus steps a blank field from zero`() {
        weight = 80.0
        setContent()

        field("Weight").performTextReplacement("")
        composeRule.waitForIdle()
        assertNull(weight)

        field("Increase Weight").performClick()
        composeRule.waitForIdle()
        assertEquals(2.5, weight)
    }

    @Test
    fun `a typed zero is zero, not blank`() {
        setContent()

        field("Weight").performTextReplacement("0")
        composeRule.waitForIdle()

        assertEquals(0.0, weight)
    }

    @Test
    fun `one time field typed counts the others as zero, and emptying all three makes it blank`() {
        setContent()

        field("Minutes").performTextReplacement("2")
        composeRule.waitForIdle()
        assertEquals(120L, seconds)

        field("Hours").performTextReplacement("")
        field("Minutes").performTextReplacement("")
        field("Seconds").performTextReplacement("")
        composeRule.waitForIdle()
        assertNull(seconds)
    }

    @Test
    fun `a value set from outside to blank empties the fields`() {
        weight = 60.0
        seconds = 90
        setContent()
        field("Weight").assertTextEquals("60")
        field("Seconds").assertTextEquals("30")

        composeRule.runOnIdle {
            weight = null
            seconds = null
        }

        field("Weight").assertTextEquals("")
        field("Minutes").assertTextEquals("")
        field("Seconds").assertTextEquals("")
    }
}
