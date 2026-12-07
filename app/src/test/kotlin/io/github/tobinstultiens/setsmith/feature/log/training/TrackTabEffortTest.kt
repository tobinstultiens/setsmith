package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.SuggestionReason
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightSuggestion
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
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
 * The effort chip and the effort mark of the Track tab on a 360 x 640 dp screen (EFF-07, board
 * `docs/design/effort-chip/Main.dc.html`; the effort itself is EFF-02): the chip at the end of the Reps label line
 * (or of the last field's line for a type without reps), its three states and what TalkBack reads, the pop-up with
 * the five choices, that nothing on the label line is cut at font scale 1.0 and 1.3 and that the chip takes a line of
 * its own when it does not fit, the "@8" on a saved set, and that "Track effort" off hides both.
 *
 * Text is measured with Robolectric's native graphics. What these tests cannot prove: Robolectric lays text out with
 * its own fonts, close to but not the same as a device's Roboto, so a line that fits here by a few dp might not on a
 * phone, and nothing here looks at the pixels. The device screenshots in `docs/design/effort-chip/built/` cover that
 * for 360 dp at font scale 1.0, 1.3 and 2.0.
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
    private var plan by mutableStateOf(SetPlan.None)
    private var selected by mutableStateOf<Long?>(null)
    private var showEffort by mutableStateOf(true)
    private var suggestion by mutableStateOf<WeightSuggestion?>(null)
    private var dropState by mutableStateOf<DropStateUi?>(null)
    private var units by mutableStateOf(UnitSystem.METRIC)

    private val eight = checkNotNull(Effort.of(8))
    private val targetPlan = SetPlan(RepRange.of(8, 12), Effort.of(8))

    /** Set 1 has effort 8, set 2 effort 9, set 3 none; set 4 is a drop of set 3; set 5 is planned with [plan]. */
    private fun sets() =
        benchSets(3) { index, set -> set.copy(effort = listOf(Effort.of(8), Effort.of(9), null)[index]) } +
            benchSets(5).drop(3).let { (dropSet, planned) ->
                listOf(
                    dropSet.copy(setType = SetType.DROP, parentSetId = 3, effort = null),
                    planned.copy(isPlanned = true, plan = plan, effort = null),
                )
            }

    private fun show(fontScale: Float = 1f) {
        composeRule.setContent { Screen(fontScale) }
    }

    @Composable
    private fun Screen(fontScale: Float) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            SetsmithTheme {
                val base = trackState(type, sets(), selected, showEffort = showEffort, effort = effort)
                TrackTabScreen(
                    base.copy(
                        standingSetId = 5L.takeIf { selected == null },
                        suggestion = suggestion,
                        unitSystem = units,
                        drop = base.drop.copy(active = dropState),
                    ),
                    calls,
                )
            }
        }
    }

    private fun chip() = composeRule.onNode(hasContentDescription("Effort,", substring = true) and isButton())

    private fun isButton() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun group() = composeRule.onNodeWithContentDescription(GROUP)

    private fun choice(value: Int) =
        composeRule.onNode(hasText(value.toString()) and hasAnyAncestor(hasContentDescription(GROUP)))

    private fun chipText(text: String) = composeRule.onNodeWithText(text, useUnmergedTree = true)

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    /** Where the node is on the screen, for a node in a pop-up's own window. */
    private fun SemanticsNodeInteraction.onScreen(): DpRect =
        with(composeRule.density) {
            val node = fetchSemanticsNode()
            val left = node.positionOnScreen.x.toDp()
            val top = node.positionOnScreen.y.toDp()
            DpRect(left, top, left + node.size.width.toDp(), top + node.size.height.toDp())
        }

    private fun SemanticsNodeInteraction.touch(): DpRect =
        with(composeRule.density) {
            fetchSemanticsNode().touchBoundsInRoot.let {
                DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp())
            }
        }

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

    /** [node]'s text is drawn whole: on one line, as wide as it needs, not clipped, inside the screen. */
    private fun assertWhole(
        what: String,
        node: SemanticsNodeInteraction,
    ) {
        val drawn = node.bounds()
        val needed = neededWidth(node)
        assertEquals("$what: wraps", 1, node.textLayout().lineCount)
        assertTrue("$what: drawn ${drawn.width} wide, needs $needed", drawn.width >= needed - 0.5.dp)
        assertEquals("$what: clipped", drawn.width.value, node.getUnclippedBoundsInRoot().width.value, 0.5f)
        assertTrue("$what: outside the screen", drawn.left >= 0.dp && drawn.right <= 360.dp)
    }

    private fun middle(rect: DpRect) = (rect.top + rect.bottom) / 2

    private fun refresh(change: () -> Unit) {
        composeRule.runOnIdle(change)
        composeRule.waitForIdle()
    }

    @Test
    fun `the chip ends the Reps label line, there is no effort row and the buttons follow the reps directly`() {
        show()

        group().assertDoesNotExist()
        val label = composeRule.onNodeWithText("Reps").bounds()
        val chip = chip().bounds()
        assertTrue("after the label", chip.left > label.right)
        assertEquals("at the end of the line", 344f, chip.right.value, 1f)
        assertEquals("on the label's line", middle(label).value, middle(chip).value, 2f)

        val reps = composeRule.onNodeWithContentDescription("Increase Reps").bounds()
        val save = composeRule.onNodeWithText("Save").bounds()
        assertTrue("buttons directly under the reps", save.top - reps.bottom in 0.dp..24.dp)
    }

    @Test
    fun `the chip reads Effort, Effort with the target dashed, or the chosen effort filled`() {
        show()
        chipText("Effort").assertExists()
        chip().assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Effort, not set")))

        refresh { plan = targetPlan }
        chipText("Effort · target 8").assertExists()
        chip().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Effort, not set, target 8")),
        )

        refresh { effort = Effort.of(9) }
        chipText("Effort 9").assertExists()
        chipText("Effort · target 8").assertDoesNotExist()
        chip().assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Effort, 9")))
    }

    @Test
    fun `TalkBack reads one button with the state that opens the choices, the drawn text not`() {
        plan = targetPlan
        show()

        chip().assertHasClickAction()
        val config = chip().fetchSemanticsNode().config
        assertEquals("open the choices", config[SemanticsActions.OnClick].label)
        val text = chipText("Effort · target 8").fetchSemanticsNode().config
        assertTrue("the drawn text is not read", text.contains(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun `a tap opens the five choices, as today, and a choice chooses and closes`() {
        plan = targetPlan
        show()
        chip().performClick()

        group().assertExists()
        assertTrue(group().fetchSemanticsNode().config.contains(SemanticsProperties.SelectableGroup))
        // The target is read as the target, in the place of its number (TrackTabPlanTest looks at its dashed ring).
        val target =
            composeRule.onNode(hasContentDescription("8, the target") and hasAnyAncestor(hasContentDescription(GROUP)))
        val choices = listOf(choice(6), choice(7), target, choice(9), choice(10))
        for ((index, node) in choices.withIndex()) {
            node.assertIsNotSelected()
            val each = node.bounds()
            assertTrue("choice ${index + 6} at least 48 dp", each.width >= 48.dp && each.height >= 48.dp)
        }
        // The pop-up is its own window: compare on the screen. Directly under the drawn pill (the menu's own 8 dp
        // padding above the choices), its end at the chip's end.
        val pill = chipText("Effort · target 8").onScreen()
        val popup = group().onScreen()
        assertTrue("under the chip: ${popup.top} after ${pill.bottom}", popup.top - pill.bottom in 0.dp..16.dp)
        assertEquals("at the end of the line", chip().onScreen().right.value, popup.right.value, 12f)
        val lefts = choices.map { it.bounds().left }
        assertEquals("in order 6 to 10", lefts.sorted(), lefts)

        choice(9).performClick()
        assertEquals(listOf(Effort.of(9)), calls.efforts)
        group().assertDoesNotExist()
    }

    @Test
    fun `a tap on the chosen one clears it and closes`() {
        effort = eight
        show()
        chip().performClick()
        choice(8).assertIsSelected()
        choice(8).assertHasClickAction()

        choice(8).performClick()
        assertEquals(listOf(null), calls.efforts)
        group().assertDoesNotExist()
    }

    @Test
    fun `a tap outside the pop-up closes it without a change`() {
        effort = eight
        show()
        chip().performClick()
        group().assertExists()

        composeRule.runOnUiThread { PopupWindows.tapOutside() }
        composeRule.waitForIdle()

        group().assertDoesNotExist()
        assertEquals("no change", emptyList<Effort?>(), calls.efforts)
        chipText("Effort 8").assertExists()
    }

    @Test
    fun `the reps target stands directly after the word Reps`() {
        plan = targetPlan
        show()

        val label = composeRule.onNodeWithText("Reps").bounds()
        val target = composeRule.onNodeWithText("target 8–12").bounds()
        assertEquals("directly after Reps", 8f, (target.left - label.right).value, 1f)
        assertTrue("on the label's line", target.top < label.bottom && target.bottom > label.top)
        assertTrue("before the chip", target.right <= chip().bounds().left)
    }

    @Test
    fun `every type carries the chip on the Reps line, or without reps on the line of its last field`() {
        show()
        for (current in ExerciseType.entries) {
            refresh { type = current }
            val line =
                when {
                    current.hasReps -> "Reps"
                    current.hasTime -> "Time"
                    current.hasDistance -> "Distance"
                    else -> "Weight (kg)"
                }
            val label = composeRule.onNodeWithText(line).bounds()
            val chip = chip().bounds()
            assertEquals("$current: on the $line line", middle(label).value, middle(chip).value, 2f)
            assertEquals("$current: at the end", 344f, chip.right.value, 1f)
            val chips = composeRule.onAllNodesWithText("Effort", useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals("$current: one chip", 1, chips.size)
        }
    }

    @Test
    fun `a weight-only type has Try and the effort chip side by side at the end of the Weight line`() {
        type = ExerciseType.WEIGHT
        suggestion = WeightSuggestion(62.5, SuggestionReason.TOP_REACHED, 12)
        plan = targetPlan
        show()

        val label = composeRule.onNodeWithText("Weight (kg)").bounds()
        val tryChip = composeRule.onNodeWithContentDescription("Suggested weight 62.5 kg", substring = true)
        val tryTouch = tryChip.touch()
        val effortTouch = chip().touch()
        assertTrue("Try after the label", tryChip.bounds().left > label.right)
        assertTrue("Try before the effort chip", tryTouch.right <= effortTouch.left)
        assertEquals("effort chip at the end", 344f, chip().bounds().right.value, 1f)
        assertEquals("on one line", middle(tryChip.bounds()).value, middle(chip().bounds()).value, 1f)
        assertEquals("on the label's line", middle(label).value, middle(chip().bounds()).value, 2f)
    }

    @Test
    fun `the drop state and a selected drop show no chip`() {
        dropState = DropStateUi(3, 60.0, 50)
        show()
        chip().assertDoesNotExist()
        composeRule.onNodeWithText("Drop of set 3: to failure").assertExists()
        composeRule.onNodeWithText("Not a drop").assertExists()

        refresh {
            dropState = null
            selected = 4
        }
        chip().assertDoesNotExist()

        refresh { selected = 1 }
        chip().assertExists()
    }

    @Test
    fun `a selected set shows its effort on the chip`() {
        selected = 1
        effort = eight
        show()
        chipText("Effort 8").assertExists()
        chip().assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Effort, 8")))
        composeRule.onNodeWithText("Update").assertExists()
    }

    /**
     * For every type at [scale], with a routine's targets: the chip stays on its label line (the buttons do not move
     * when it goes), its touch target is at least 48 dp, and the label, the target and the chip's text are whole.
     */
    private fun assertLineFits(scale: Float) {
        plan = targetPlan
        show(fontScale = scale)
        for (current in ExerciseType.entries) {
            refresh {
                type = current
                showEffort = true
            }
            val what = "$current at $scale"
            val withChip = composeRule.onNodeWithText("Save").bounds().top
            val chip = chip().bounds()
            val touch = chip().touch()
            assertTrue(
                "$what: touch ${touch.width} x ${touch.height}",
                touch.width >= 47.5.dp && touch.height >= 47.5.dp,
            )
            assertTrue("$what: chip inside the screen", chip.left >= 0.dp && chip.right <= 360.dp)
            assertWhole("$what: chip text", chipText("Effort · target 8"))
            val texts = if (current.hasReps) listOf("Reps", "target 8–12") else emptyList()
            for (text in texts) {
                val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
                assertWhole("$what: $text", node)
                assertTrue("$what: $text runs into the chip", node.bounds().right <= chip.left)
            }
            refresh { showEffort = false }
            val without = composeRule.onNodeWithText("Save").bounds().top
            assertEquals("$what: the chip adds no height", without.value, withChip.value, 0.5f)
        }
    }

    @Test
    fun `at font scale 1 the chip stays on its line, nothing on the line is cut, its touch target is 48 dp`() {
        assertLineFits(1f)
    }

    @Test
    fun `at font scale 1_3 the chip stays on its line, nothing on the line is cut, its touch target is 48 dp`() {
        assertLineFits(1.3f)
    }

    /**
     * A weight-only exercise with a suggested [weight] in [system] and a routine's target at [scale]: the label, "Try"
     * and the effort chip are whole and inside the screen, "Try" stays on the label's line, no two touch targets
     * overlap, and the effort chip stands on that line when [ownLine] is false, else on a line of its own under it at
     * the end, below Try's touch target and above the weight's buttons.
     */
    private fun assertWeightLineFits(
        scale: Float,
        system: UnitSystem,
        weight: Double,
        ownLine: Boolean,
    ) {
        type = ExerciseType.WEIGHT
        units = system
        plan = targetPlan
        suggestion = WeightSuggestion(weight, SuggestionReason.TOP_REACHED, 12)
        show(fontScale = scale)

        val unit = if (system == UnitSystem.METRIC) "kg" else "lb"
        val what = "$weight $unit at $scale"
        val labelNode = composeRule.onNodeWithText("Weight ($unit)", useUnmergedTree = true)
        val tryLabel = "Try ${weight.toString().removeSuffix(".0")} $unit"
        val tryNode = composeRule.onNodeWithText(tryLabel, useUnmergedTree = true)
        val effortNode = chipText("Effort · target 8")
        assertWhole("$what: label", labelNode)
        assertWhole("$what: Try", tryNode)
        assertWhole("$what: effort chip", effortNode)

        val label = labelNode.bounds()
        val tryText = tryNode.bounds()
        val tryTouch = composeRule.onNodeWithContentDescription("Suggested weight", substring = true).touch()
        val effort = chip().bounds()
        val effortTouch = chip().touch()
        assertTrue("$what: Try after the label", tryText.left >= label.right)
        assertEquals("$what: Try on the label's line", middle(label).value, middle(tryText).value, 2f)
        assertEquals("$what: effort chip at the end", 344f, effort.right.value, 1f)
        assertTrue("$what: effort touch ${effortTouch.height}", effortTouch.height >= 47.5.dp)
        val onOwnLine = effort.top >= label.bottom
        assertEquals("$what: the effort chip on a line of its own", ownLine, onOwnLine)
        if (onOwnLine) {
            assertTrue("$what: Try stays at the end", tryText.right <= 344.dp + 1.dp)
            assertTrue("$what: under Try's touch target", effortTouch.top >= tryTouch.bottom - 0.5.dp)
            val plus = composeRule.onNodeWithContentDescription("Increase Weight", substring = true).bounds()
            assertTrue("$what: above the weight's buttons", effort.bottom <= plus.top)
        } else {
            assertTrue("$what: Try before the effort chip", tryTouch.right <= effortTouch.left + 0.5.dp)
            assertEquals("$what: on the label's line", middle(label).value, middle(effort).value, 2f)
        }
    }

    @Test
    fun `weight only with Try 62_5 kg at font scale 1 keeps the effort chip on the Weight line`() {
        assertWeightLineFits(1f, UnitSystem.METRIC, 62.5, ownLine = false)
    }

    @Test
    fun `weight only with Try 62_5 kg at font scale 1_3 moves the effort chip to its own line`() {
        assertWeightLineFits(1.3f, UnitSystem.METRIC, 62.5, ownLine = true)
    }

    @Test
    fun `weight only with Try 137_5 lb at font scale 1 keeps the effort chip on the Weight line`() {
        assertWeightLineFits(1f, UnitSystem.IMPERIAL, 137.5, ownLine = false)
    }

    @Test
    fun `weight only with Try 137_5 lb at font scale 1_3 moves the effort chip to its own line`() {
        assertWeightLineFits(1.3f, UnitSystem.IMPERIAL, 137.5, ownLine = true)
    }

    @Test
    fun `an open pop-up stays open with the choice unchanged over a rotation`() {
        effort = eight
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Screen(1f) }
        chip().performClick()
        group().assertExists()

        restoration.emulateSavedInstanceStateRestore()

        group().assertExists()
        choice(8).assertIsSelected()
        chipText("Effort 8").assertExists()
        assertEquals("no change", emptyList<Effort?>(), calls.efforts)
    }

    @Test
    fun `at font scale 2 a chip that does not fit takes a line of its own under the label, at the end`() {
        plan = targetPlan
        show(fontScale = 2f)

        val label = composeRule.onNodeWithText("Reps").bounds()
        val target = composeRule.onNodeWithText("target 8–12").bounds()
        val chip = chip().bounds()
        assertTrue("under the label", chip.top >= label.bottom)
        assertEquals("at the end", 344f, chip.right.value, 1f)
        val plus = composeRule.onNodeWithContentDescription("Increase Reps").bounds()
        assertTrue("above the reps", chip.bottom <= plus.top)
        assertWhole("Reps", composeRule.onNodeWithText("Reps"))
        assertWhole("target", composeRule.onNodeWithText("target 8–12"))
        assertWhole("chip text", chipText("Effort · target 8"))
        assertTrue("the target stays after Reps", target.left >= label.right)
        val touch = chip().touch()
        assertTrue("touch target", touch.width >= 47.5.dp && touch.height >= 47.5.dp)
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
    fun `with Track effort off there is no chip and no mark, and the stored efforts are not read out`() {
        showEffort = false
        effort = eight
        show()

        chip().assertDoesNotExist()
        chipText("Effort 8").assertDoesNotExist()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("@9", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("1, 57.5 kg, 9 reps").assertExists()

        refresh { showEffort = true }
        chip().assertExists()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertExists()
    }

    private companion object {
        const val GROUP = "Effort, 6 to 10"
    }
}
