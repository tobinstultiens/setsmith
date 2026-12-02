package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NumberStepperTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var value by mutableDoubleStateOf(80.0)

    private fun setContent(increment: Double = 2.5) {
        composeRule.setContent {
            SetsmithTheme {
                NumberStepper(value = value, onValueChange = { value = it }, increment = increment, label = "Weight")
            }
        }
    }

    @Test
    fun `plus and minus step by the increment and the field shows the value`() {
        setContent()
        composeRule.onNodeWithText("80").assertExists()

        composeRule.onNodeWithContentDescription("Increase Weight").performClick()
        composeRule.onNodeWithText("82.5").assertExists()
        assertEquals(82.5, value, 0.0)

        composeRule.onNodeWithContentDescription("Decrease Weight").performClick()
        composeRule.onNodeWithContentDescription("Decrease Weight").performClick()
        assertEquals(77.5, value, 0.0)
    }

    @Test
    fun `minus never goes below zero`() {
        value = 1.0
        setContent()

        composeRule.onNodeWithContentDescription("Decrease Weight").performClick()
        composeRule.onNodeWithContentDescription("Decrease Weight").performClick()

        assertEquals(0.0, value, 0.0)
        composeRule.onNodeWithText("0").assertExists()
    }

    @Test
    fun `typed text is cleaned up and reported as a number`() {
        setContent()

        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("-1a2.55x")

        composeRule.onNodeWithText("12.55").assertExists()
        assertEquals(12.55, value, 0.0)
    }

    @Test
    fun `typing into a field showing zero replaces the zero and a decimal still works`() {
        value = 0.0
        setContent()

        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("05")
        composeRule.onNodeWithText("5").assertExists()
        assertEquals(5.0, value, 0.0)

        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("0.5")
        composeRule.onNodeWithText("0.5").assertExists()
        assertEquals(0.5, value, 0.0)
    }

    @Test
    fun `a value changed from outside replaces the text`() {
        setContent()

        composeRule.runOnIdle { value = 100.0 }

        composeRule.onNodeWithText("100").assertExists()
    }
}
