package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The last button of the exercise bar (issue 147): its menu holds only the calculators, so it is a calculator named
 * "Calculators", not three dots named "More options".
 */
@RunWith(RobolectricTestRunner::class)
class ExerciseTopBarLabelTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    @Test
    fun `the calculators button is named Calculators, opens only calculators and is not More options`() {
        composeRule.setContent {
            SetsmithTheme {
                ExerciseTopBar(
                    title = "Barbell Bench Press",
                    onBackClick = {},
                    notes = notesBarAction(hasNotesOrLink = false) {},
                    progress = null,
                    calculators = CalculatorActions(onOneRepMaxClick = { calls += "1rm" }),
                )
            }
        }

        composeRule.onAllNodesWithContentDescription("More options").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("Calculators").assertHasClickAction().performClick()
        composeRule.onNodeWithText("1RM calculator").performClick()
        assertEquals(listOf("1rm"), calls)
    }

    @Test
    fun `a bar with no calculator that applies has no such button`() {
        composeRule.setContent {
            SetsmithTheme {
                ExerciseTopBar(
                    title = "Plank",
                    onBackClick = {},
                    notes = notesBarAction(hasNotesOrLink = false) {},
                    progress = null,
                )
            }
        }

        composeRule.onAllNodesWithContentDescription("Calculators").assertCountEquals(0)
    }
}
