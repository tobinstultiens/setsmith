package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class BlockAndActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    // Exercise block

    @Test
    fun `the block shows the name, the count and its content, and the whole block is the tap target`() {
        var clicks = 0
        composeRule.setContent {
            SetsmithTheme {
                ExerciseBlock(
                    name = "Barbell Bench Press",
                    categoryColor = Color.Red,
                    trailingText = "2/3",
                    onClick = { clicks++ },
                    modifier = Modifier.testTag("block"),
                ) { Text("Content") }
            }
        }

        composeRule.onNodeWithText("Barbell Bench Press", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("2/3", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Content", useUnmergedTree = true).performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `the name and the count are on one line, the name first, and a long name gets an ellipsis`() {
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(320.dp)) {
                    ExerciseBlock(
                        name = "A very long exercise name that cannot possibly fit next to the count",
                        categoryColor = Color.Red,
                        trailingText = "12/12",
                    ) { Text("Content") }
                }
            }
        }

        val name = composeRule.onNodeWithText("A very long", substring = true).getUnclippedBoundsInRoot()
        val count = composeRule.onNodeWithText("12/12").getUnclippedBoundsInRoot()
        assertTrue(name.right <= count.left)
        assertEquals(name.top.value, count.top.value, 20f)
        assertTrue(count.right <= 320.dp)
        // The header stays one line: the content starts right under it.
        val content = composeRule.onNodeWithText("Content").getUnclippedBoundsInRoot()
        assertTrue(content.top - name.bottom < 24.dp)
    }

    @Test
    fun `a block without a click action has no tap target and a selected block says so`() {
        var selected by mutableStateOf(false)
        composeRule.setContent {
            SetsmithTheme {
                Column {
                    ExerciseBlock("Plain", categoryColor = null) { Text("Plain content") }
                    ExerciseBlock(
                        "Tappable",
                        categoryColor = null,
                        isSelected = selected,
                        supersetColor = Color.Blue,
                        onClick = {},
                        modifier = Modifier.testTag("tappable"),
                    ) { Text("Tappable content") }
                }
            }
        }

        composeRule.onNodeWithText("Plain content").performClick()
        composeRule.onNodeWithTag("tappable").assertIsNotSelected()
        composeRule.runOnIdle { selected = true }
        composeRule.onNodeWithTag("tappable").assertIsSelected()
    }

    // Primary action row

    @Test
    fun `two actions are equal in width and fill the width, each at least 48 dp high`() {
        var saves = 0
        var clears = 0
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(320.dp)) {
                    PrimaryActionRow(
                        first = PrimaryAction("Save", { saves++ }),
                        second = PrimaryAction("Clear all of the things", { clears++ }, PrimaryActionStyle.Tonal),
                    )
                }
            }
        }

        val save = composeRule.onNodeWithText("Save").getUnclippedBoundsInRoot()
        val clear = composeRule.onNodeWithText("Clear all of the things").getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Clear all of the things").performClick()
        assertEquals(1, saves)
        assertEquals(1, clears)
        val buttons = buttonSizes()
        assertEquals(2, buttons.size)
        assertEquals(buttons[0].width.value, buttons[1].width.value, 1f)
        assertEquals(buttons[0].height.value, buttons[1].height.value, 1f)
        assertTrue(buttons[0].height >= 48.dp)
        assertTrue(save.right < clear.left)
    }

    @Test
    fun `one action takes the whole width and a destructive or disabled one works as given`() {
        var deleted = 0
        composeRule.setContent {
            SetsmithTheme {
                Column(Modifier.width(320.dp)) {
                    PrimaryActionRow(PrimaryAction("Delete", { deleted++ }, PrimaryActionStyle.Destructive))
                    PrimaryActionRow(PrimaryAction("Save", {}, enabled = false))
                }
            }
        }

        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(1, deleted)
        composeRule.onNodeWithText("Save").assertIsNotEnabled()
        composeRule.onNodeWithText("Delete").assertIsEnabled()
        val width = buttonSizes().first().width
        assertTrue(width >= 288.dp)
    }

    /** The size of every tappable node on screen: here the buttons. */
    private fun buttonSizes(): List<Size> =
        composeRule
            .onAllNodes(hasClickAction())
            .fetchSemanticsNodes()
            .map { node ->
                with(composeRule.density) { Size(node.boundsInRoot.width.toDp(), node.boundsInRoot.height.toDp()) }
            }

    private data class Size(
        val width: Dp,
        val height: Dp,
    )
}
