package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the trophy, checkbox and comment icon all fit on a narrow row`() {
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 12,
                    summary = "122.5 kg x 10",
                    onClick = {},
                    modifier = Modifier.width(320.dp),
                    isPersonalRecord = true,
                    onCommentClick = {},
                    isCompleted = true,
                    onCompletedChange = {},
                )
            }
        }

        val summary = composeRule.onNodeWithText("122.5 kg x 10", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val trophy =
            composeRule
                .onNodeWithContentDescription(
                    "Personal record",
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()
        val checkbox = composeRule.onNodeWithContentDescription("Mark set 12 complete").getUnclippedBoundsInRoot()
        val comment = composeRule.onNodeWithContentDescription("Add comment to set 12").getUnclippedBoundsInRoot()

        // Side by side without overlapping, inside the row.
        assertTrue(summary.right <= trophy.left)
        assertTrue(trophy.right <= checkbox.left)
        assertTrue(checkbox.right <= comment.left)
        assertTrue(comment.right <= 320.dp)
    }

    @Test
    fun `while reordering, the trophy and the drag handle fit on a narrow row with a long summary`() {
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 12,
                    summary = "122.5 kg x 10",
                    onClick = {},
                    modifier = Modifier.width(320.dp),
                    comment = "A long comment that would take the whole row if it could",
                    isPersonalRecord = true,
                    trailing = { Box(Modifier.size(48.dp).testTag("handle")) },
                )
            }
        }

        val summary = composeRule.onNodeWithText("122.5 kg x 10", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val trophy =
            composeRule
                .onNodeWithContentDescription("Personal record", useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        val handle = composeRule.onNodeWithTag("handle").getUnclippedBoundsInRoot()
        assertTrue(summary.right <= trophy.left)
        assertTrue(trophy.right <= handle.left)
        assertTrue(handle.right <= 320.dp)
        assertEquals(48.dp, handle.width)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `a long press and the move actions belong to the row TalkBack reads as one item`() {
        var longPressed = 0
        var moved = 0
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 2,
                    summary = "80 kg x 5",
                    onClick = {},
                    onLongClick = { longPressed++ },
                    onLongClickLabel = "Select",
                    contentModifier = Modifier.moveActions("Move set 2 up", "Move set 2 down", 1, 3) { moved += it },
                )
            }
        }

        val row = composeRule.onNodeWithContentDescription("2, 80 kg x 5")
        row.performTouchInput { longClick() }
        assertEquals(1, longPressed)
        row.performCustomAccessibilityActionWithLabel("Move set 2 up")
        row.performCustomAccessibilityActionWithLabel("Move set 2 down")
        row.performCustomAccessibilityActionWithLabel("Move set 2 down")
        assertEquals(1, moved)
    }

    @Test
    fun `the trophy is its own 48 dp button and the rest of the row still selects the set`() {
        var rowClicks = 0
        var trophyClicks = 0
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 3,
                    summary = "80 kg x 5",
                    onClick = { rowClicks++ },
                    modifier = Modifier.width(320.dp),
                    isPersonalRecord = true,
                    onRecordClick = { trophyClicks++ },
                    recordClickLabel = "Record history for 5 reps",
                    onCommentClick = {},
                    onCompletedChange = {},
                )
            }
        }

        val trophy = composeRule.onNodeWithContentDescription("Record history for 5 reps")
        trophy.performClick()
        assertEquals(1, trophyClicks)
        assertEquals(0, rowClicks)
        // The icon is drawn 40 dp; the touch area the system uses is 48 dp in both directions.
        val touch = trophy.fetchSemanticsNode().touchBoundsInRoot
        val minimum = with(composeRule.density) { 48.dp.toPx() }
        assertTrue(touch.width >= minimum)
        assertTrue(touch.height >= minimum)
        // The row's description says "Personal record"; the trophy button does not say it a second time.
        composeRule
            .onAllNodesWithContentDescription("Personal record", substring = true, useUnmergedTree = true)
            .assertCountEquals(1)

        composeRule.onNodeWithText("80 kg x 5", useUnmergedTree = true).performClick()
        assertEquals(1, rowClicks)
        assertEquals(1, trophyClicks)
    }

    @Test
    fun `a set that is no record has no trophy button even with a record action`() {
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 1,
                    summary = "80 kg x 5",
                    onClick = {},
                    onRecordClick = {},
                    recordClickLabel = "Record history for 5 reps",
                )
            }
        }

        composeRule.onNodeWithContentDescription("Record history for 5 reps").assertDoesNotExist()
    }

    @Test
    fun `without a record action the trophy stays a plain mark`() {
        composeRule.setContent {
            SetsmithTheme { SetRow(number = 1, summary = "80 kg x 5", onClick = {}, isPersonalRecord = true) }
        }

        composeRule.onNodeWithContentDescription("Personal record", useUnmergedTree = true).assertHasNoClickAction()
    }
}
