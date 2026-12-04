package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExerciseBlockTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the block is one button that taps and presses and holds, and says it is selected`() {
        var taps = 0
        var holds = 0
        composeRule.setContent {
            SetsmithTheme {
                ExerciseBlock(
                    name = "Bench Press",
                    categoryColor = Color.Red,
                    isSelected = true,
                    onClick = { taps++ },
                    onLongClick = { holds++ },
                    onLongClickLabel = "Select",
                ) { Text("80 kg") }
            }
        }

        composeRule.onNodeWithText("Bench Press").assertIsSelected()
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("Bench Press").performTouchInput { longClick() }

        assertEquals(1, taps)
        assertEquals(1, holds)
        val config = composeRule.onNodeWithText("Bench Press").fetchSemanticsNode().config
        assertEquals("Select", config.getOrNull(SemanticsActions.OnLongClick)?.label)
    }

    @Test
    fun `the category name and the trailing text are in the block's one item, the trailing one with its description`() {
        composeRule.setContent {
            SetsmithTheme {
                ExerciseBlock(
                    name = "Bench Press",
                    categoryColor = null,
                    categoryName = "Chest",
                    trailingText = "2/3",
                    trailingDescription = "2 of 3 sets done",
                    onClick = {},
                ) { Text("80 kg") }
            }
        }

        val config = composeRule.onNodeWithText("Bench Press").fetchSemanticsNode().config
        val texts = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
        assertTrue(texts.toString(), texts.containsAll(listOf("Bench Press", "Chest", "80 kg")))
        assertTrue(config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().contains("2 of 3 sets done"))
    }
}
