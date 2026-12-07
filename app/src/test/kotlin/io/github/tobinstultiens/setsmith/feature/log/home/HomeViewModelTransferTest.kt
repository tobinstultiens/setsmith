package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDaySnapshot
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.feature.routines.copyOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * Copy previous, the day to copy from, move and share (LOG-08) on the home screen's ViewModel, on fakes: what the menu
 * offers, the message after a copy or move, the move question and its changes, the share request until it was handed
 * over, and all of it after the process was restored from the saved state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTransferTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val earlier = LocalDate.of(2026, 11, 28)
    private val later = LocalDate.of(2026, 12, 5)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = earlier, order = 1, weightKg = 90.0, reps = 5),
                    WorkoutSet(id = 2, exerciseId = 2, date = earlier, order = 1, weightKg = 120.0, reps = 5),
                    WorkoutSet(id = 3, exerciseId = 1, date = today, order = 1, weightKg = 100.0, reps = 5),
                    WorkoutSet(id = 4, exerciseId = 1, date = today, order = 2, weightKg = 102.5, reps = 3),
                ),
            initialComments = listOf(WorkoutComment(today, "Heavy day")),
        )
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val transfers = FakeWorkoutTransferRepository(workouts)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): HomeViewModel {
        val viewModel =
            HomeViewModel(
                savedState,
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0))),
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts, exercises, transfers),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun HomeViewModel.transfer() = uiState.value.transfer

    private fun setsOn(date: LocalDate) = workouts.allSets.filter { it.date == date }

    @Test
    fun `copy previous is offered only when an earlier day has sets, move and share only for a day with sets`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(earlier, viewModel.transfer().previousWorkout)
            assertTrue(viewModel.uiState.value.hasSets)

            viewModel.selectDate(earlier)
            assertNull("nothing before the earliest workout", viewModel.transfer().previousWorkout)

            viewModel.selectDate(later)
            assertEquals("the latest before, not the nearest after", today, viewModel.transfer().previousWorkout)
            assertFalse(viewModel.uiState.value.hasSets)
        }

    @Test
    fun `copy previous copies the latest earlier workout in one step and the message names it until shown`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.selectDate(later)

            viewModel.onCopyPreviousClick()

            assertEquals(listOf(100.0, 102.5), setsOn(later).map { it.weightKg })
            assertTrue(setsOn(later).none { it.isCompleted || it.comment.isNotEmpty() })
            assertEquals(HomeTransferMessage.CopiedPrevious(today, 2), viewModel.transfer().message)
            assertNull("the workout comment is not copied", workouts.observeWorkoutComment(later).first())

            // A restored process still shows the message once.
            val restored = viewModel(copyOf(savedState))
            assertEquals(HomeTransferMessage.CopiedPrevious(today, 2), restored.transfer().message)
            restored.onTransferMessageShown()
            assertNull(restored.transfer().message)
        }

    @Test
    fun `copy previous with nothing earlier says so and copies nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.selectDate(earlier)

            viewModel.onCopyPreviousClick()

            assertEquals(HomeTransferMessage.NoPreviousWorkout, viewModel.transfer().message)
            assertEquals(4, workouts.allSets.size)
        }

    @Test
    fun `a day to copy from opens the copy screen once, unless it is this day or has no sets`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCopySourcePicked(today)
            assertEquals(HomeTransferMessage.SourceIsTarget, viewModel.transfer().message)
            viewModel.onCopySourcePicked(later)
            assertEquals(HomeTransferMessage.SourceEmpty(later), viewModel.transfer().message)
            assertNull(viewModel.transfer().copySource)

            viewModel.onCopySourcePicked(earlier)
            assertEquals(earlier, viewModel.transfer().copySource)
            viewModel.onCopyScreenOpened()
            assertNull(viewModel.transfer().copySource)
        }

    @Test
    fun `a move onto an empty day happens at once and the selected day becomes the target`() =
        runTest {
            val viewModel = viewModel()

            viewModel.moveWholeWorkoutTo(later)

            assertNull(viewModel.transfer().move)
            assertEquals(later, viewModel.uiState.value.date)
            assertEquals(HomeTransferMessage.Moved(today), viewModel.transfer().message)
            assertEquals(listOf(3L, 4L), setsOn(later).map { it.id })
            assertEquals("Heavy day", workouts.observeWorkoutComment(later).first()?.text)
            assertNull(workouts.observeWorkoutComment(today).first())
        }

    @Test
    fun `a move onto a day with a workout asks first, survives a restore, and appends after confirmation`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(earlier, "Legs too"))
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)

            viewModel.moveWholeWorkoutTo(earlier)

            val asked = viewModel.transfer().move!!
            assertEquals(WorkoutDaySnapshot(listOf(1, 2), 2, "Legs too"), asked.plan.target)
            assertEquals(WorkoutDaySnapshot(listOf(3, 4), 1, "Heavy day"), asked.plan.moved)
            assertTrue(asked.joinsComments)
            assertFalse(asked.hasChanged)
            assertNull(asked.refusal)
            assertEquals("nothing moves before the answer", 2, setsOn(today).size)

            val restored = viewModel(copyOf(savedState))
            assertEquals(asked, restored.transfer().move)
            restored.onMoveConfirm()

            assertNull(restored.transfer().move)
            assertEquals(earlier, restored.uiState.value.date)
            assertEquals(listOf(1L, 2L, 3L, 4L), setsOn(earlier).map { it.id })
            assertEquals("Legs too\nHeavy day", workouts.observeWorkoutComment(earlier).first()?.text)
            assertEquals(listOf(asked.plan), transfers.moveRequests)
        }

    @Test
    fun `a day that changed before the confirmation is asked about again and nothing moves`() =
        runTest {
            val viewModel = viewModel()
            viewModel.moveWholeWorkoutTo(earlier)
            workouts.addSet(WorkoutSet(exerciseId = 2, date = earlier, order = 2, weightKg = 125.0, reps = 5))

            viewModel.onMoveConfirm()

            val again = viewModel.transfer().move!!
            assertTrue(again.hasChanged)
            assertFalse("the move was whole all along", again.becameWhole)
            assertEquals(3, again.plan.target.setCount)
            assertEquals(2, setsOn(today).size)
            assertEquals(today, viewModel.uiState.value.date)

            viewModel.onMoveConfirm()
            assertEquals(5, setsOn(earlier).size)
        }

    @Test
    fun `a joined comment over the limit only offers to close, and dismissing moves nothing`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(earlier, "e".repeat(CommentText.MAX_LENGTH - 9)))
            val viewModel = viewModel()

            viewModel.moveWholeWorkoutTo(earlier)

            assertEquals(MoveRefusal.COMMENT_TOO_LONG, viewModel.transfer().move?.refusal)
            viewModel.onMoveConfirm()
            assertEquals(MoveRefusal.COMMENT_TOO_LONG, viewModel.transfer().move?.refusal)
            assertEquals(2, setsOn(today).size)
            viewModel.onMoveDismiss()
            assertNull(viewModel.transfer().move)
            assertEquals(2, setsOn(today).size)
        }

    @Test
    fun `moving to the same day or from an empty day says so`() =
        runTest {
            val viewModel = viewModel()
            viewModel.moveWholeWorkoutTo(today)
            assertEquals(HomeTransferMessage.MoveToSameDay, viewModel.transfer().message)

            viewModel.selectDate(later)
            viewModel.moveWholeWorkoutTo(earlier)
            assertEquals(HomeTransferMessage.NothingToMove, viewModel.transfer().message)
            assertTrue(transfers.moveRequests.isEmpty())
        }

    @Test
    fun `messages round-trip through the saved state and unknown ones are dropped`() {
        val messages =
            listOf(
                HomeTransferMessage.CopiedPrevious(today, 3),
                HomeTransferMessage.SourceEmpty(later),
                HomeTransferMessage.SourceIsTarget,
                HomeTransferMessage.NoPreviousWorkout,
                HomeTransferMessage.MoveToSameDay,
                HomeTransferMessage.NothingToMove,
                HomeTransferMessage.Moved(earlier),
            )
        assertEquals(messages, messages.map { decodeMessage(encodeMessage(it)) })
        assertNull(decodeMessage("Unknown|2026-12-02"))
        assertNull(decodeMessage("Moved|not a date"))
        runBlocking { assertEquals(4, workouts.allSets.size) }
    }

    // GAP-02: the move review hands a move with the unticked sets kept.

    @Test
    fun `part of a workout moves onto an empty day at once, says how many sets, and leaves the comment`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onMoveRequested(today, later, kept = setOf(4))

            assertNull(viewModel.transfer().move)
            assertEquals(later, viewModel.uiState.value.date)
            assertEquals(HomeTransferMessage.MovedSets(today, 1), viewModel.transfer().message)
            assertEquals(listOf(3L), setsOn(later).map { it.id })
            assertEquals(listOf(4L), setsOn(today).map { it.id })
            assertEquals("Heavy day", workouts.observeWorkoutComment(today).first()?.text)
            assertNull(workouts.observeWorkoutComment(later).first())
        }

    @Test
    fun `a move of part of the workout onto a day with one asks first, survives a restore, then moves`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(earlier, "Legs too"))
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)

            viewModel.onMoveRequested(today, earlier, kept = setOf(3))

            val asked = viewModel.transfer().move!!
            assertEquals(listOf(4L), asked.plan.moved.setIds)
            assertEquals(listOf(3L), asked.plan.kept)
            assertFalse(asked.plan.isWholeWorkout)
            assertFalse("the comment stays, so nothing is joined", asked.joinsComments)

            val restored = viewModel(copyOf(savedState))
            assertEquals(asked, restored.transfer().move)
            restored.onMoveConfirm()

            assertEquals(earlier, restored.uiState.value.date)
            assertEquals(HomeTransferMessage.MovedSets(today, 1), restored.transfer().message)
            assertEquals(listOf(1L, 2L, 4L), setsOn(earlier).map { it.id })
            assertEquals(listOf(3L), setsOn(today).map { it.id })
            assertEquals("Legs too", workouts.observeWorkoutComment(earlier).first()?.text)
            assertEquals("Heavy day", workouts.observeWorkoutComment(today).first()?.text)
        }

    @Test
    fun `a requested move with everything ticked is the whole move, and one to the same day is refused as before`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMoveRequested(today, today, kept = setOf(3))
            assertEquals(HomeTransferMessage.MoveToSameDay, viewModel.transfer().message)
            assertTrue(transfers.moveRequests.isEmpty())

            viewModel.onMoveRequested(today, later, kept = emptySet())
            assertEquals(HomeTransferMessage.Moved(today), viewModel.transfer().message)
            assertEquals("Heavy day", workouts.observeWorkoutComment(later).first()?.text)
            assertTrue(setsOn(today).isEmpty())
        }

    // GAP-02 follow-up: the sets left on the day are deleted between the review and the confirmation.

    @Test
    fun `when the kept sets are deleted before the confirmation the move is whole and the question says so`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(earlier, "Legs too"))
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onMoveRequested(today, earlier, kept = setOf(3))
            val asked = viewModel.transfer().move!!
            assertFalse(asked.plan.isWholeWorkout)
            assertFalse(asked.becameWhole)

            workouts.deleteSet(3)
            viewModel.onMoveConfirm()

            // Nothing moved; the question is asked again for the whole workout, comment included, and says why.
            val again = viewModel.transfer().move!!
            assertTrue(again.hasChanged)
            assertTrue(again.becameWhole)
            assertTrue(again.plan.isWholeWorkout)
            assertEquals(listOf(4L), again.plan.moved.setIds)
            assertEquals("Heavy day", again.plan.moved.comment)
            assertTrue(again.joinsComments)
            assertEquals(listOf(4L), setsOn(today).map { it.id })
            assertEquals(today, viewModel.uiState.value.date)

            // The saying survives a restore, and a later change of the target does not take it back.
            val restored = viewModel(copyOf(savedState))
            assertEquals(again, restored.transfer().move)
            workouts.addSet(WorkoutSet(exerciseId = 2, date = earlier, order = 2, weightKg = 125.0, reps = 5))
            restored.onMoveConfirm()
            assertTrue(restored.transfer().move!!.becameWhole)
            assertTrue(
                restored
                    .transfer()
                    .move!!
                    .plan.isWholeWorkout,
            )

            // Confirming then moves the whole workout, the comment going along.
            restored.onMoveConfirm()
            assertNull(restored.transfer().move)
            assertEquals(HomeTransferMessage.Moved(today), restored.transfer().message)
            assertTrue(setsOn(today).isEmpty())
            assertEquals("Legs too\nHeavy day", workouts.observeWorkoutComment(earlier).first()?.text)
        }

    @Test
    fun `a new question after a closed one does not say the move became whole`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMoveRequested(today, earlier, kept = setOf(3))
            workouts.deleteSet(3)
            viewModel.onMoveConfirm()
            assertTrue(viewModel.transfer().move!!.becameWhole)
            viewModel.onMoveDismiss()

            workouts.addSet(WorkoutSet(exerciseId = 1, date = today, order = 2, weightKg = 60.0, reps = 10))
            viewModel.onMoveRequested(today, earlier, kept = emptySet())

            assertFalse(viewModel.transfer().move!!.becameWhole)
        }

    @Test
    fun `the message of a partial move round-trips through the saved state`() {
        val message = HomeTransferMessage.MovedSets(earlier, 3)
        assertEquals(message, decodeMessage(encodeMessage(message)))
        assertNull(decodeMessage("MovedSets|2026-12-02"))
    }
}
