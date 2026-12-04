package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.shared.FakeNotificationPermissionPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The workout timer (LOG-10) on the home screen's ViewModel, on fakes and a clock the test moves: start and stop,
 * the elapsed time after the process died (a new ViewModel later), a timer left running on an earlier day, entering
 * times by hand, the notification permission asked once, the options, the date changing while the screen is open,
 * and everything that is open surviving a restore from the saved state.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTimerTest {
    private val zone = ZoneId.of("Europe/Amsterdam")

    // 12:00 in Amsterdam on Wednesday 2 December 2026.
    private val clock = MutableClock(Instant.parse("2026-12-02T11:00:00Z"), zone)
    private val today = LocalDate.of(2026, 12, 2)
    private val yesterday = today.minusDays(1)
    private val settings = FakeSettingsRepository()
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = today, order = 1, weightKg = 80.0, reps = 5),
                ),
        )
    private val times = FakeWorkoutTimeRepository(workouts)
    private val permission = FakeNotificationPermissionPrompt()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): HomeViewModel {
        val exercises = FakeExerciseRepository(listOf(bench))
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
                workoutTransfersIn(
                    workouts,
                    exercises,
                    settings,
                    FakeWorkoutTransferRepository(workouts),
                    timer = homeTimerIn(workouts, clock, permission, times),
                ),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun HomeViewModel.timer(): HomeTimerUi = checkNotNull(uiState.value.timer)

    // What a restored process gets: the saved values, in a new handle.
    private fun SavedStateHandle.copy() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    private fun at(
        iso: String,
        offsetHours: Int = 1,
    ) = TimePoint(Instant.parse(iso), ZoneOffset.ofHours(offsetHours))

    @Test
    fun `start stores today's start from the clock, and the screen shows it running`() =
        runTest {
            val viewModel = viewModel()
            assertTrue(viewModel.timer().canStart)

            viewModel.timer.questions.onStartClick()

            val stored = times.all.single()
            assertEquals(WorkoutTime(today, at("2026-12-02T11:00:00Z")), stored)
            assertEquals(stored, viewModel.timer().time)
            assertFalse(viewModel.timer().canStart)
        }

    @Test
    fun `stop stores the end from the clock, and the duration is end minus start`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()
            clock.advance(Duration.ofMinutes(65))

            viewModel.timer.onStopClick()

            assertEquals(at("2026-12-02T12:05:00Z"), times.all.single().end)
            assertEquals(Duration.ofMinutes(65), viewModel.timer().duration)
        }

    @Test
    fun `after the process died, a new ViewModel shows the stored start, so the elapsed time is right`() =
        runTest {
            viewModel().timer.questions.onStartClick()
            // The app is killed; 47 minutes later it is opened again with nothing saved.
            clock.advance(Duration.ofMinutes(47))

            val time = checkNotNull(viewModel().timer().time)

            assertTrue(time.isRunning)
            assertEquals(Duration.ofMinutes(47), WorkoutTimeRules.elapsed(time, clock.instant()))
        }

    @Test
    fun `a timer left running yesterday shows on yesterday, and starting today's asks what to do with it`() =
        runTest {
            val leftover = WorkoutTime(yesterday, at("2026-12-01T17:30:00Z"))
            times.put(leftover)
            val viewModel = viewModel()
            assertEquals(leftover, viewModel.timer().otherRunning)

            viewModel.timer.questions.onStartClick()
            assertEquals(TimerQuestion.OtherRunning(leftover), viewModel.timer().question)
            assertEquals("nothing is written before the answer", listOf(leftover), times.all)

            viewModel.timer.questions.onConfirm()

            assertEquals(
                listOf(leftover.copy(end = at("2026-12-02T11:00:00Z")), WorkoutTime(today, at("2026-12-02T11:00:00Z"))),
                times.all,
            )

            viewModel.selectDate(yesterday)
            assertEquals(leftover.copy(end = at("2026-12-02T11:00:00Z")), viewModel.timer().time)
            assertTrue("a recorded day shows its row", viewModel.timer().showsRow)
        }

    @Test
    fun `the leftover's end can be entered by hand instead, past midnight`() =
        runTest {
            val leftover = WorkoutTime(yesterday, at("2026-12-01T22:40:00Z"))
            times.put(leftover)
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()

            viewModel.timer.questions.onEnterOtherEnd()

            assertEquals(yesterday, viewModel.uiState.value.date)
            val entry = checkNotNull(viewModel.timer().entry)
            assertEquals(LocalTime.of(23, 40), entry.start)
            assertTrue("a running timer may keep running", entry.keepsRunning)

            viewModel.timer.entry.onEndChange(LocalTime.of(0, 55))
            assertTrue(viewModel.timer().entry!!.endsNextDay)
            assertEquals(Duration.ofMinutes(75), viewModel.timer().entry!!.duration)

            viewModel.timer.entry.onSave()

            assertNull(viewModel.timer().entry)
            assertEquals(leftover.copy(end = at("2026-12-01T23:55:00Z")), times.all.single())
        }

    @Test
    fun `times entered for a day without a record are stored, a time in the future is refused`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.entry.onOpen()
            viewModel.timer.entry.onStartChange(LocalTime.of(11, 0))
            assertEquals(WorkoutTimeProblem.END_MISSING, viewModel.timer().entry!!.problem)

            viewModel.timer.entry.onEndChange(LocalTime.of(12, 30))
            assertEquals(WorkoutTimeProblem.IN_FUTURE, viewModel.timer().entry!!.problem)
            assertFalse(viewModel.timer().entry!!.canSave)
            viewModel.timer.entry.onSave()
            assertTrue("refused: nothing written", times.all.isEmpty())

            viewModel.timer.entry.onEndChange(LocalTime.of(11, 50))
            viewModel.timer.entry.onSave()

            assertEquals(
                WorkoutTime(today, at("2026-12-02T10:00:00Z"), at("2026-12-02T10:50:00Z")),
                times.all.single(),
            )
        }

    @Test
    fun `clear asks first, and then deletes the day's times`() =
        runTest {
            times.put(WorkoutTime(yesterday, at("2026-12-01T17:00:00Z"), at("2026-12-01T18:00:00Z")))
            val viewModel = viewModel()
            viewModel.selectDate(yesterday)

            viewModel.timer.entry.onOpen()
            viewModel.timer.entry.onClear()
            assertNull(viewModel.timer().entry)
            assertTrue(viewModel.timer().question is TimerQuestion.Clear)
            assertEquals(1, times.all.size)

            viewModel.timer.questions.onConfirm()

            assertTrue(times.all.isEmpty())
        }

    @Test
    fun `a correction is not saved over a timer stopped meanwhile from the notification`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()
            viewModel.timer.entry.onOpen()
            viewModel.timer.entry.onStartChange(LocalTime.of(11, 30))
            // The notification's Stop goes through the same use case, on the same storage.
            clock.advance(Duration.ofMinutes(10))
            times.stopWorkoutTime(today, TimePoint.now(clock))

            viewModel.timer.entry.onSave()

            assertEquals(TimerMessage.CHANGED, viewModel.timer().entry!!.failure)
            assertEquals(at("2026-12-02T11:00:00Z"), times.all.single().start)
        }

    @Test
    fun `resume asks first and runs on from the recorded start, restart starts from now`() =
        runTest {
            val finished = WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z"))
            times.put(finished)
            val viewModel = viewModel()
            assertTrue(viewModel.timer().canRestart)

            viewModel.timer.questions.onResumeClick()
            assertEquals(TimerQuestion.Resume(finished), viewModel.timer().question)
            viewModel.timer.questions.onConfirm()
            assertEquals(WorkoutTime(today, finished.start), times.all.single())

            viewModel.timer.onStopClick()
            viewModel.timer.questions.onRestartClick()
            viewModel.timer.questions.onDismiss()
            assertEquals("dismissed: nothing changes", finished.start, times.all.single().start)

            clock.advance(Duration.ofMinutes(5))
            viewModel.timer.questions.onRestartClick()
            viewModel.timer.questions.onConfirm()
            assertEquals(WorkoutTime(today, at("2026-12-02T11:05:00Z")), times.all.single())
        }

    @Test
    fun `the notification permission is offered after the first start only, and refused the timer runs the same`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()
            assertEquals(TimerPermissionStep.REASON, viewModel.timer().permission)

            viewModel.timer.permission.onNotNow()

            assertNull(viewModel.timer().permission)
            assertTrue(permission.asked)
            assertTrue("still running", times.all.single().isRunning)

            viewModel.timer.onStopClick()
            viewModel.timer.questions.onRestartClick()
            viewModel.timer.questions.onConfirm()
            assertNull("not asked again on a later start", viewModel.timer().permission)
        }

    @Test
    fun `continue after the reason asks the system once, and the screen reports it shown`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()

            viewModel.timer.permission.onContinue()
            assertEquals(TimerPermissionStep.REQUEST, viewModel.timer().permission)
            viewModel.timer.permission.onRequestShown()

            assertNull(viewModel.timer().permission)
            assertTrue(permission.asked)
        }

    @Test
    fun `no reason is shown when the permission is already granted`() =
        runTest {
            permission.granted = true
            val viewModel = viewModel()
            viewModel.timer.questions.onStartClick()

            assertNull(viewModel.timer().permission)
        }

    @Test
    fun `the two options are stored, and turning on auto-start offers the notification`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.onAutoStartChange(true)
            viewModel.timer.onAutoStopChange(true)

            assertEquals(WorkoutTimerOptions(autoStart = true, autoStop = true), settings.workoutTimerOptions.first())
            assertEquals(WorkoutTimerOptions(autoStart = true, autoStop = true), viewModel.timer().options)
            assertEquals(TimerPermissionStep.REASON, viewModel.timer().permission)

            viewModel.timer.onAutoStartChange(false)
            assertEquals(WorkoutTimerOptions(autoStart = false, autoStop = true), settings.workoutTimerOptions.first())
        }

    @Test
    fun `when the date changes while today is shown, the screen says what today is now`() =
        runTest {
            val viewModel = viewModel()
            assertNull(viewModel.timer().todayIsNow)

            // Past midnight in Amsterdam; the screen comes back to the front.
            clock.instant = Instant.parse("2026-12-02T23:30:00Z")
            viewModel.onScreenStarted()
            advanceTimeBy(1)

            assertEquals(today, viewModel.uiState.value.date)
            assertEquals(today.plusDays(1), viewModel.timer().todayIsNow)
            assertFalse("only today's timer can be started", viewModel.timer().canStart)

            viewModel.onTodayClick()
            assertNull(viewModel.timer().todayIsNow)
            assertTrue(viewModel.timer().canStart)
        }

    @Test
    fun `a day picked on purpose is not called out when the date changes`() =
        runTest {
            val viewModel = viewModel()
            viewModel.selectDate(yesterday)
            clock.instant = Instant.parse("2026-12-02T23:30:00Z")
            viewModel.onScreenStarted()

            assertNull(viewModel.timer().todayIsNow)
        }

    @Test
    fun `the open dialog with the typed times, and an open question, survive a restore from the saved state`() =
        runTest {
            times.put(WorkoutTime(yesterday, at("2026-12-01T17:00:00Z"), at("2026-12-01T18:00:00Z")))
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.selectDate(yesterday)
            first.timer.entry.onOpen()
            first.timer.entry.onStartChange(LocalTime.of(18, 15))

            val restoredState = savedState.copy()
            val restored = viewModel(restoredState)

            assertEquals(yesterday, restored.uiState.value.date)
            val entry = checkNotNull(restored.timer().entry)
            assertEquals(yesterday, entry.date)
            assertEquals(LocalTime.of(18, 15), entry.start)
            assertEquals(LocalTime.of(19, 0), entry.end)
            assertEquals(Duration.ofMinutes(45), entry.duration)

            restored.timer.entry.onClear()
            val again = viewModel(restoredState.copy())
            assertTrue(again.timer().question is TimerQuestion.Clear)
            again.timer.questions.onConfirm()
            assertTrue(times.all.isEmpty())
        }

    @Test
    fun `a move onto a day with its own workout time asks first, also after a restore, and that day keeps its own`() =
        runTest {
            val later = today.plusDays(3)
            val moved = WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z"))
            val kept = WorkoutTime(later, at("2026-12-05T17:00:00Z"), at("2026-12-05T18:00:00Z"))
            times.put(moved)
            times.put(kept)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)

            viewModel.onMoveTargetPicked(later)

            val question = checkNotNull(viewModel.uiState.value.transfer.move)
            assertEquals(moved, question.plan.moved.time)
            assertEquals(kept, question.plan.target.time)
            assertTrue(WorkoutMove.dropsMovedTime(question.plan))
            assertEquals("nothing moved before the answer", listOf(moved, kept), times.all)

            val restored = viewModel(savedState.copy())
            assertEquals(
                question.plan,
                restored.uiState.value.transfer.move
                    ?.plan,
            )
            restored.onMoveConfirm()

            assertEquals(listOf(kept), times.all)
            assertEquals(listOf(later), workouts.allSets.map { it.date })
        }

    @Test
    fun `a move onto an empty day takes the workout time along without asking`() =
        runTest {
            val later = today.plusDays(3)
            times.put(WorkoutTime(today, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z")))
            val viewModel = viewModel()

            viewModel.onMoveTargetPicked(later)

            assertNull(viewModel.uiState.value.transfer.move)
            assertEquals(
                listOf(WorkoutTime(later, at("2026-12-02T09:00:00Z"), at("2026-12-02T10:00:00Z"))),
                times.all,
            )
        }

    @Test
    fun `another day selected closes the dialog`() =
        runTest {
            val viewModel = viewModel()
            viewModel.timer.entry.onOpen()
            viewModel.selectDate(yesterday)

            assertNull(viewModel.timer().entry)
        }
}
