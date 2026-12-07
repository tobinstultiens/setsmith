package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The chip "Try 62.5 kg" on the Track tab of a 360 x 640 dp screen (EFF-05, board `Main.dc.html`): on the Weight label
 * line, adding no height at font scale 1.0 and 1.3, a 48 dp touch target, read by TalkBack in both wordings, and a tap
 * that hands the weight to the form.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabSuggestionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val up = WeightSuggestion(62.5, SuggestionReason.TOP_REACHED, 12)
    private var suggestion: WeightSuggestion? by mutableStateOf(up)
    private val calls = TrackCalls()

    private fun state(units: UnitSystem = UnitSystem.METRIC): TrainingUiState {
        val (done, planned) = benchSets(2)
        return trackState(
            ExerciseType.WEIGHT_AND_REPS,
            listOf(done, planned.copy(isPlanned = true, plan = SetPlan(RepRange.of(8, 12)))),
        ).copy(standingSetId = 2, weight = 60.0, unitSystem = units, suggestion = suggestion)
    }

    private fun show(
        fontScale: Float = 1f,
        units: UnitSystem = UnitSystem.METRIC,
    ) {
        composeRule.setContent {
            WithFontScale(fontScale) { TrackTabScreen(state(units), calls) }
        }
    }

    @Composable
    private fun WithFontScale(
        fontScale: Float,
        content: @Composable () -> Unit,
    ) {
        val density = LocalDensity.current
        SetsmithTheme {
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) { content() }
        }
    }

    private fun chip() = composeRule.onNodeWithContentDescription("Suggested weight 62.5 kg", substring = true)

    /** Where the parts under the Weight label line are: the stepper's minus button and Save. */
    private fun below() =
        listOf("Decrease Weight (kg)", "Save").map {
            val node =
                if (it == "Save") composeRule.onNodeWithText(it) else composeRule.onNodeWithContentDescription(it)
            node.getBoundsInRoot().top.value
        }

    private fun assertNoHeightAdded() {
        chip().assertExists()
        val with = below()
        composeRule.runOnIdle { suggestion = null }
        composeRule.waitForIdle()
        chip().assertDoesNotExist()
        val without = below()
        with.zip(without).forEach { (a, b) -> assertEquals("nothing under the line moves", b, a, 0.5f) }
    }

    @Test
    fun `the chip sits at the end of the Weight label line and adds no height`() {
        show()
        val label = composeRule.onNodeWithText("Weight (kg)").getBoundsInRoot()
        val chip = chip().getBoundsInRoot()
        assertTrue("after the label", chip.left > label.right)
        val labelMiddle = (label.top + label.bottom) / 2
        val chipMiddle = (chip.top + chip.bottom) / 2
        assertEquals("on the label's line", labelMiddle.value, chipMiddle.value, 2f)
        assertTrue("within the screen", chip.right.value <= 360f)

        assertNoHeightAdded()
    }

    @Test
    fun `at font scale 1_3 the chip still adds no height`() {
        show(fontScale = 1.3f)
        assertNoHeightAdded()
    }

    @Test
    fun `the chip's touch target is 48 dp`() {
        show()
        val touch = chip().fetchSemanticsNode().touchBoundsInRoot
        with(composeRule.density) {
            assertTrue("48 dp high", touch.height.toDp().value >= 47.5f)
            assertTrue("48 dp wide", touch.width.toDp().value >= 47.5f)
        }
    }

    @Test
    fun `TalkBack reads the suggestion and why, as a button`() {
        show()
        chip()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ContentDescription,
                    listOf("Suggested weight 62.5 kg, last time every set reached 12 reps"),
                ),
            )
    }

    @Test
    fun `TalkBack reads a step down as a set that stayed below the bottom`() {
        suggestion = WeightSuggestion(57.5, SuggestionReason.BELOW_BOTTOM, 8)
        show()
        composeRule
            .onNodeWithContentDescription("Suggested weight 57.5 kg, last time a set stayed below 8 reps")
            .assertExists()

    }

    @Test
    fun `in pounds the chip shows pounds`() {
        suggestion = WeightSuggestion(137.28, SuggestionReason.TOP_REACHED, 12)
        show(units = UnitSystem.IMPERIAL)
        composeRule.onNodeWithContentDescription("Suggested weight 137.28 lb", substring = true).assertExists()
    }

    @Test
    fun `a tap hands the suggested weight to the form`() {
        show()
        chip().performClick()
        assertEquals(listOf(62.5), calls.weights)
        assertEquals("nothing is saved", emptyList<String>(), calls.saves)
    }
}
