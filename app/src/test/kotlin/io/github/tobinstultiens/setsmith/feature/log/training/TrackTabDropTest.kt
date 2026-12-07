package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Drop sets on the Track tab of a 360 x 640 dp screen (EFF-03, mock-ups `Main.dc.html` and `DropSheet.dc.html`): the
 * three buttons on one row, the pop-up "Drop to", the drop state of the form and the drop rows under their set.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabDropTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = TrackCalls()
    private var type by mutableStateOf(ExerciseType.WEIGHT_AND_REPS)
    private var selected by mutableStateOf<Long?>(null)
    private var drop by mutableStateOf(DropUi(isAvailable = true, canDrop = true))
    private var markComplete by mutableStateOf(false)
    private var showEffort by mutableStateOf(true)

    /** Set 1 (57.5 kg) with two drops (ids 4 and 5), then sets 2 and 3. */
    private val chain: List<WorkoutSet> =
        benchSets(3) { index, set -> set.copy(isPersonalRecord = index == 0, effort = Effort.of(9)) } +
            listOf(
                dropOf(id = 4, weightKg = 40.0, reps = 10, order = 0),
                dropOf(id = 5, weightKg = 30.0, reps = 8, order = 1),
            )

    private fun dropOf(
        id: Long,
        weightKg: Double,
        reps: Int,
        order: Int,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = benchSets(1).single().date,
        weightKg = weightKg,
        reps = reps,
        parentSetId = 1,
        setType = SetType.DROP,
        order = order,
        isPersonalRecord = true,
        effort = Effort.of(10),
    )

    private fun show(
        sets: List<WorkoutSet> = benchSets(3),
        fontScale: Float = 1f,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SetsmithTheme {
                    TrackTabScreen(
                        trackState(
                            type,
                            sets,
                            selected,
                            markSetsComplete = markComplete,
                            showEffort = showEffort,
                            drop = drop,
                        ),
                        calls,
                    )
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    private fun button(text: String) = composeRule.onNode(hasText(text) and hasClickAction())

    /** The three buttons share one row inside the screen, the first twice as wide, each at least 48 dp high. */
    private fun assertThreeOnOneRow(
        first: String,
        middle: String,
        last: String,
    ) {
        val (a, b, c) = listOf(first, middle, last).map { button(it).bounds() }
        assertEquals("one row", a.top.value, b.top.value, 0.5f)
        assertEquals("one row", a.top.value, c.top.value, 0.5f)
        assertEquals("same height", a.height.value, b.height.value, 0.5f)
        assertEquals("same height", a.height.value, c.height.value, 0.5f)
        assertTrue("in order", a.right <= b.left && b.right <= c.left)
        assertTrue("$last ends inside the screen", c.right <= 360.dp)
        assertTrue("48 dp high", a.height >= 48.dp)
        assertEquals("$middle and $last as wide", b.width.value, c.width.value, 0.5f)
        assertTrue("$first about twice as wide", a.width >= b.width * 1.8f)
    }

    @Test
    fun `with Track effort off the drop state never says Effort, the line takes the label's place`() {
        showEffort = false
        drop = DropUi(isAvailable = true, canDrop = true, active = DropStateUi(3, 60.0, 50))
        show()

        composeRule.onNodeWithText("Effort", useUnmergedTree = true).assertDoesNotExist()
        val line = composeRule.onNodeWithText("Drop of set 3: to failure", useUnmergedTree = true).bounds()
        val notADrop = composeRule.onNodeWithText("Not a drop", useUnmergedTree = true).bounds()
        assertTrue("Not a drop at the end of the line's row", notADrop.left > line.right && notADrop.top < line.bottom)
        assertThreeOnOneRow("Save drop", "Drop", "Clear")
    }

    @Test
    fun `the reorder hint needs two sets, a set with drops counting once`() {
        show(benchSets(1) + listOf(dropOf(id = 4, weightKg = 40.0, reps = 10, order = 0)))
        // The list's end: the drop's row.
        composeRule
            .onNode(
                hasScrollToNodeAction(),
            ).performScrollToNode(hasContentDescription("drop of set 1, 40 kg, 10 reps"))
        composeRule.onNodeWithText(HINT).assertDoesNotExist()
    }

    @Test
    fun `the reorder hint shows with two sets and their drops`() {
        show(chain)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(HINT))
        composeRule.onNodeWithText(HINT).assertExists()
    }

    @Test
    fun `Save, Drop and Clear share one row, Update, Drop and Delete with a set selected`() {
        show()
        assertThreeOnOneRow("Save", "Drop", "Clear")
        composeRule.runOnIdle { selected = 2L }
        composeRule.waitForIdle()
        assertThreeOnOneRow("Update", "Drop", "Delete")
    }

    @Test
    fun `the three buttons still share one row at font scale 1_3`() {
        show(fontScale = 1.3f)
        assertThreeOnOneRow("Save", "Drop", "Clear")
    }

    @Test
    fun `Drop opens the pop-up, is disabled without a set and absent for an exercise without weight`() {
        drop = DropUi(isAvailable = true, canDrop = false)
        show(sets = emptyList())
        button("Drop").assertIsNotEnabled()

        composeRule.runOnIdle { drop = DropUi(isAvailable = true, canDrop = true) }
        button("Drop").assertIsEnabled().performClick()
        assertEquals(listOf("drop"), calls.drops)

        composeRule.runOnIdle {
            type = ExerciseType.TIME
            drop = DropUi()
        }
        composeRule.onNodeWithText("Drop").assertDoesNotExist()
        button("Save").assertExists()
    }

    @Test
    fun `the pop-up says which set it drops from and offers each step with its weight, three to a row`() {
        drop =
            DropUi(
                isAvailable = true,
                canDrop = true,
                sheet =
                    DropSheetUi(
                        setNumber = 3,
                        setWeightKg = 60.0,
                        steps = listOf(DropStepUi(70, 42.5), DropStepUi(50, 30.0), DropStepUi(30, 17.5)),
                    ),
            )
        show()

        composeRule.onNodeWithText("Drop to").assertExists()
        composeRule.onNodeWithText("From set 3, 60 kg. Rounded to your weight step.").assertExists()
        val steps =
            listOf("70%, 42.5 kg", "50%, 30 kg", "30%, 17.5 kg").map {
                composeRule.onNodeWithContentDescription(it).bounds()
            }
        for (step in steps) {
            assertEquals("one row", steps.first().top.value, step.top.value, 0.5f)
            assertTrue("72 dp high", step.height >= 72.dp)
            assertTrue("inside the screen", step.right <= 360.dp)
        }
        composeRule.onNodeWithContentDescription("50%, 30 kg").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf("step 50", "dismiss"), calls.drops)
    }

    @Test
    fun `in the drop state the notes, the drop line, Not a drop and Save drop replace the effort chip`() {
        drop = DropUi(isAvailable = true, canDrop = true, active = DropStateUi(3, 60.0, 50))
        show()

        composeRule.onNodeWithText("50% of 60 kg").assertExists()
        composeRule.onNodeWithText("as many as you can").assertExists()
        composeRule.onNodeWithText("Drop of set 3: to failure").assertExists()
        composeRule.onNodeWithContentDescription("Effort, 6 to 10").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Effort, not set").assertDoesNotExist()
        // As on the board: "Effort" stays, the drop line under it, "Not a drop" at the end of the same row.
        val effort = composeRule.onNodeWithText("Effort", useUnmergedTree = true).bounds()
        val line = composeRule.onNodeWithText("Drop of set 3: to failure", useUnmergedTree = true).bounds()
        val notADrop = composeRule.onNodeWithText("Not a drop", useUnmergedTree = true).bounds()
        assertTrue("the line under Effort", line.top >= effort.bottom && line.left == effort.left)
        assertTrue("Not a drop at the end of the row", notADrop.left > line.right && notADrop.top < line.bottom)
        assertThreeOnOneRow("Save drop", "Drop", "Clear")
        // The notes sit on the label's line, after the label.
        val label = composeRule.onNodeWithText("Weight (kg)").bounds()
        val note = composeRule.onNodeWithText("50% of 60 kg").bounds()
        assertTrue("note after the label", note.left >= label.right)
        assertTrue("note on the label's line", note.top < label.bottom && note.bottom > label.top)
        assertTrue("note inside the screen", note.right <= 360.dp)

        button("Not a drop").performClick()
        button("Save drop").performClick()
        assertEquals(listOf("not a drop"), calls.drops)
        assertEquals(listOf("save"), calls.saves)

        composeRule.runOnIdle { drop = drop.copy(active = DropStateUi(3, 60.0, null)) }
        composeRule.onNodeWithText("from 60 kg").assertExists()
    }

    @Test
    fun `drops sit under their set with an arrow and the word drop, without a number, record or effort`() {
        show(sets = chain)

        composeRule.onNodeWithContentDescription("drop of set 1, 40 kg, 10 reps").assertExists()
        composeRule.onNodeWithContentDescription("drop of set 1, 30 kg, 8 reps").assertExists()
        // The sets keep their numbers: 2 and 3 come after the chain.
        composeRule
            .onNodeWithContentDescription("2, 60 kg, 8 reps, effort 9", substring = true)
            .assertExists()
        val set = composeRule.onNodeWithContentDescription("1, 57.5 kg", substring = true).bounds()
        val first = composeRule.onNodeWithContentDescription("drop of set 1, 40 kg, 10 reps").bounds()
        val second = composeRule.onNodeWithContentDescription("drop of set 1, 30 kg, 8 reps").bounds()
        val next = composeRule.onNodeWithContentDescription("2, 60 kg", substring = true).bounds()
        assertTrue("drops directly under the set, in order", set.bottom <= first.top && first.bottom <= second.top)
        assertTrue("the next set after the drops", second.bottom <= next.top)
        assertEquals(2, composeRule.onAllNodesWithText("↳", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(2, composeRule.onAllNodesWithText("drop", useUnmergedTree = true).fetchSemanticsNodes().size)
        // A drop is never a record and shows no effort, whatever is stored: only set 1 has a trophy.
        assertEquals(
            1,
            composeRule.onAllNodesWithContentDescription("Record history", substring = true).fetchSemanticsNodes().size,
        )
        composeRule.onNodeWithText("@10", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `with Mark sets complete a drop has no checkbox of its own`() {
        markComplete = true
        show(sets = chain)
        assertEquals(3, composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().size)
    }

    @Test
    fun `a drop is tapped like a set, but offers no moves of its own`() {
        show(sets = chain)
        composeRule.onNodeWithContentDescription("drop of set 1, 40 kg, 10 reps").performClick()
        assertEquals(listOf(4L), calls.taps)
        val drop = composeRule.onNodeWithContentDescription("drop of set 1, 40 kg, 10 reps").fetchSemanticsNode()
        val actions =
            drop.config
                .getOrElseNullable(SemanticsActions.CustomActions) { null }
                .orEmpty()
                .map { it.label }
        assertTrue("no moves on a drop: $actions", actions.none { it.startsWith("Move") })
        val set = composeRule.onNode(hasContentDescription("1, 57.5 kg", substring = true)).fetchSemanticsNode()
        val setActions =
            set.config
                .getOrElseNullable(SemanticsActions.CustomActions) { null }
                .orEmpty()
                .map { it.label }
        assertTrue("the set moves: $setActions", setActions.any { it.startsWith("Move") })
    }
}

private const val HINT = "Tap a set to change it. Press and hold to reorder."
