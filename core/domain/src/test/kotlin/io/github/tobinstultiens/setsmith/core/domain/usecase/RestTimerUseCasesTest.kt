package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** The rest timer (TLS-01) through its use cases and the set use cases that start it automatically. */
class RestTimerUseCasesTest {
    private val clock = MutableClock(Instant.parse("2026-12-03T18:00:00Z"))
    private val today = LocalDate.of(2026, 12, 3)
    private val curl = Exercise(id = 1, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val pushdown =
        Exercise(id = 2, name = "Pushdown", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS, restSeconds = 150)
    private val raise = Exercise(id = 3, name = "Raise", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val supersets = FakeSupersetRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(curl, pushdown, raise))
    private val settings =
        FakeSettingsRepository(
            initialRestTimerOptions = RestTimerOptions(autoStart = true),
            initialLastRestSeconds = 60,
        )
    private val timer = FakeRestTimerStateRepository()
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
    private val save = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation)
    private val complete = completeSetUseCase(workouts, automation)
    private val update = UpdateSetUseCase(workouts, workouts.rebuildRecords())
    private val copy = CopySetsUseCase(save)
    private val control = ControlRestTimerUseCase(timer, clock)
    private val finish = FinishRestTimerUseCase(timer, clock)

    private fun running(seconds: Long) = RestTimerState.Running(clock.instant().plusSeconds(seconds), seconds)

    private suspend fun log(exercise: Exercise): WorkoutSet {
        val saved = save(exercise, today, SetValues(20.0, 10))
        return (saved as SaveSetResult.Saved).set
    }

    private suspend fun groupCurlAndPushdown(restAfterFullRound: Boolean) {
        workouts.updateSupersets {
            listOf(Superset(0, today, "Arms", 0, false, listOf(curl.id, pushdown.id), restAfterFullRound))
        }
    }

    @Test
    fun `start, pause, resume and reset go through the stored state`() =
        runTest {
            control(RestTimerCommand.Start(90))
            assertEquals(running(90), timer.current)

            clock.advance(Duration.ofSeconds(30))
            control(RestTimerCommand.Pause)
            assertEquals(RestTimerState.Paused(60_000, 90), timer.current)

            clock.advance(Duration.ofMinutes(5))
            control(RestTimerCommand.Resume)
            assertEquals(RestTimerState.Running(clock.instant().plusSeconds(60), 90), timer.current)

            control(RestTimerCommand.Reset)
            assertEquals(RestTimerState.Idle, timer.current)
        }

    @Test
    fun `the end finishes the timer once, and not one started again meanwhile`() =
        runTest {
            control(RestTimerCommand.Start(90))
            val end = (timer.current as RestTimerState.Running).end
            assertFalse("not before its end", finish(end))

            clock.advance(Duration.ofSeconds(90))
            assertTrue(finish(end))
            assertEquals(RestTimerState.Idle, timer.current)
            assertFalse("a second call does nothing", finish(end))

            control(RestTimerCommand.Start(90))
            clock.advance(Duration.ofSeconds(120))
            assertFalse("the old end does not finish the new timer", finish(end))
        }

    @Test
    fun `two taps at the same time are applied one after the other`() =
        runTest {
            control(RestTimerCommand.Start(90))
            listOf(async { control(RestTimerCommand.Pause) }, async { control(RestTimerCommand.Pause) }).awaitAll()

            assertEquals(RestTimerState.Paused(90_000, 90), timer.current)
            assertEquals(3, timer.updates)
        }

    @Test
    fun `saving a set starts the timer with the last used duration`() =
        runTest {
            log(curl)

            assertEquals(running(60), timer.current)
        }

    @Test
    fun `the exercise's default rest time comes before the last used duration`() =
        runTest {
            log(pushdown)

            assertEquals(running(150), timer.current)
        }

    @Test
    fun `a running timer starts again from the full duration`() =
        runTest {
            log(curl)
            clock.advance(Duration.ofSeconds(40))
            log(curl)

            assertEquals(running(60), timer.current)
        }

    @Test
    fun `with the option off, nothing starts`() =
        runTest {
            settings.setRestTimerOptions(RestTimerOptions(autoStart = false))
            log(curl)

            assertEquals(RestTimerState.Idle, timer.current)
            assertEquals(0, timer.updates)
        }

    @Test
    fun `updating a set and copying sets never start it`() =
        runTest {
            val first = log(curl)
            control(RestTimerCommand.Reset)

            update(curl, first.id, SetValues(25.0, 8))
            assertEquals(1, copy(curl, listOf(first), today))
            save(curl, today, SetValues(30.0, 5), SetOrigin.COPIED)

            assertEquals(RestTimerState.Idle, timer.current)
        }

    @Test
    fun `with Mark sets complete ticking starts it instead of saving, and unticking never does`() =
        runTest {
            settings.setMarkSetsComplete(true)
            val set = log(curl)
            assertEquals("saving does not start it", RestTimerState.Idle, timer.current)

            complete(set.id, true)
            assertEquals(running(60), timer.current)

            control(RestTimerCommand.Reset)
            complete(set.id, false)
            assertEquals(RestTimerState.Idle, timer.current)
        }

    @Test
    fun `without Mark sets complete a tick does not start it`() =
        runTest {
            val set = log(curl)
            control(RestTimerCommand.Reset)

            complete(set.id, true)

            assertEquals(RestTimerState.Idle, timer.current)
        }

    @Test
    fun `in a superset that rests after a full round, only the set that completes the round starts it`() =
        runTest {
            log(curl)
            log(pushdown)
            groupCurlAndPushdown(restAfterFullRound = true)
            control(RestTimerCommand.Reset)

            log(curl)
            assertEquals("round 2 is not complete", RestTimerState.Idle, timer.current)
            log(curl)
            assertEquals("curl is ahead", RestTimerState.Idle, timer.current)

            // Pushdown's second set: curl has 3, so every member has at least 2 and round 2 is complete. Pushdown's own
            // default rest time applies.
            log(pushdown)
            assertEquals(running(150), timer.current)
            control(RestTimerCommand.Reset)

            log(pushdown)
            assertEquals("round 3 is complete", running(150), timer.current)
            control(RestTimerCommand.Reset)

            log(pushdown)
            assertEquals("pushdown is ahead now", RestTimerState.Idle, timer.current)
        }

    @Test
    fun `without the round option every member's set starts it`() =
        runTest {
            log(curl)
            log(pushdown)
            groupCurlAndPushdown(restAfterFullRound = false)
            control(RestTimerCommand.Reset)

            log(curl)

            assertEquals(running(60), timer.current)
        }

    @Test
    fun `an exercise outside the superset is not held back by it`() =
        runTest {
            log(curl)
            log(pushdown)
            groupCurlAndPushdown(restAfterFullRound = true)
            control(RestTimerCommand.Reset)

            log(raise)

            assertEquals(running(60), timer.current)
        }

    @Test
    fun `with Mark sets complete a round is complete when every member has as many ticked sets`() =
        runTest {
            settings.setMarkSetsComplete(true)
            val curlSet = log(curl)
            val pushdownSet = log(pushdown)
            groupCurlAndPushdown(restAfterFullRound = true)

            complete(curlSet.id, true)
            assertEquals(RestTimerState.Idle, timer.current)

            complete(pushdownSet.id, true)
            assertEquals(running(150), timer.current)
        }
}
