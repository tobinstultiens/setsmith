package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RestDurationError
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.timerSetAutomation
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.FakeNotificationPermissionPrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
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
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The training screen's rest timer (TLS-01): which duration the panel offers, start, pause, resume and reset through
 * the stored timer, what survives rotation and the app being killed, the options, the notification permission asked
 * once, and the screen's saves and ticks starting it automatically (with a superset that waits for a full round).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelRestTimerTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val clock = MutableClock(Instant.parse("2026-12-03T18:00:00Z"))
    private val curl = Exercise(id = 1, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val pushdown =
        Exercise(id = 2, name = "Pushdown", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS, restSeconds = 150)
    private val settings = FakeSettingsRepository(initialLastRestSeconds = 60)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(curl, pushdown))
    private val supersets = FakeSupersetRepository(workouts)
    private val timer = FakeRestTimerStateRepository()
    private val permission = FakeNotificationPermissionPrompt()
    private val automation =
        timerSetAutomation(
            settings,
            workouts,
            clock,
            FakeWorkoutTimeRepository(workouts),
            timer,
            exercises,
            supersets,
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = curl,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = supersets,
                completeSet = completeSetUseCase(workouts, automation),
                restTimerTools = restTimerTools(timer, clock, permission),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, automation),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TrainingViewModel.rest() = uiState.value.restTimer

    private fun running(seconds: Long) = RestTimerState.Running(clock.instant().plusSeconds(seconds), seconds)

    private fun TrainingViewModel.logSet() {
        onWeightChange(20.0)
        onRepsChange(10.0)
        onSaveClick()
    }

    @Test
    fun `the panel offers the exercise's default rest time, else the last one used, else 1_30`() =
        runTest {
            assertEquals(150L, viewModel(pushdown).rest().durationSeconds)
            assertEquals(150L, viewModel(pushdown).rest().exerciseRestSeconds)
            assertEquals(60L, viewModel(curl).rest().durationSeconds)
            assertNull(viewModel(curl).rest().exerciseRestSeconds)
        }

    @Test
    fun `a typed duration is used here and remembered as last used, but the exercise's default comes first`() =
        runTest {
            val onPushdown = viewModel(pushdown)
            onPushdown.restTimer.onDurationChange(45)
            assertEquals(45L, onPushdown.rest().durationSeconds)
            assertEquals(45L, settings.lastRestSeconds.first())

            assertEquals("another screen of the same exercise", 150L, viewModel(pushdown).rest().durationSeconds)
            assertEquals(45L, viewModel(curl).rest().durationSeconds)
        }

    @Test
    fun `a duration the timer does not accept says why, cannot start and is not remembered`() =
        runTest {
            val viewModel = viewModel()
            viewModel.restTimer.onDurationChange(0)
            assertEquals(RestDurationError.TOO_SHORT, viewModel.rest().durationError)
            assertFalse(viewModel.rest().canStart)
            viewModel.restTimer.onDurationChange(1801)
            assertEquals(RestDurationError.TOO_LONG, viewModel.rest().durationError)

            viewModel.restTimer.start()
            assertEquals(RestTimerState.Idle, timer.current)
            assertEquals(60L, settings.lastRestSeconds.first())
        }

    @Test
    fun `start, pause, resume and reset go through the stored timer`() =
        runTest {
            val viewModel = viewModel()
            viewModel.restTimer.start()
            assertEquals(running(60), timer.current)
            assertEquals(running(60), viewModel.rest().timer)

            clock.advance(Duration.ofSeconds(20))
            viewModel.restTimer.pause()
            assertEquals(RestTimerState.Paused(40_000, 60), viewModel.rest().timer)

            clock.advance(Duration.ofMinutes(3))
            viewModel.restTimer.resume()
            assertEquals(running(40).copy(durationSeconds = 60), viewModel.rest().timer)

            viewModel.restTimer.reset()
            assertEquals(RestTimerState.Idle, viewModel.rest().timer)
        }

    @Test
    fun `one timer for the app, another exercise's screen shows and controls the same one`() =
        runTest {
            viewModel(curl).restTimer.start()
            val other = viewModel(pushdown)
            assertEquals(running(60), other.rest().timer)

            other.restTimer.pause()
            assertEquals(RestTimerState.Paused(60_000, 60), viewModel(curl).rest().timer)
        }

    @Test
    fun `the open panel and a typed duration survive rotation and the app being killed, the timer from its store`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.restTimer.open()
            first.restTimer.onDurationChange(75)
            first.restTimer.start()

            val copied = SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) })
            val again = viewModel(savedState = copied)
            assertTrue(again.rest().isPanelOpen)
            assertEquals(75L, again.rest().durationSeconds)
            assertEquals(running(75), again.rest().timer)

            again.restTimer.close()
            assertFalse(again.rest().isPanelOpen)
        }

    @Test
    fun `the options are stored, and a slider move within one stop writes nothing`() =
        runTest {
            val viewModel = viewModel()
            val options = RestTimerOptions(autoStart = true, vibrate = false, beep = true, beepVolumePercent = 50)
            viewModel.restTimer.onOptionsChange(options)
            assertEquals(options, settings.restTimerOptions.first())
            assertEquals(options, viewModel.rest().options)

            viewModel.restTimer.onOptionsChange(options)
            assertEquals(options, viewModel.rest().options)
        }

    @Test
    fun `the notification permission is offered once, after the first start or turning on auto-start`() =
        runTest {
            val viewModel = viewModel()
            assertNull(viewModel.rest().permission)
            viewModel.restTimer.start()
            assertEquals(RestTimerPermissionStep.REASON, viewModel.rest().permission)
            viewModel.restTimer.permission.onContinue()
            assertEquals(RestTimerPermissionStep.REQUEST, viewModel.rest().permission)
            viewModel.restTimer.permission.onRequestShown()
            assertNull(viewModel.rest().permission)

            viewModel.restTimer.start()
            viewModel.restTimer.onOptionsChange(RestTimerOptions(autoStart = true))
            assertNull("asked once only", viewModel.rest().permission)
            assertTrue(permission.asked)
        }

    @Test
    fun `refused, the timer runs the same`() =
        runTest {
            val viewModel = viewModel()
            viewModel.restTimer.onOptionsChange(RestTimerOptions(autoStart = true))
            assertEquals(RestTimerPermissionStep.REASON, viewModel.rest().permission)
            viewModel.restTimer.permission.onNotNow()
            assertNull(viewModel.rest().permission)

            viewModel.restTimer.start()
            assertEquals(running(60), timer.current)
            assertNull(viewModel.rest().permission)
        }

    @Test
    fun `saving a set on the Track tab starts it when the option is on, with the exercise's own duration`() =
        runTest {
            val off = viewModel(pushdown)
            off.logSet()
            assertEquals("off by default", RestTimerState.Idle, timer.current)

            settings.setRestTimerOptions(RestTimerOptions(autoStart = true))
            val viewModel = viewModel(pushdown)
            viewModel.logSet()
            assertEquals(running(150), timer.current)

            // Updating a set does not start it again.
            viewModel.restTimer.reset()
            viewModel.onSetClick(
                workouts
                    .observeSetsOn(today, pushdown.id)
                    .first()
                    .first()
                    .id,
            )
            viewModel.onRepsChange(8.0)
            viewModel.onUpdateClick()
            assertEquals(RestTimerState.Idle, timer.current)
        }

    @Test
    fun `with Mark sets complete it is the tick that starts it`() =
        runTest {
            settings.setRestTimerOptions(RestTimerOptions(autoStart = true))
            settings.setMarkSetsComplete(true)
            val viewModel = viewModel()
            viewModel.logSet()
            assertEquals(RestTimerState.Idle, timer.current)

            val set = workouts.observeSetsOn(today, curl.id).first().single()
            viewModel.onSetCompletedChange(set.id, true)
            assertEquals(running(60), timer.current)
            assertEquals(running(60), viewModel.rest().timer)
        }

    @Test
    fun `in a superset that rests after a full round the timer waits for the round`() =
        runTest {
            settings.setRestTimerOptions(RestTimerOptions(autoStart = true))
            val onCurl = viewModel(curl)
            onCurl.logSet()
            viewModel(pushdown).logSet()
            workouts.updateSupersets {
                listOf(Superset(0, today, "Arms", 0, false, listOf(curl.id, pushdown.id), restAfterFullRound = true))
            }
            onCurl.restTimer.reset()

            onCurl.logSet()
            assertEquals(RestTimerState.Idle, timer.current)
            viewModel(pushdown).logSet()
            assertEquals(running(150), timer.current)
        }
}
