package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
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
import org.robolectric.annotation.GraphicsMode

/**
 * The effort row and the effort mark of the Track tab on a 360 x 640 dp screen (EFF-02): where the row sits, how
 * TalkBack reads it, that it is one line at font scale 1.0 and 1.3 and leaves the buttons on screen, the "@8" on a
 * saved set, and that "Track effort" off hides both.
 *
 * Text is measured with Robolectric's native graphics. What these tests cannot prove: Robolectric lays text out with
 * its own fonts, close to but not the same as a device's Roboto, so a line that fits here by a few dp might not on a
 * phone, and nothing here looks at the pixels. The device screenshots in `docs/design/effort-drop-sets/built/` cover
 * that for 360 dp at font scale 1.0 and 1.3.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabEffortTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = TrackCalls()
    private var type by mutableStateOf(ExerciseType.WEIGHT_AND_REPS)
    private var effort by mutableStateOf<Effort?>(null)
    private var selected by mutableStateOf<Long?>(null)
    private var showEffort by mutableStateOf(true)

    private val eight = checkNotNull(Effort.of(8))

    /** Set 1 has effort 8, set 2 effort 9, set 3 none. */
    private val sets =
        benchSets(3) { index, set -> set.copy(effort = listOf(Effort.of(8), Effort.of(9), null)[index]) }

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SetsmithTheme {
                    TrackTabScreen(
                        trackState(type, sets, selected, showEffort = showEffort, effort = effort),
                        calls,
                    )
                }
            }
        }
    }

    private fun group() = composeRule.onNodeWithContentDescription(GROUP)

    private fun choice(value: Int) =
        composeRule.onNode(hasText(value.toString()) and hasAnyAncestor(hasContentDescription(GROUP)))

    private fun label() = composeRule.onNodeWithText("Effort")

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.first()
    }

    /** The width [node]'s text needs on one line. */
    private fun neededWidth(node: SemanticsNodeInteraction): Dp =
        with(composeRule.density) {
            node
                .textLayout()
                .multiParagraph.intrinsics.maxIntrinsicWidth
                .toDp()
        }

    /** The unmerged text node of [value] whose centre lies inside [circle]. */
    private fun numberIn(
        value: Int,
        circle: DpRect,
    ): SemanticsNodeInteraction {
        val nodes = composeRule.onAllNodesWithText(value.toString(), useUnmergedTree = true)
        val index =
            nodes.fetchSemanticsNodes().indexOfFirst { node ->
                val centre = with(composeRule.density) { node.boundsInRoot.center.let { it.x.toDp() to it.y.toDp() } }
                centre.first in circle.left..circle.right && centre.second in circle.top..circle.bottom
            }
        check(index >= 0) { "no text $value inside its circle" }
        return nodes[index]
    }

    /** Label and choices share one line: the label lies inside the 48 dp band of the choices, before the first one. */
    private fun assertOneLine(what: String) {
        val label = label().bounds()
        val choices = (6..10).map { choice(it).bounds() }
        val band = choices.first()
        for (each in choices) assertEquals("$what: choices on one line", band.top.value, each.top.value, 0.5f)
        assertTrue("$what: label above the choices' line", label.top >= band.top - 1.dp)
        assertTrue("$what: label below the choices' line", label.bottom <= band.bottom + 1.dp)
        assertTrue("$what: label overlaps the choices", label.right <= band.left)
        // The cached text layout of a FlowRow item can be the one of its intrinsic measurement, so compare the drawn
        // width with the width the word needs on one line instead: drawn at least that wide, it is neither cut nor
        // wrapped.
        val needed = neededWidth(label())
        assertTrue("$what: label drawn ${label.width} wide, needs $needed", label.width >= needed - 0.5.dp)
        assertEquals("$what: label clipped", label.width.value, label().getUnclippedBoundsInRoot().width.value, 0.5f)
        for ((index, value) in (6..10).withIndex()) {
            // The number is merged into its choice; its own text layout is on the unmerged node inside the circle.
            val number = numberIn(value, choices[index])
            val needed = neededWidth(number)
            val drawn = number.getUnclippedBoundsInRoot()
            assertTrue("$what: $value drawn ${drawn.width} wide, needs $needed", drawn.width >= needed - 0.5.dp)
            val circle = choices[index]
            assertTrue("$what: $value leaves its circle", drawn.left >= circle.left && drawn.right <= circle.right)
        }
        assertTrue("$what: row ends inside the screen", choices.last().right <= 360.dp)
    }

    @Test
    fun `the row sits between the last input and the buttons, label at the start and choices 6 to 10 at the end`() {
        show()

        val group = group().bounds()
        val save = composeRule.onNodeWithText("Save").bounds()
        val reps = composeRule.onNodeWithContentDescription("Increase Reps").bounds()
        assertTrue("under the reps", group.top >= reps.bottom)
        assertTrue("above the buttons", group.bottom <= save.top)

        val label = label().bounds()
        assertEquals("label at the start", 16f, label.left.value, 1f)
        val choices = (6..10).map { choice(it).bounds() }
        assertEquals("choices in order", choices.sortedBy { it.left }, choices)
        assertEquals("last choice at the end", 344f, choices.last().right.value, 1f)
        for ((index, each) in choices.withIndex()) {
            assertTrue("choice ${index + 6} at least 48 dp wide", each.width >= 48.dp)
            assertTrue("choice ${index + 6} at least 48 dp high", each.height >= 48.dp)
        }
    }

    @Test
    fun `TalkBack reads one group named Effort and each choice by its number with its selected state`() {
        effort = eight
        show()

        group().assertExists()
        // The drawn label is hidden from TalkBack: the group's name already says "Effort".
        assertTrue(label().fetchSemanticsNode().config.contains(SemanticsProperties.HideFromAccessibility))
        assertTrue(group().fetchSemanticsNode().config.contains(SemanticsProperties.SelectableGroup))
        choice(8).assertIsSelected()
        for (value in listOf(6, 7, 9, 10)) choice(value).assertIsNotSelected()
        // The chosen one keeps its click action, so TalkBack can clear it too (a radio button role would drop it).
        choice(8).assertHasClickAction()
        assertFalse(choice(8).fetchSemanticsNode().config.contains(SemanticsProperties.Role))
    }

    @Test
    fun `a tap chooses an effort and a tap on the chosen one clears it`() {
        show()
        choice(9).performClick()
        composeRule.runOnIdle { effort = eight }
        choice(8).performClick()

        assertEquals(listOf(Effort.of(9), null), calls.efforts)
    }

    @Test
    fun `every type shows the row, on one line at font scale 1`() {
        show()
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            group().assertExists()
            assertOneLine("$current")
        }
    }

    @Test
    fun `with weight and reps the row and the buttons are on screen without scrolling, adding and editing`() {
        effort = eight
        show()
        val screen = composeRule.onRoot().bounds().height
        for (isSelected in listOf(null, 1L)) {
            composeRule.runOnIdle { selected = isSelected }
            composeRule.waitForIdle()
            val action = composeRule.onNodeWithText(if (isSelected == null) "Save" else "Update").bounds()
            assertTrue("buttons end at ${action.bottom} of $screen", action.bottom <= screen)
            assertTrue("effort row on screen", group().bounds().bottom <= action.top)
        }
    }

    @Test
    fun `at font scale 1_3 the row is still one line and nothing is cut`() {
        effort = eight
        show(fontScale = 1.3f)
        for (current in ExerciseType.entries) {
            composeRule.runOnIdle { type = current }
            composeRule.waitForIdle()
            assertOneLine("$current at 1.3")
        }
    }

    @Test
    fun `at font scale 2 the choices go under the label instead of cutting it`() {
        show(fontScale = 2f)

        val label = label().bounds()
        val choices = (6..10).map { choice(it).bounds() }
        assertTrue("choices under the label", choices.first().top >= label.bottom)
        for (each in choices) assertTrue("choice inside the screen", each.left >= 0.dp && each.right <= 360.dp)
        val needed = neededWidth(label())
        assertTrue("label drawn ${label.width} wide, needs $needed", label.width >= needed - 0.5.dp)
    }

    @Test
    fun `a saved set shows its effort as @8 and TalkBack reads it as effort 8`() {
        show()

        composeRule.onNodeWithContentDescription("1, 57.5 kg, 9 reps, effort 8").assertExists()
        composeRule.onNodeWithContentDescription("2, 60 kg, 8 reps, effort 9").assertExists()
        composeRule.onNodeWithContentDescription("3, 62.5 kg, 7 reps").assertExists()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("@9", useUnmergedTree = true).assertExists()
        // The mark sits after the reps, inside the row.
        val reps = composeRule.onAllNodesWithText("reps", useUnmergedTree = true)[0].bounds()
        val mark = composeRule.onNodeWithText("@8", useUnmergedTree = true).bounds()
        assertTrue(mark.left >= reps.right)
        assertTrue(mark.right <= 360.dp)
    }

    @Test
    fun `with Track effort off there is no row and no mark, and the stored efforts are not read out`() {
        showEffort = false
        effort = eight
        show()

        group().assertDoesNotExist()
        label().assertDoesNotExist()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("@9", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("1, 57.5 kg, 9 reps").assertExists()

        composeRule.runOnIdle { showEffort = true }
        group().assertExists()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertExists()
    }

    private companion object {
        const val GROUP = "Effort, 6 to 10"
    }
}
