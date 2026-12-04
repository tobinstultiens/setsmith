package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.LocalClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/**
 * The one-line top bar of the training screen and of the exercise overview (UI-03) on a 360 dp wide screen at font scale
 * 1.3, drawn with real fonts: what is in it and in which order, what each part opens, that it is 56 dp high with the
 * longest name and a running timer, and what TalkBack reads for the title.
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseTopBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val longName = "Dumbbell Incline Bench Press with a Neutral Grip and a Slow Negative on Every Single Rep"

    private fun state(
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        name: String = "Barbell Bench Press",
        timer: RestTimerState = RestTimerState.Idle,
        notes: String = "",
    ) = trackState(type).copy(
        exerciseName = name,
        exerciseNotes = notes,
        restTimer = RestTimerUi(timer = timer),
        dayExercises =
            listOf(
                DayExerciseUi(1, name, CompletionProgress(0, 0), isCurrent = true),
                DayExerciseUi(2, "Squat", CompletionProgress(0, 0), isCurrent = false),
            ),
    )

    private fun showTraining(
        state: TrainingUiState,
        fontScale: Float = 1.3f,
    ) {
        composeRule.setContent {
            WithFontScale(fontScale) {
                TrainingScreen(
                    state = state,
                    onBackClick = { calls += "back" },
                    onWeightChange = {},
                    onRepsChange = {},
                    onDistanceChange = {},
                    onDistanceUnitChange = {},
                    onDurationChange = {},
                    onSaveClick = {},
                    onClearClick = {},
                    onUpdateClick = {},
                    onDeleteClick = {},
                    onDeleteConfirm = {},
                    onDeleteDismiss = {},
                    onSetClick = {},
                    onCommentClick = {},
                    onCommentChange = {},
                    onCommentSave = {},
                    onCommentDelete = {},
                    onCommentDismiss = {},
                    historyTab = {},
                    onRecordsClick = { calls += "records" },
                    onOneRepMaxClick = { calls += "1rm" },
                    onSetCalculatorClick = { calls += "sets" },
                    onPlateCalculatorClick = { calls += "plates" },
                    onStatisticsClick = { calls += "statistics" },
                    notes = TrainingNotesActions(onOpen = { calls += "notes" }),
                    restTimer = RestTimerActions(onOpen = { calls += "timer" }),
                )
            }
        }
    }

    private fun showOverview(
        state: ExerciseOverviewUiState,
        fontScale: Float = 1.3f,
    ) {
        composeRule.setContent {
            WithFontScale(fontScale) {
                ExerciseOverviewScreen(
                    state = state,
                    actions =
                        ExerciseOverviewActions(
                            onBackClick = { calls += "back" },
                            onRecordsClick = { calls += "records" },
                            onStatisticsClick = { calls += "statistics" },
                            notes = TrainingNotesActions(onOpen = { calls += "notes" }),
                        ),
                    historyTab = {},
                    graphTab = {},
                )
            }
        }
    }

    @Composable
    private fun WithFontScale(
        fontScale: Float,
        content: @Composable () -> Unit,
    ) {
        val density = LocalDensity.current
        SetsmithTheme {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalClock provides Clock.systemDefaultZone(),
            ) { content() }
        }
    }

    private fun bar() = composeRule.onNodeWithTag(EXERCISE_TOP_BAR_TAG)

    private fun bounds(node: SemanticsNodeInteraction): DpRect = node.getUnclippedBoundsInRoot()

    private fun described(description: String) = composeRule.onNodeWithContentDescription(description)

    private fun titleButton() = composeRule.onNode(isTitleButton)

    private fun lines(name: String): TextLayoutResult {
        val node = composeRule.onNode(hasText(name) and hasAnyAncestor(hasTestTag(EXERCISE_TOP_BAR_TAG)), true)
        val results = mutableListOf<TextLayoutResult>()
        node
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return results.single()
    }

    private fun assertBarIs56dp() {
        assertEquals(56f, bounds(bar()).height.value, 0.5f)
    }

    private fun assertLeftToRight(vararg nodes: SemanticsNodeInteraction) {
        val all = nodes.map { bounds(it) }
        for ((left, right) in all.zipWithNext()) {
            assertTrue("$left must end before $right starts", left.right <= right.left + 0.5.dp)
        }
    }

    @Test
    fun `the bar is back, title with caret, rest timer, trophy, notes and overflow in that order`() {
        showTraining(state())

        assertLeftToRight(
            described("Back"),
            titleButton(),
            described("Rest timer"),
            described("Records"),
            described("Notes"),
            described("Calculators"),
        )
        for (name in listOf("Back", "Rest timer", "Records", "Notes", "Calculators")) {
            val touch = described(name).fetchSemanticsNode().touchBoundsInRoot
            val density = composeRule.density.density
            assertTrue(
                "$name touch target is at least 48 dp",
                touch.width >= 48 * density - 0.5f && touch.height >= 48 * density - 0.5f,
            )
            assertEquals("$name is centred in the bar", 28f * density, touch.center.y, 0.5f)
        }
        // Nothing else: the old text button and the Statistics entry of the menu are gone.
        composeRule.onNodeWithText("Exercises").assertDoesNotExist()
        composeRule.onNodeWithText("Statistics").assertDoesNotExist()
        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        assertBarIs56dp()
    }

    @Test
    fun `the title button opens the list of the day's exercises, which shows the full name`() {
        showTraining(state(name = longName))

        composeRule.onNodeWithText("Exercises of the day").assertDoesNotExist()
        titleButton().assertHasClickAction().performClick()
        composeRule.onNodeWithText("Exercises of the day").assertIsDisplayed()
        // The bar's title is cut, the list shows the whole name.
        composeRule.onNode(hasText(longName) and !hasAnyAncestor(hasTestTag(EXERCISE_TOP_BAR_TAG))).assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
    }

    @Test
    fun `TalkBack reads the full name of the title and then what the button does`() {
        showTraining(state(name = longName))

        val config = titleButton().fetchSemanticsNode().config
        assertEquals(listOf(longName), config[SemanticsProperties.Text].map { it.text })
        assertEquals("show today's exercises", config[SemanticsActions.OnClick].label)
        assertTrue(lines(longName).isLineEllipsized(0))
    }

    @Test
    fun `the trophy opens the records of a weight and reps exercise, the notes button the notes`() {
        showTraining(state())

        described("Records").performClick()
        described("Notes").performClick()
        described("Back").performClick()
        assertEquals(listOf("records", "notes", "back"), calls)
    }

    @Test
    fun `the notes button says when the exercise has notes`() {
        showTraining(state(notes = "Elbows tucked"))

        described("Notes (this exercise has notes)").performClick()
        assertEquals(listOf("notes"), calls)
    }

    @Test
    fun `the overflow holds the three calculators of a weight and reps exercise and nothing else`() {
        showTraining(state())

        for ((label, call) in listOf(
            "1RM calculator" to "1rm",
            "Set calculator" to "sets",
            "Plate calculator" to "plates",
        )) {
            described("Calculators").performClick()
            composeRule.onNodeWithText("Records").assertDoesNotExist()
            composeRule.onNodeWithText("Statistics").assertDoesNotExist()
            composeRule.onNodeWithText("Settings").assertDoesNotExist()
            for (other in listOf("1RM calculator", "Set calculator", "Plate calculator")) {
                composeRule.onNodeWithText(other).assertIsDisplayed()
            }
            composeRule.onNodeWithText(label).performClick()
            assertEquals(call, calls.last())
        }
        assertEquals(listOf("1rm", "sets", "plates"), calls)
    }

    @Test
    fun `an exercise with weight but no reps has only the plate calculator`() {
        showTraining(state(type = ExerciseType.WEIGHT_AND_TIME))

        described("Calculators").performClick()
        composeRule.onNodeWithText("Plate calculator").assertIsDisplayed()
        composeRule.onNodeWithText("1RM calculator").assertDoesNotExist()
        composeRule.onNodeWithText("Set calculator").assertDoesNotExist()
    }

    @Test
    fun `an exercise without weight has no overflow, and its trophy opens the statistics because it has no records`() {
        showTraining(state(type = ExerciseType.DISTANCE_AND_TIME))

        described("Calculators").assertDoesNotExist()
        described("Records").assertDoesNotExist()
        described("Statistics").performClick()
        assertEquals(listOf("statistics"), calls)
    }

    @Test
    fun `a running timer shows the time left in place of the icon and the title stays on one line`() {
        showTraining(
            state(name = longName, timer = RestTimerState.Paused(remainingMillis = 65_000, durationSeconds = 90)),
        )

        val timer = described("Rest timer paused, 1:05 left")
        composeRule.onNode(hasText("1:05") and hasAnyAncestor(hasTestTag(EXERCISE_TOP_BAR_TAG))).assertIsDisplayed()
        val box = timer.fetchSemanticsNode().touchBoundsInRoot
        assertTrue("the timer is at least 48 dp high and wide", box.height >= 47.5f && box.width >= 47.5f)
        assertLeftToRight(titleButton(), timer, described("Records"), described("Notes"), described("Calculators"))
        assertBarIs56dp()
        assertEquals(1, lines(longName).lineCount)
        assertEquals(1, lines("1:05").lineCount)
        // The icon's description is gone while the time is shown.
        described("Rest timer").assertDoesNotExist()
        timer.performClick()
        assertEquals(listOf("timer"), calls)
    }

    @Test
    fun `at 360 dp with three actions and the overflow the title shows at least Barbell Ben before the ellipsis`() {
        showTraining(state(), fontScale = 1f)

        val layout = lines("Barbell Bench Press")
        val shown = "Barbell Bench Press".take(layout.getLineEnd(0, visibleEnd = true))
        val widthDp = with(Density(composeRule.density.density)) { layout.size.width.toDp() }
        println("title text gets ${widthDp.value} dp at 360 dp, 3 actions + overflow, shows \"$shown\"")
        // Measured maximum: 100 dp (360 - back 48 - four 48 dp buttons - 20 dp caret) fits "Barbell Ben" and the
        // ellipsis; "Barbell Bench" and the ellipsis would need a few dp more (not measured), which only an icon button
        // narrower than 48 dp or an action moved into the overflow could give.
        assertEquals(100f, widthDp.value, 0.5f)
        assertTrue("shows \"$shown\" in $widthDp", shown.startsWith("Barbell Ben"))
        assertBarIs56dp()
    }

    @Test
    fun `the bar is 56 dp high with short and very long names, idle and running, at font scale 1_3`() {
        val states =
            listOf(
                state(name = "Row"),
                state(name = longName),
                state(name = longName, notes = "Elbows tucked"),
                state(
                    name = longName,
                    timer = RestTimerState.Paused(remainingMillis = 5_999_000, durationSeconds = 6_000),
                ),
                state(name = "Row", timer = RestTimerState.Paused(remainingMillis = 61_000, durationSeconds = 90)),
            )
        var current by mutableStateOf(states.first())
        composeRule.setContent { WithFontScale(1.3f) { TrackTabScreen(current) } }
        for (next in states) {
            composeRule.runOnIdle { current = next }
            composeRule.waitForIdle()
            assertBarIs56dp()
            assertEquals(1, lines(next.exerciseName).lineCount)
        }
    }

    @Test
    fun `the overview has the same bar without the rest timer, with a title that is not a button`() {
        showOverview(
            ExerciseOverviewUiState(
                isLoading = false,
                exerciseName = longName,
                exerciseType = ExerciseType.WEIGHT_AND_REPS,
                exerciseNotes = "Elbows tucked",
            ),
        )

        assertLeftToRight(described("Back"), described("Records"), described("Notes (this exercise has notes)"))
        composeRule.onNode(isTitleButton).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Rest timer").assertDoesNotExist()
        described("Calculators").assertDoesNotExist()
        described("More options").assertDoesNotExist()
        assertBarIs56dp()
        assertEquals(1, lines(longName).lineCount)
        assertTrue(lines(longName).isLineEllipsized(0))

        described("Records").performClick()
        described("Notes (this exercise has notes)").performClick()
        assertEquals(listOf("records", "notes"), calls)
    }

    @Test
    fun `the overview of an exercise without records opens its statistics from the trophy`() {
        showOverview(
            ExerciseOverviewUiState(
                isLoading = false,
                exerciseName = "Run",
                exerciseType = ExerciseType.DISTANCE_AND_TIME,
            ),
        )

        described("Records").assertDoesNotExist()
        described("Statistics").performClick()
        assertEquals(listOf("statistics"), calls)
    }

    @Test
    fun `the notes sheet is titled with the full exercise name`() {
        showTraining(state(name = longName).copy(notesPanel = NotesPanelUi()))

        composeRule.onNodeWithText("Notes: $longName").assertIsDisplayed()
    }

    @Test
    fun `nothing of the trophy is offered while the exercise is loading`() {
        showTraining(TrainingUiState())

        described("Records").assertDoesNotExist()
        described("Statistics").assertDoesNotExist()
    }
}
