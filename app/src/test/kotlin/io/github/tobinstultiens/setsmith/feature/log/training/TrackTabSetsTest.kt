package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The set list and the keyboard behaviour of the Track tab (UI-04), drawn from a fixed state on a 360 x 640 dp screen. */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabSetsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = TrackCalls()
    private var selected by mutableStateOf<Long?>(null)
    private val keyboard = RecordingKeyboard()

    private fun show(
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        sets: Int = 4,
        markSetsComplete: Boolean = false,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                SetsmithTheme {
                    TrackTabScreen(trackState(type, benchSets(sets), selected, markSetsComplete), calls)
                }
            }
        }
    }

    private fun row(number: Int): SemanticsNodeInteraction {
        val set = benchSets(4)[number - 1]
        val weight = if (set.weightKg % 1.0 == 0.0) set.weightKg.toInt().toString() else set.weightKg.toString()
        return composeRule.onNodeWithContentDescription("$number, $weight kg, ${set.reps} reps")
    }

    @Test
    fun `a thin divider of 1 dp ends every set row`() {
        show()

        val tops = (1..4).map { row(it).getBoundsInRoot().top }
        for ((above, below) in tops.zipWithNext()) assertEquals(49f, (below - above).value, 0.1f)
    }

    @Test
    fun `a set row has a number, values in columns and the hint says how to reorder`() {
        show()

        row(1).assertExists()
        composeRule.onNodeWithText("Sets").assertDoesNotExist()
        composeRule.onNodeWithText("Reorder").assertDoesNotExist()
        // The hint ends the list; with the effort row (EFF-02) above four sets it is below the fold of 640 dp.
        val hint = "Tap a set to change it. Press and hold to reorder."
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(hint))
        composeRule.onNodeWithText(hint).assertIsDisplayed()
    }

    @Test
    fun `the selected set is selected and the others are not`() {
        selected = 2
        show()

        row(2).assertIsSelected()
        row(1).assertIsNotSelected()
        row(3).assertIsNotSelected()
    }

    @Test
    fun `tapping a set selects it`() {
        show()

        row(3).performClick()

        assertEquals(listOf(3L), calls.taps)
    }

    @Test
    fun `pressing and holding a set and dragging it two places down stores the new order`() {
        show()

        row(1).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            val step = (2 * height + viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()

        assertEquals(listOf(listOf(2L, 3L, 1L, 4L)), calls.reorders)
        assertTrue("a drag does not select the set", calls.taps.isEmpty())
    }

    @Test
    fun `pressing and holding a set without moving is neither a tap nor a drag, so it selects and reorders nothing`() {
        show()

        row(2).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            up()
        }
        composeRule.waitForIdle()

        assertTrue("a long press is not a tap", calls.taps.isEmpty())
        assertTrue(calls.reorders.isEmpty())
    }

    @Test
    fun `a short press and a swipe do not reorder`() {
        show()

        row(2).performTouchInput {
            down(center)
            moveBy(Offset(0f, 3 * height.toFloat()))
            up()
        }
        composeRule.waitForIdle()

        assertTrue(calls.reorders.isEmpty())
    }

    @Test
    fun `talkback moves a set up and down, and the ends offer one way`() {
        show()

        row(2).performCustomAccessibilityActionWithLabel("Move set 2 up")
        row(3).performCustomAccessibilityActionWithLabel("Move set 3 down")
        assertEquals(listOf(2L to -1, 3L to 1), calls.moves)

        assertEquals(listOf("Move set 1 down"), actionLabels(row(1)))
        assertEquals(listOf("Move set 4 up"), actionLabels(row(4)))
    }

    private fun actionLabels(node: SemanticsNodeInteraction) =
        node.fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }

    @Test
    fun `the checkbox and the comment marker keep their own 48 dp targets and do not select the set`() {
        show(markSetsComplete = true)

        for (control in listOf(
            composeRule.onNodeWithContentDescription("Mark set 2 complete"),
            composeRule.onNodeWithContentDescription("Add comment to set 2"),
        )) {
            val touch = control.fetchSemanticsNode().touchBoundsInRoot
            val density = composeRule.density.density
            assertTrue(touch.width / density >= 47.5f && touch.height / density >= 47.5f)
            control.performClick()
        }
        assertTrue("neither selects the set", calls.taps.isEmpty())
    }

    @Test
    fun `saving closes the keyboard and takes the focus off the field`() {
        show()
        composeRule.onNodeWithContentDescription("Weight (kg)").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithContentDescription("Weight (kg)").assertIsFocused()

        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithContentDescription("Weight (kg)").assertIsNotFocused()
        assertEquals(1, keyboard.hides)
        assertEquals(listOf("save"), calls.saves)
    }

    @Test
    fun `updating closes the keyboard and takes the focus off the field`() {
        selected = 2
        show()
        composeRule.onNodeWithContentDescription("Reps").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithContentDescription("Reps").assertIsFocused()

        composeRule.onNodeWithText("Update").performClick()

        composeRule.onNodeWithContentDescription("Reps").assertIsNotFocused()
        assertEquals(1, keyboard.hides)
        assertEquals(listOf("update"), calls.saves)
    }

    @Test
    fun `clear and delete leave the keyboard alone`() {
        show()
        composeRule.onNodeWithContentDescription("Reps").performSemanticsAction(SemanticsActions.RequestFocus)

        composeRule.onNodeWithText("Clear").performClick()

        assertEquals(0, keyboard.hides)
        assertFalse(calls.saves.contains("save"))
    }

    @Test
    fun `delete, like clear, leaves the keyboard and the focus alone`() {
        selected = 2
        show()
        composeRule.onNodeWithContentDescription("Reps").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithContentDescription("Reps").assertIsFocused()

        composeRule.onNodeWithText("Delete").performClick()

        composeRule.onNodeWithContentDescription("Reps").assertIsFocused()
        assertEquals(0, keyboard.hides)
        assertEquals(listOf("delete"), calls.saves)
    }

    @Test
    fun `the worst case row, with every control, 1000 kg and 100 reps at font scale 2, fits 360 dp`() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                SetsmithTheme {
                    val sets =
                        benchSets(2) { index, set ->
                            if (index == 1) {
                                set.copy(weightKg = 1000.0, reps = 100, comment = "Felt heavy", isPersonalRecord = true)
                            } else {
                                set
                            }
                        }
                    TrackTabScreen(trackState(ExerciseType.WEIGHT_AND_REPS, sets, markSetsComplete = true), calls)
                }
            }
        }
        composeRule.onNodeWithContentDescription("1000 kg, 100 reps", substring = true).assertExists()
        for (text in listOf("1000", "kg", "100", "reps")) {
            val nodes = composeRule.onAllNodesWithText(text, useUnmergedTree = true)
            for (index in 0 until nodes.fetchSemanticsNodes().size) {
                val node = nodes[index]
                val layout = node.textLayout()
                assertEquals("$text wraps", 1, layout.lineCount)
                assertTrue("$text is cut off", layout.getLineRight(0) - layout.getLineLeft(0) <= layout.size.width + 1)
                val bounds = node.getUnclippedBoundsInRoot()
                assertTrue("$text starts outside", bounds.left >= 0.dp)
                assertTrue("$text ends outside", bounds.right <= 360.dp)
            }
        }
    }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    private class RecordingKeyboard : SoftwareKeyboardController {
        var hides = 0

        override fun show() = Unit

        override fun hide() {
            hides++
        }
    }
}
