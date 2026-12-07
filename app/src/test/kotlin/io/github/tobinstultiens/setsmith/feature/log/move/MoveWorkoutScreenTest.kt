package io.github.tobinstultiens.setsmith.feature.log.move

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.routines.copyOf
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
import io.github.tobinstultiens.setsmith.navigation.DatePickResults
import io.github.tobinstultiens.setsmith.navigation.LocalDatePickResults
import io.github.tobinstultiens.setsmith.navigation.MoveRequest
import io.github.tobinstultiens.setsmith.navigation.MoveWorkoutKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The review of "Move workout" (GAP-02) on a real ViewModel with fakes: the day listed with everything ticked,
 * unticking a set and an exercise, "Choose date" in the bottom bar, disabled with nothing ticked and saying why, the
 * calendar opened in pick mode, the picked date turned into the move handed back with the unticked sets kept, and the
 * choice kept when the screen is made again from the saved state (rotation, the app killed).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class MoveWorkoutScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val day = LocalDate.of(2026, 12, 2)
    private val target = LocalDate.of(2026, 12, 4)
    private val key = MoveWorkoutKey(day.toString(), pickRequest = "home-move")
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(
                        id = 1,
                        exerciseId = 1,
                        date = day,
                        order = 1,
                        weightKg = 80.0,
                        reps = 8,
                        effort = Effort.of(8),
                    ),
                    WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, weightKg = 82.5, reps = 6),
                    WorkoutSet(
                        id = 3,
                        exerciseId = 2,
                        date = day,
                        order = 1,
                        weightKg = 100.0,
                        reps = 5,
                        exercisePosition = 1,
                    ),
                ),
        )
    private val times = FakeWorkoutTimeRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val settings = FakeSettingsRepository()
    private val opened = mutableListOf<NavKey>()
    private val moves = mutableListOf<MoveRequest>()
    private val datePicks = DatePickResults()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        MoveWorkoutViewModel(savedState, settings, workouts, exercises, times, key)

    private var current by mutableStateOf<MoveWorkoutViewModel?>(null)

    private fun show(viewModel: MoveWorkoutViewModel) {
        current = viewModel
        composeRule.setContent {
            CompositionLocalProvider(LocalDatePickResults provides datePicks) {
                // A new ViewModel makes a new screen, as a rotation does.
                current?.let { shown ->
                    key(shown) {
                        SetsmithTheme {
                            MoveWorkoutRoute(
                                key,
                                onBack = {},
                                onNavigate = { opened += it },
                                onMove = { moves += it },
                                viewModel = shown,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun tick(description: String) = composeRule.onNodeWithContentDescription(description, substring = true)

    /** The calendar hands back [date], as the navigation display does when a day is tapped in pick mode. */
    private fun pickDate(date: LocalDate) {
        composeRule.runOnUiThread { datePicks.post(MOVE_DATE_REQUEST, date.toString()) }
        composeRule.waitForIdle()
    }

    private fun giveDayACommentAndATime(
        comment: Boolean,
        time: Boolean,
    ) {
        if (comment) runBlocking { workouts.saveWorkoutComment(WorkoutComment(day, "Heavy day")) }
        if (time) {
            val start = TimePoint(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC)
            times.put(WorkoutTime(day, start, end = TimePoint(Instant.parse("2026-12-02T11:00:00Z"), ZoneOffset.UTC)))
        }
    }

    private fun assertNoLineAbout(vararg words: String) =
        words.forEach { composeRule.onNodeWithText(it, substring = true).assertDoesNotExist() }

    @Test
    fun `the review lists the day with everything ticked`() {
        giveDayACommentAndATime(comment = true, time = true)
        show(viewModel())

        composeRule.onNodeWithText("Bench Press").assertExists()
        composeRule.onNodeWithText("Squat").assertExists()
        tick("Move Bench Press").assertIsOn()
        tick("Move Squat").assertIsOn()
        composeRule.onAllNodesWithContentDescription("Move set 1", substring = true).assertCountEquals(2)
        composeRule.onNodeWithText("Choose date").assertIsEnabled()
    }

    @Test
    fun `a day with a comment and a time says both move too, and both stay once a set is unticked`() {
        giveDayACommentAndATime(comment = true, time = true)
        show(viewModel())

        composeRule
            .onNodeWithText("Everything is ticked: the workout comment and the workout time move too.")
            .assertExists()
        tick("Move set 2").performClick()
        composeRule
            .onNodeWithText("Only the ticked sets move. The workout comment and the workout time stay on this day.")
            .assertExists()
    }

    @Test
    fun `a day with only a comment names only the comment`() {
        giveDayACommentAndATime(comment = true, time = false)
        show(viewModel())

        composeRule.onNodeWithText("Everything is ticked: the workout comment moves too.").assertExists()
        assertNoLineAbout("workout time")
        tick("Move set 2").performClick()
        composeRule.onNodeWithText("Only the ticked sets move. The workout comment stays on this day.").assertExists()
        assertNoLineAbout("workout time")
    }

    @Test
    fun `a day with only a time names only the time`() {
        giveDayACommentAndATime(comment = false, time = true)
        show(viewModel())

        composeRule.onNodeWithText("Everything is ticked: the workout time moves too.").assertExists()
        assertNoLineAbout("workout comment")
        tick("Move set 2").performClick()
        composeRule.onNodeWithText("Only the ticked sets move. The workout time stays on this day.").assertExists()
        assertNoLineAbout("workout comment")
    }

    @Test
    fun `a day with neither says nothing when everything moves, and only that the ticked sets move otherwise`() {
        show(viewModel())

        assertNoLineAbout("Everything is ticked", "workout comment", "workout time")
        tick("Move set 2").performClick()
        composeRule.onNodeWithText("Only the ticked sets move.").assertExists()
        assertNoLineAbout("workout comment", "workout time")
    }

    @Test
    fun `the line follows a comment saved or removed while the review is open`() {
        show(viewModel())
        assertNoLineAbout("Everything is ticked")

        runBlocking { workouts.saveWorkoutComment(WorkoutComment(day, "Heavy day")) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Everything is ticked: the workout comment moves too.").assertExists()

        runBlocking { workouts.deleteWorkoutComment(day) }
        composeRule.waitForIdle()
        assertNoLineAbout("Everything is ticked")
    }

    @Test
    fun `the set rows are in pounds with the app in pounds, and the move still keeps the ids`() {
        runBlocking { settings.setUnitSystem(UnitSystem.IMPERIAL) }
        show(viewModel())

        // 80 kg, 82.5 kg and 100 kg as pounds, in the rows and in what a screen reader says.
        tick("Move set 1, 176.37 lb, 8 reps, effort 8").assertIsOn()
        tick("Move set 2, 181.88 lb, 6 reps").assertIsOn()
        tick("Move set 1, 220.46 lb, 5 reps").assertIsOn()
        composeRule.onNodeWithText("176.37", substring = true, useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("80 kg", substring = true, useUnmergedTree = true).assertDoesNotExist()

        tick("Move set 2, 181.88 lb").performClick()
        composeRule.onNodeWithText("Choose date").performClick()
        pickDate(target)
        assertEquals(setOf(2L), moves.single().kept)
    }

    @Test
    fun `a set with an effort shows @8 in the review, and none with Track effort off (EFF-02)`() {
        show(viewModel())

        tick("Move set 1, 80 kg, 8 reps, effort 8").assertIsOn()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertExists()

        runBlocking { settings.setTrackEffort(false) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("effort", substring = true).assertDoesNotExist()
    }

    @Test
    fun `Choose date is the bottom bar button, each set row one checkbox of at least 48 dp`() {
        show(viewModel())

        val button = composeRule.onNodeWithText("Choose date").getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue("the button is in the bottom bar", button.top > root.height / 2)
        composeRule.onNodeWithText("Choose date").assertHeightIsAtLeast(48.dp)
        composeRule
            .onAllNodes(hasContentDescription("Move set", substring = true) and isToggleable())
            .assertCountEquals(3)
        composeRule.onAllNodesWithContentDescription("Move set 1", substring = true)[0].assertHeightIsAtLeast(48.dp)
        tick("Move Squat").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `unticking a set says the comment and time stay, and the picked date moves the rest`() {
        show(viewModel())

        composeRule.onNodeWithContentDescription("Move set 2", substring = true).performClick()
        tick("Move Bench Press")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
        composeRule.onNodeWithText("Only the ticked sets move", substring = true).assertExists()
        composeRule.onNodeWithText("Choose date").performClick()

        assertEquals(listOf<NavKey>(CalendarKey(pickRequest = MOVE_DATE_REQUEST, date = day.toString())), opened)
        assertTrue("nothing moves before a date is picked", moves.isEmpty())

        pickDate(target)

        assertEquals(listOf(MoveRequest(from = day, to = target, kept = setOf(2L))), moves)
        assertEquals("the date was taken", null, datePicks.peek(MOVE_DATE_REQUEST))
    }

    @Test
    fun `an exercise box unticks all its sets, and they stay on the day`() {
        show(viewModel())

        tick("Move Squat").performClick()
        tick("Move Squat").assertIsOff()
        composeRule.onNodeWithText("Choose date").performClick()
        pickDate(target)

        assertEquals(setOf(3L), moves.single().kept)
    }

    @Test
    fun `with nothing ticked Choose date is disabled, says why, and opens nothing`() {
        show(viewModel())

        tick("Move Bench Press").performClick()
        tick("Move Squat").performClick()

        composeRule.onNodeWithText("Choose date").assertIsNotEnabled()
        composeRule
            .onNodeWithText("Choose date")
            .assert(
                SemanticsMatcher("state description says nothing is ticked") {
                    it.config.getOrNull(SemanticsProperties.StateDescription)?.contains("Nothing is ticked") == true
                },
            )
        composeRule.onNodeWithText("Choose date").performClick()
        // A date that arrives anyway (picked before everything was unticked) moves nothing either.
        pickDate(target)
        assertTrue(opened.isEmpty())
        assertTrue(moves.isEmpty())
    }

    @Test
    fun `the choice survives the screen being made again from the saved state, also with the calendar on top`() {
        val savedState = SavedStateHandle()
        show(viewModel(savedState))
        composeRule.onNodeWithContentDescription("Move set 2", substring = true).performClick()
        tick("Move Squat").performClick()
        composeRule.waitForIdle()

        // A new ViewModel on a copy of the saved state is what rotation and the app being killed come to.
        val restored = viewModel(copyOf(savedState))
        composeRule.runOnUiThread { current = restored }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Move set 2", substring = true).assertIsOff()
        tick("Move Squat").assertIsOff()
        composeRule.onNodeWithContentDescription("Move set 1, 80 kg", substring = true).assertIsOn()
        pickDate(target)
        assertEquals(MoveRequest(day, target, kept = setOf(2L, 3L)), moves.single())
    }

    @Test
    fun `a date picked while the restored review is still loading moves what was ticked`() {
        val savedState = SavedStateHandle()
        val first = viewModel(savedState)
        first.onSetTickChange(3, ticked = false)

        // Restored and asked before its day was read: the unticked sets come from the saved state.
        val restored = viewModel(copyOf(savedState))
        restored.onDatePicked(target)
        show(restored)

        assertEquals(MoveRequest(day, target, kept = setOf(3L)), moves.single())
    }
}
