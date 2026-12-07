package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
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
 * A routine's plan on the Track tab of a 360 x 640 dp screen (EFF-04, board `Main.dc.html`): the targets of the planned
 * set the form stands on in the labels' room ("target 8–12" after "Reps", "Effort · target 8" on the chip, EFF-07) adding
 * no height, the target choice in the chip's pop-up dashed and
 * read "8, the target", and a planned drop as a grey row with its percentage.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabPlanTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val plan = SetPlan(RepRange.of(8, 12), Effort.of(8))
    private var target by mutableStateOf(plan)

    /** Set 1 done, set 2 planned with the plan [target], and its planned drop to 50%. */
    private fun sets(): List<WorkoutSet> {
        val (done, planned) = benchSets(2)
        return listOf(
            done,
            planned.copy(isPlanned = true, plan = target),
            planned.copy(
                id = 3,
                weightKg = 30.0,
                isPlanned = true,
                setType = SetType.DROP,
                parentSetId = planned.id,
                dropPercent = 50,
            ),
        )
    }

    private fun show() {
        composeRule.setContent {
            SetsmithTheme {
                TrackTabScreen(trackState(ExerciseType.WEIGHT_AND_REPS, sets()).copy(standingSetId = 2))
            }
        }
    }

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    /** The effort chip (EFF-07), by what TalkBack reads. */
    private fun chip() = composeRule.onNode(hasContentDescription("Effort,", substring = true) and hasClickAction())

    /** The choice 8 in the effort chip's pop-up, the target, by what TalkBack reads. */
    private fun targetChoice() =
        composeRule.onNode(
            hasContentDescription("8, the target") and hasAnyAncestor(hasContentDescription("Effort, 6 to 10")),
        )

    /** The choice 8 in the pop-up when it is not the target. */
    private fun plainEight() =
        composeRule.onNode(hasText("8") and hasAnyAncestor(hasContentDescription("Effort, 6 to 10")))

    @Test
    fun `the targets stand in the labels' room and add no height`() {
        show()
        composeRule.onNodeWithText("target 8–12", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Effort · target 8", useUnmergedTree = true).assertExists()
        val withTargets = chip().bounds() to composeRule.onNodeWithText("Save").bounds()

        composeRule.runOnIdle { target = SetPlan.None }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("target 8–12", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Effort · target 8", useUnmergedTree = true).assertDoesNotExist()
        val without = chip().bounds() to composeRule.onNodeWithText("Save").bounds()

        assertEquals("chip as high", without.first.height.value, withTargets.first.height.value, 0.5f)
        assertEquals("buttons in the same place", without.second.top.value, withTargets.second.top.value, 0.5f)
    }

    @Test
    fun `TalkBack reads the target in the chip and the target choice as the target, not chosen`() {
        show()
        chip().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Effort, not set, target 8")),
        )
        chip().performClick()

        targetChoice().assertExists()
        targetChoice().assertIsNotSelected()
    }

    @Test
    fun `the target choice is drawn with a ring around its number`() {
        show()
        chip().performClick()
        val marked = targetChoice().captureToImage().toPixelMap()
        composeRule.runOnIdle { target = plan.copy(effort = null) }
        composeRule.waitForIdle()
        val plain = plainEight().captureToImage().toPixelMap()

        // The same choice, the same number: only the target ring differs, and it lies around the number.
        assertEquals(marked.width, plain.width)
        val differing =
            (0 until marked.width)
                .flatMap { x -> (0 until marked.height).map { y -> x to y } }
                .filter { (x, y) -> marked[x, y] != plain[x, y] }
        assertTrue("the target is drawn differently", differing.isNotEmpty())
        val middle = (marked.width / 4 until marked.width * 3 / 4)
        assertTrue("the difference is a ring around the number", differing.any { (x, _) -> x !in middle })
    }

    @Test
    fun `a planned drop is a grey row with its percentage, read out`() {
        show()

        composeRule.onNodeWithText("50%", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithContentDescription("planned, 30 kg", substring = true).assertExists()
        composeRule.onNodeWithContentDescription("50%", substring = true).assertExists()
    }
}
