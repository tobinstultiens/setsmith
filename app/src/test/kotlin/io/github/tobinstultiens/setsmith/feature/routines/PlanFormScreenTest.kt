package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEntry
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
 * The plan form of a routine's set on a 360 x 640 dp screen (EFF-04, board `Plan.dc.html`): the two reps values on one
 * row at font scale 1.0 and 1.3, the buttons of the two states, the drop toggles largest first, the list's lines with
 * the drops on a second line and the effort mark, and "Use for all sets" with its confirmation.
 *
 * Text is measured with Robolectric's own fonts; the device screenshots in `docs/design/effort-drop-sets/built/`
 * (`plan-*.png`) cover the pixels at 360 dp.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class PlanFormScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sets =
        (1..3).map { n ->
            PredefinedSet(id = n.toLong(), routineExerciseId = 1, position = n, values = PredefinedSetValues(reps = 8))
        }
    private val summaries =
        List(3) { index ->
            PlanSummary(
                PredefinedSetValues(reps = 8),
                RepRange.of(8, 12),
                Effort.of(8),
                if (index ==
                    2
                ) {
                    listOf(50)
                } else {
                    emptyList()
                },
            )
        }
    private var state by
        mutableStateOf(
            PredefinedSetsUiState(
                isLoading = false,
                exerciseName = "Lat Pulldown",
                type = ExerciseType.WEIGHT_AND_REPS,
                weightUnits = UnitSystem.METRIC,
                weightIncrement = 2.5,
                sets = sets,
                entry = PredefinedSetEntryUi(reps = 8),
                routineName = "Upper Lower",
                dayName = "Upper",
                range = RepRangeEntry(8, 12),
                effort = Effort.of(8),
                showEffort = true,
                dropOptions = listOf(70, 50, 30),
                drops = PlannedDrops.of(listOf(50))!!,
                summaries = summaries,
            ),
        )
    private val toggled = mutableListOf<Int>()
    private var useForAll = 0

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SetsmithTheme {
                    PredefinedSetsScreen(
                        state,
                        PredefinedSetsActions(
                            plan =
                                PlanFormActions(
                                    onDropToggle = { toggled += it },
                                    onUseForAll = { useForAll++ },
                                ),
                        ),
                    )
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    private fun assertRangeOnOneRow(what: String) {
        val from = composeRule.onNodeWithContentDescription("Fewest reps").bounds()
        val to = composeRule.onNodeWithContentDescription("Most reps").bounds()
        assertEquals("$what: one row", from.top.value, to.top.value, 0.5f)
        assertTrue("$what: from before to", from.right <= to.left)
        assertTrue("$what: inside the screen", from.left >= 0.dp && to.right <= 360.dp)
        for (field in listOf("Fewest reps", "Most reps")) {
            val node = composeRule.onNodeWithContentDescription(field)
            assertEquals(
                "$what: $field not clipped",
                node.bounds().width.value,
                node.getUnclippedBoundsInRoot().width.value,
                0.5f,
            )
        }
        for (button in listOf("Decrease Fewest reps", "Increase Most reps")) {
            val bounds = composeRule.onNodeWithContentDescription(button).bounds()
            assertTrue("$what: $button 48 dp", bounds.width >= 48.dp && bounds.height >= 48.dp)
        }
    }

    @Test
    fun `the two reps values share one row at 360 dp`() {
        show()
        assertRangeOnOneRow("font 1.0")
        composeRule.onNodeWithText("Upper Lower, day Upper").assertExists()
    }

    @Test
    fun `the two reps values share one row at font scale 1_3`() {
        show(fontScale = 1.3f)
        assertRangeOnOneRow("font 1.3")
    }

    /** "Effort" and its note "target for this set" stay beside the five choices, the note wrapping under the label. */
    private fun assertEffortBesideChoices(what: String) {
        val label = composeRule.onNodeWithText("Effort", useUnmergedTree = true).bounds()
        val note = composeRule.onNodeWithText("target for this set", useUnmergedTree = true).bounds()
        val group = composeRule.onNodeWithContentDescription("Effort target, 6 to 10").bounds()
        assertTrue("$what: label before the choices", label.right <= group.left)
        assertTrue("$what: note before the choices", note.right <= group.left)
        assertTrue("$what: label on the choices' line", label.top >= group.top - 1.dp && label.top < group.bottom)
        assertTrue("$what: choices inside the screen", group.right <= 360.dp)
    }

    @Test
    fun `the plan form keeps its effort row, the five choices on the form and no chip on the Reps line`() {
        show()
        // No effort chip: the Track tab's chip is read "Effort, ..." as a button and opens a pop-up.
        composeRule.onNodeWithText("Effort 8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Effort, 8").assertDoesNotExist()
        val group = composeRule.onNodeWithContentDescription("Effort target, 6 to 10").bounds()
        val reps = composeRule.onNodeWithContentDescription("Increase Most reps").bounds()
        assertTrue("the row stands on the form under the reps", group.top >= reps.bottom)
        assertEquals("the choices end the row", 344f, group.right.value, 1f)
        assertEquals("five 48 dp choices 4 dp apart", 256f, group.width.value, 1f)
    }

    @Test
    fun `the effort target's note wraps beside the choices instead of pushing them down`() {
        show()
        assertEffortBesideChoices("font 1.0")
    }

    @Test
    fun `adding shows Add and Clear, a selected set Update and Delete`() {
        show()
        composeRule.onNodeWithText("Add").assertExists()
        composeRule.onNodeWithText("Clear").assertExists()

        composeRule.runOnIdle { state = state.copy(selectedId = 3) }
        composeRule.onNodeWithText("Update").assertExists()
        composeRule.onNodeWithText("Delete").assertExists()
        composeRule.onNodeWithText("Add").assertDoesNotExist()
    }

    @Test
    fun `the drop toggles go largest first and show which are on`() {
        show()
        val toggles = listOf("70%", "50%", "30%").map { composeRule.onNodeWithText(it).bounds() }
        assertEquals(toggles.sortedBy { it.left }, toggles)
        composeRule.onNodeWithText("50%").assertIsOn()
        composeRule.onNodeWithText("70%").assertIsOff()
        composeRule.onNodeWithText("70%").performClick()
        assertEquals(listOf(70), toggled)
    }

    @Test
    fun `each set's line shows the range and the effort mark, and its drops on a second line`() {
        show()
        assertEquals(
            3,
            composeRule.onAllNodesWithText("– kg × 8–12 reps", useUnmergedTree = true).fetchSemanticsNodes().size,
        )
        val drops = composeRule.onNodeWithText("then drop to 50%", useUnmergedTree = true)
        drops.assertExists()
        val lines = composeRule.onAllNodesWithText("– kg × 8–12 reps", useUnmergedTree = true)
        val last = lines[2].bounds()
        assertTrue("the drops under the third set's line", drops.bounds().top >= last.bottom)
        assertEquals(3, composeRule.onAllNodesWithText("@8", useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun `Use for all sets is in the menu while a set is selected and asks naming the sets`() {
        show()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Use for all sets").assertIsNotEnabled()

        composeRule.runOnIdle { state = state.copy(selectedId = 1) }
        composeRule.onNodeWithText("Use for all sets").assertIsEnabled().performClick()
        assertEquals(1, useForAll)

        composeRule.runOnIdle { state = state.copy(confirmingUseForAll = true) }
        composeRule.onNodeWithText("Use for all 3 sets?").assertIsDisplayed()
    }
}
