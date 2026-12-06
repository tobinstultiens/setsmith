package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The range stepper and the stepper that may be blank (EFF-04): steps, typing, the blank dash and the row. */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class LargeRangeStepperTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var from by mutableStateOf<Int?>(8)
    private var to by mutableStateOf<Int?>(12)
    private val steps = mutableListOf<Pair<String, Int>>()

    private fun showRange() {
        composeRule.setContent {
            SetsmithTheme {
                LargeRangeStepper(
                    from = RangeStepperValue(from, "Fewest reps", { from = it }, { steps += "from" to it }),
                    to = RangeStepperValue(to, "Most reps", { to = it }, { steps += "to" to it }),
                    label = "Reps",
                    toWord = "to",
                    blankText = "–",
                    note = "a range or one number",
                )
            }
        }
    }

    @Test
    fun `the label and note are above, then both values with their buttons on one row`() {
        showRange()

        composeRule.onNodeWithText("Reps").assertExists()
        composeRule.onNodeWithText("a range or one number").assertExists()
        val label = composeRule.onNodeWithText("Reps").getUnclippedBoundsInRoot()
        val parts =
            listOf(
                "Decrease Fewest reps",
                "Fewest reps",
                "Increase Fewest reps",
                "Decrease Most reps",
                "Most reps",
                "Increase Most reps",
            ).map { composeRule.onNodeWithContentDescription(it).getUnclippedBoundsInRoot() }
        assertEquals("in order", parts.sortedBy { it.left }, parts)
        for (part in parts) assertTrue("under the label", part.top >= label.bottom)
        for (button in listOf(parts[0], parts[2], parts[3], parts[5])) {
            assertTrue("48 dp buttons", button.width >= 48.dp && button.height >= 48.dp)
        }
        assertTrue("inside 360 dp", parts.first().left >= 0.dp && parts.last().right <= 360.dp)
    }

    @Test
    fun `each button reports its own step and typing reports the number`() {
        showRange()

        composeRule.onNodeWithContentDescription("Increase Most reps").performClick()
        composeRule.onNodeWithContentDescription("Decrease Fewest reps").performClick()
        assertEquals(listOf("to" to 1, "from" to -1), steps)

        composeRule.onNodeWithContentDescription("Most reps").performTextReplacement("15")
        composeRule.waitForIdle()
        assertEquals(15, to)
        composeRule.onNodeWithContentDescription("Most reps").performTextReplacement("")
        composeRule.waitForIdle()
        assertNull(to)
    }

    @Test
    fun `a blank value shows the dash`() {
        from = null
        to = null
        showRange()

        composeRule.onAllNodesWithText("–", useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun `the optional stepper may be emptied and shows the dash while blank`() {
        var weight by mutableStateOf<Double?>(60.0)
        composeRule.setContent {
            SetsmithTheme {
                OptionalLargeNumberStepper(weight, { weight = it }, 2.5, "Weight (kg)", blankText = "–")
            }
        }

        composeRule.onNodeWithContentDescription("Increase Weight (kg)").performClick()
        assertEquals(62.5, weight!!, 0.0)
        composeRule.onNodeWithContentDescription("Weight (kg)").performTextReplacement("")
        composeRule.waitForIdle()
        assertNull(weight)
        composeRule.onNodeWithText("–", useUnmergedTree = true).assertExists()
    }
}
