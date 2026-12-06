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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
 * set the form stands on in the labels' room ("target 8–12", "target 8") adding no height, the target choice dashed and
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

    private fun group() = composeRule.onNodeWithContentDescription("Effort, 6 to 10")

    /** The choice 8 of the effort row, the target, by what TalkBack reads. */
    private fun targetChoice() =
        composeRule.onNode(
            hasContentDescription("8, the target") and hasAnyAncestor(hasContentDescription("Effort, 6 to 10")),
        )

    @Test
    fun `the targets stand in the labels' room and add no height`() {
        show()
        composeRule.onNodeWithText("target 8–12", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("target 8", useUnmergedTree = true).assertExists()
        val withTargets = group().bounds() to composeRule.onNodeWithText("Save").bounds()

        composeRule.runOnIdle { target = SetPlan.None }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("target 8–12", useUnmergedTree = true).assertDoesNotExist()
        val without = group().bounds() to composeRule.onNodeWithText("Save").bounds()

        assertEquals("effort row as high", without.first.height.value, withTargets.first.height.value, 0.5f)
        assertEquals("buttons in the same place", without.second.top.value, withTargets.second.top.value, 0.5f)
    }

    @Test
    fun `TalkBack reads the target choice as the target, and it is not chosen`() {
        show()

        targetChoice().assertExists()
        targetChoice().assertIsNotSelected()
        // The note under the label is not read twice: the target choice says it.
        composeRule
            .onNodeWithText("target 8", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun `the target choice is drawn with a ring around its number`() {
        show()
        val box =
            with(composeRule.density) {
                targetChoice().bounds().let {
                    it.left.roundToPx() to
                        it.top.roundToPx()
                }
            }
        val size =
            with(composeRule.density) {
                targetChoice().bounds().let {
                    it.width.roundToPx() to
                        it.height.roundToPx()
                }
            }
        val marked = composeRule.onRoot().captureToImage().toPixelMap()
        composeRule.runOnIdle { target = plan.copy(effort = null) }
        composeRule.waitForIdle()
        val plain = composeRule.onRoot().captureToImage().toPixelMap()

        // The same choice, the same number: only the target ring differs, and it lies around the number.
        val differing =
            (0 until size.first)
                .flatMap { x -> (0 until size.second).map { y -> x to y } }
                .filter { (x, y) -> marked[box.first + x, box.second + y] != plain[box.first + x, box.second + y] }
        assertTrue("the target is drawn differently", differing.isNotEmpty())
        val middle = (size.first / 4 until size.first * 3 / 4)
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
