package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.PlanSummary
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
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
import java.time.LocalDate

/**
 * The sets of the "Log all" review in the set columns (UI-13, issue 144) at 360 dp: each set a column row with its
 * box, the plan in the columns (a rep range in the reps' place, the target "@8" in the marks' column) and its drops on
 * a line under the values, one TalkBack item per set that says its tick state. Native graphics, so text has the width
 * of a real font.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class LogRoutineDayScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var fontScale by mutableFloatStateOf(1f)

    private val planned = PredefinedSetValues(weightKg = 60.0, reps = 8)
    private val ranged = PlanSummary(planned, RepRange.of(8, 12), Effort.of(8), listOf(70, 50))
    private val fixed = PredefinedSetValues(weightKg = 102.5, reps = 5)

    /** Lat Pulldown with a range, a target and drops; Bench Press with fixed values and a set without any. */
    private fun review(
        units: UnitSystem = UnitSystem.METRIC,
        firstTicked: Boolean = true,
    ) = LogRoutineDayUiState(
        isLoading = false,
        date = LocalDate.of(2026, 12, 7),
        dayName = "Upper",
        exercises =
            listOf(
                LogExerciseUi(
                    0,
                    1,
                    1,
                    "Lat Pulldown",
                    ExerciseType.WEIGHT_AND_REPS,
                    units,
                    listOf(
                        LogSetUi(0, planned, firstTicked, false, ranged),
                        LogSetUi(1, planned, true, false, ranged.copy(drops = emptyList())),
                    ),
                ),
                LogExerciseUi(
                    1,
                    2,
                    2,
                    "Bench Press",
                    ExerciseType.WEIGHT_AND_REPS,
                    units,
                    listOf(
                        LogSetUi(0, fixed, true, false, PlanSummary(fixed, null, null, emptyList())),
                        LogSetUi(1, fixed, true, false, PlanSummary(fixed, null, null, emptyList())),
                        LogSetUi(2, PredefinedSetValues(), true, true),
                    ),
                ),
            ),
        tickedCount = 5,
        hasMissing = true,
    )

    private fun show(
        state: LogRoutineDayUiState,
        actions: LogRoutineDayActions = LogRoutineDayActions(),
    ) = composeRule.setContent {
        SetsmithTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                LogRoutineDayScreen(state, actions)
            }
        }
    }

    private fun row(
        exercise: Int,
        set: Int,
    ) = composeRule.onNodeWithTag(logSetTag(exercise, set))

    /** The text [text] drawn in the row of set [set] of exercise [exercise]. */
    private fun text(
        exercise: Int,
        set: Int,
        text: String,
    ): SemanticsNodeInteraction =
        composeRule.onNode(
            hasText(text) and hasAnyAncestor(hasTestTag(logSetTag(exercise, set))),
            useUnmergedTree = true,
        )

    private fun SemanticsNodeInteraction.neededWidth(): Dp {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return with(composeRule.density) {
            results
                .first()
                .multiParagraph.intrinsics.maxIntrinsicWidth
                .toDp()
        }
    }

    @Test
    fun `a set shows its plan in the columns, the range in the reps' place and the target in the marks' column`() {
        show(review())

        for (piece in listOf("1", "60", "kg", "8–12", "reps", "@8", "then drop to 70%, 50%")) {
            text(0, 0, piece).assertExists()
        }
        val values = text(0, 0, "8–12").getUnclippedBoundsInRoot()
        val target = text(0, 0, "@8").getUnclippedBoundsInRoot()
        val drops = text(0, 0, "then drop to 70%, 50%").getUnclippedBoundsInRoot()
        assertTrue("the target after the reps", target.left >= values.right)
        assertTrue("the drops under the values", drops.top >= values.bottom - 0.5.dp)
        // The second set plans no drops: no line under it.
        text(0, 1, "then drop to 70%, 50%").assertDoesNotExist()
    }

    @Test
    fun `the columns of an exercise's rows line up`() {
        show(review())

        for ((exercise, texts) in mapOf(0 to listOf("60", "8–12", "@8"), 1 to listOf("102.5", "5"))) {
            for (piece in texts) {
                val first = text(exercise, 0, piece).getUnclippedBoundsInRoot().right
                val second = text(exercise, 1, piece).getUnclippedBoundsInRoot().right
                assertEquals("\"$piece\" ends at the same place in exercise $exercise", first.value, second.value, 0.5f)
            }
            val firstUnit = text(exercise, 0, "kg").getUnclippedBoundsInRoot().left
            val secondUnit = text(exercise, 1, "kg").getUnclippedBoundsInRoot().left
            assertEquals("the unit column of exercise $exercise", firstUnit.value, secondUnit.value, 0.5f)
        }
        // A blank value of the missing set sits in the same column as the others' values.
        val reps = text(1, 0, "5").getUnclippedBoundsInRoot().right
        val blanks = composeRule.onAllNodesWithTextUnder(1, 2, "–")
        assertEquals(2, blanks.size)
        assertEquals("the blank reps end where the reps end", reps.value, blanks.maxOf { it.right.value }, 0.5f)
    }

    /** The bounds of every [text] drawn in the row of set [set] of exercise [exercise]. */
    private fun ComposeContentTestRule.onAllNodesWithTextUnder(
        exercise: Int,
        set: Int,
        text: String,
    ): List<DpRect> =
        onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag(logSetTag(exercise, set))), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { node ->
                val bounds = node.boundsInRoot
                with(
                    density,
                ) { DpRect(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp()) }
            }

    @Test
    fun `a set with a range, a target and drops draws everything whole at 360 dp at font scale 1 and 1_3`() {
        show(review())
        for (scale in listOf(1f, 1.3f)) {
            composeRule.runOnIdle { fontScale = scale }
            composeRule.waitForIdle()
            val rowBounds = row(0, 0).getUnclippedBoundsInRoot()
            val box =
                composeRule
                    .onNode(isToggleable() and hasAnyAncestor(hasTestTag(logSetTag(0, 0))), useUnmergedTree = true)
                    .getUnclippedBoundsInRoot()
            val drawn =
                listOf("1", "60", "kg", "8–12", "reps", "@8", "then drop to 70%, 50%").map { piece ->
                    val node = text(0, 0, piece)
                    val bounds = node.getUnclippedBoundsInRoot()
                    val what = "\"$piece\" at font scale $scale"
                    assertTrue("$what is cut", bounds.width >= node.neededWidth() - 0.5.dp)
                    assertTrue("$what leaves the screen", bounds.right <= 360.dp + 0.5.dp)
                    assertTrue("$what leaves its row", bounds.bottom <= rowBounds.bottom + 0.5.dp)
                    piece to bounds
                }
            for ((piece, bounds) in drawn.take(drawn.size - 1)) {
                assertTrue("\"$piece\" runs under the box at font scale $scale", bounds.right <= box.left + 0.5.dp)
            }
            for ((i, a) in drawn.withIndex()) {
                for (b in drawn.drop(i + 1)) {
                    val apart =
                        a.second.right <= b.second.left + 0.5.dp || b.second.right <= a.second.left + 0.5.dp ||
                            a.second.bottom <= b.second.top + 0.5.dp || b.second.bottom <= a.second.top + 0.5.dp
                    assertTrue("\"${a.first}\" and \"${b.first}\" overlap at font scale $scale", apart)
                }
            }
        }
    }

    @Test
    fun `in lb the weights are shown in pounds`() {
        show(review(units = UnitSystem.IMPERIAL))

        text(0, 0, "132.28").assertExists()
        text(0, 0, "lb").assertExists()
        text(1, 0, "225.97").assertExists()
        row(0, 0).assert(hasContentDescription("Log set 1, 132.28 lb, 8 to 12 reps", substring = true))
    }

    @Test
    fun `TalkBack reads each set as one checkbox with its values, its plan and its tick state`() {
        show(review(firstTicked = false))

        row(0, 0)
            .assert(
                hasContentDescription(
                    "Log set 1, 60 kg, 8 to 12 reps, target effort 8, then drop to 70%, 50%",
                ),
            ).assertIsOff()
        assertEquals(
            Role.Checkbox,
            row(0, 0).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role),
        )
        row(0, 1).assert(hasContentDescription("Log set 2, 60 kg, 8 to 12 reps, target effort 8")).assertIsOn()
        row(1, 0).assert(hasContentDescription("Log set 1, 102.5 kg, 5 reps"))
        // A blank value is not read out; the missing value is.
        row(1, 2).assert(hasContentDescription("Log set 3, A value is missing")).assertIsOn()
        // The box and the values are not separate items.
        composeRule
            .onNode(isToggleable() and hasAnyAncestor(hasTestTag(logSetTag(0, 0))))
            .assertDoesNotExist()
    }

    private fun LogRoutineDayUiState.ticked(
        exercise: Int,
        set: Int,
        ticked: Boolean,
    ) = copy(
        exercises =
            exercises.map { e ->
                if (e.index !=
                    exercise
                ) {
                    e
                } else {
                    e.copy(
                        sets =
                            e.sets.map {
                                if (it.index ==
                                    set
                                ) {
                                    it.copy(isTicked = ticked)
                                } else {
                                    it
                                }
                            },
                    )
                }
            },
    )

    @Test
    fun `a double tap with TalkBack ticks the set, its action opens the editor`() {
        val ticks = mutableListOf<Triple<Int, Int, Boolean>>()
        val edits = mutableListOf<Pair<Int, Int>>()
        var state by mutableStateOf(review())
        val actions =
            LogRoutineDayActions(
                onSetTickChange = { exercise, set, ticked ->
                    ticks += Triple(exercise, set, ticked)
                    state = state.ticked(exercise, set, ticked)
                },
                onSetClick = { exercise, set -> edits += exercise to set },
            )
        composeRule.setContent { SetsmithTheme { LogRoutineDayScreen(state, actions) } }

        row(0, 1).performSemanticsAction(SemanticsActions.OnClick)
        row(0, 1).assertIsOff()
        val change =
            row(1, 0)
                .fetchSemanticsNode()
                .config[SemanticsActions.CustomActions]
                .single()
        assertEquals("Change set 1", change.label)
        composeRule.runOnIdle { change.action() }

        assertEquals(listOf(Triple(0, 1, false)), ticks)
        assertEquals(listOf(1 to 0), edits)
        assertEquals(ToggleableState.Off, row(0, 1).fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun `a tap on the box ticks, a tap on the values or the drop line opens the editor`() {
        val ticks = mutableListOf<Triple<Int, Int, Boolean>>()
        val edits = mutableListOf<Pair<Int, Int>>()
        show(
            review(),
            LogRoutineDayActions(
                onSetTickChange = { exercise, set, ticked -> ticks += Triple(exercise, set, ticked) },
                onSetClick = { exercise, set -> edits += exercise to set },
            ),
        )

        composeRule
            .onNode(isToggleable() and hasAnyAncestor(hasTestTag(logSetTag(0, 0))), useUnmergedTree = true)
            .performClick()
        text(0, 0, "60").performClick()
        text(0, 0, "then drop to 70%, 50%").performClick()

        assertEquals(listOf(Triple(0, 0, false)), ticks)
        assertEquals(listOf(0 to 0, 0 to 0), edits)
    }

    @Test
    fun `a set lacking a value is tinted and says so under its values, in the error colour`() {
        show(review())

        val missing = text(1, 2, "A value is missing")
        missing.assertExists()
        val values = text(1, 2, "3").getUnclippedBoundsInRoot()
        assertTrue("the warning under the values", missing.getUnclippedBoundsInRoot().top >= values.bottom - 0.5.dp)
        text(1, 1, "A value is missing").assertDoesNotExist()
    }

    @Test
    fun `every box is at least 48 dp`() {
        show(review())

        for ((exercise, sets) in listOf(0 to 2, 1 to 3)) {
            for (set in 0 until sets) {
                // Material draws the box smaller and extends its touch area to 48 dp.
                val box =
                    composeRule
                        .onNode(
                            isToggleable() and hasAnyAncestor(hasTestTag(logSetTag(exercise, set))),
                            useUnmergedTree = true,
                        ).fetchSemanticsNode()
                        .touchBoundsInRoot
                val minimum = with(composeRule.density) { 48.dp.toPx() } - 1f
                assertTrue(
                    "the box of set $set of exercise $exercise is ${box.width} x ${box.height} px",
                    box.width >= minimum && box.height >= minimum,
                )
                val height = row(exercise, set).getUnclippedBoundsInRoot().let { it.bottom - it.top }
                assertTrue("the row of set $set of exercise $exercise", height >= 48.dp)
            }
        }
    }
}
