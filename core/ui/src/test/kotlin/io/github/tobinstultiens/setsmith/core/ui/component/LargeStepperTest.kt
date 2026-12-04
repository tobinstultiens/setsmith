package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LargeStepperTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var value by mutableDoubleStateOf(80.0)

    private fun setContent(increment: Double = 2.5) {
        composeRule.setContent {
            SetsmithTheme {
                LargeNumberStepper(value, { value = it }, increment, label = "Weight (kg)")
            }
        }
    }

    @Test
    fun `plus and minus step by the increment and the field shows the value`() {
        setContent()
        composeRule.onNodeWithText("80").assertExists()

        composeRule.onNodeWithContentDescription("Increase Weight (kg)").performClick()
        composeRule.onNodeWithText("82.5").assertExists()
        assertEquals(82.5, value, 0.0)

        composeRule.onNodeWithContentDescription("Decrease Weight (kg)").performClick()
        composeRule.onNodeWithContentDescription("Decrease Weight (kg)").performClick()
        assertEquals(77.5, value, 0.0)
    }

    @Test
    fun `the row is as wide as its contents and centred, not stretched to the screen edges`() {
        setContent()

        val minus = composeRule.onNodeWithContentDescription("Decrease Weight (kg)").getUnclippedBoundsInRoot()
        val plus = composeRule.onNodeWithContentDescription("Increase Weight (kg)").getUnclippedBoundsInRoot()
        val field = composeRule.onNodeWithContentDescription("Weight (kg)").getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()

        assertEquals("the value is 132 dp wide", 132f, (field.right - field.left).value, 1f)
        assertEquals("64 dp buttons", 64f, (minus.right - minus.left).value, 1f)
        assertEquals("16 dp gaps", 16f, (field.left - minus.right).value, 1f)
        assertEquals("centred", (root.left + root.right).value / 2, (minus.left + plus.right).value / 2, 1f)
    }

    @Test
    fun `minus stops at zero`() {
        value = 1.0
        setContent()

        repeat(2) { composeRule.onNodeWithContentDescription("Decrease Weight (kg)").performClick() }

        assertEquals(0.0, value, 0.0)
        composeRule.onNodeWithText("0").assertExists()
    }

    @Test
    fun `typed text is cleaned up to two decimals and reported`() {
        setContent()

        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("-1a2.555x")

        composeRule.onNodeWithText("12.55").assertExists()
        assertEquals(12.55, value, 0.0)
    }

    @Test
    fun `a value changed from outside replaces the text`() {
        setContent()

        composeRule.runOnIdle { value = 100.0 }

        composeRule.onNodeWithText("100").assertExists()
    }

    @Test
    fun `the label is above, then minus, value and plus on one row with the value between the buttons`() {
        setContent()

        val label = composeRule.onNodeWithText("Weight (kg)").getUnclippedBoundsInRoot()
        val minus = composeRule.onNodeWithContentDescription("Decrease Weight (kg)").getUnclippedBoundsInRoot()
        val field = composeRule.onNodeWithContentDescription("Weight (kg)").getUnclippedBoundsInRoot()
        val plus = composeRule.onNodeWithContentDescription("Increase Weight (kg)").getUnclippedBoundsInRoot()

        assertTrue(label.bottom <= minus.top)
        assertTrue(minus.right <= field.left)
        assertTrue(field.right <= plus.left)
        assertEquals(minus.top, plus.top)
        assertTrue(minus.height >= 48.dp)
        assertTrue(plus.height >= 48.dp)
        // Centred: the space left and right of the row is the same.
        assertEquals(minus.left.value, 320f - plus.right.value, 1f)
    }

    @Test
    fun `an optional stepper shows an empty field, steps from zero and reports null when emptied`() {
        var optional: Double? by mutableStateOf(null)
        composeRule.setContent {
            SetsmithTheme {
                LargeOptionalNumberStepper(optional, { optional = it }, increment = 2.5, label = "Weight")
            }
        }

        composeRule.onNodeWithContentDescription("Increase Weight").performClick()
        assertEquals(2.5, optional!!, 0.0)

        composeRule.onNodeWithContentDescription("Weight").performTextReplacement("")
        composeRule.runOnIdle { assertNull(optional) }
    }

    @Test
    fun `the time form has the label above and the three fields in the same place`() {
        var seconds by mutableStateOf(1500L)
        composeRule.setContent {
            SetsmithTheme {
                Column { LargeTimeEntry(seconds, { seconds = it }, label = "Time") }
            }
        }

        val label = composeRule.onNodeWithText("Time").getUnclippedBoundsInRoot()
        val minutes = composeRule.onNodeWithContentDescription("Minutes").getUnclippedBoundsInRoot()
        assertTrue(label.bottom <= minutes.top)

        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("90")
        // 25 minutes 90 seconds carry over to 26:30.
        composeRule.runOnIdle { assertEquals(1590L, seconds) }
    }

    @Test
    fun `the optional time form reports null when all fields are emptied`() {
        var seconds: Long? by mutableStateOf(60L)
        composeRule.setContent {
            SetsmithTheme { LargeOptionalTimeEntry(seconds, { seconds = it }, label = "Time", showHours = false) }
        }

        composeRule.onNodeWithContentDescription("Minutes").performTextReplacement("")
        composeRule.onNodeWithContentDescription("Seconds").performTextReplacement("")

        composeRule.runOnIdle { assertNull(seconds) }
    }
}
