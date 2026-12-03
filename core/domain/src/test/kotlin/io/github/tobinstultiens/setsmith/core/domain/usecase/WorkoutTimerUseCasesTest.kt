package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** The workout timer (LOG-10) through its use cases and the fakes the app's tests use. */
class WorkoutTimerUseCasesTest {
    private val amsterdam = ZoneId.of("Europe/Amsterdam")

    // 2 December 2026, 19:00 in Amsterdam.
    private val clock = MutableClock(Instant.parse("2026-12-02T18:00:00Z"), amsterdam)
    private val today = LocalDate.of(2026, 12, 2)
    private val yesterday = today.minusDays(1)
    private val bench = Exercise(id = 1, name = "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val settings = FakeSettingsRepository()
    private val start = StartWorkoutTimerUseCase(times, clock)
    private val stop = StopWorkoutTimerUseCase(times, clock)
    private val saveTime = SaveWorkoutTimeUseCase(times, clock)
    private val restart = RestartWorkoutTimerUseCase(times, clock)
    private val durations = GetWorkoutDurationsUseCase(times)
    private val saveSet =
        SaveSetUseCase(
            workouts,
            workouts.rebuildRecords(),
            AutoStartWorkoutTimerUseCase(settings, workouts, times, clock),
        )
    private val copySets = CopySetsUseCase(saveSet)
    private val completeSet =
        CompleteSetUseCase(workouts, AutoStopWorkoutTimerUseCase(settings, workouts, times, clock))

    private fun now() = TimePoint.now(clock)

    private fun at(
        iso: String,
        offsetHours: Int = 1,
    ) = TimePoint(Instant.parse(iso), ZoneOffset.ofHours(offsetHours))

    private fun advance(minutes: Long) {
        clock.instant = clock.instant.plus(Duration.ofMinutes(minutes))
    }

    private suspend fun options(
        autoStart: Boolean = false,
        autoStop: Boolean = false,
        markSetsComplete: Boolean = false,
    ) {
        settings.setWorkoutTimerOptions(WorkoutTimerOptions(autoStart, autoStop))
        settings.setMarkSetsComplete(markSetsComplete)
    }

    @Test
    fun `start records now for today, stop records the end, and a second start changes nothing`() =
        runTest {
            val started = now()

            assertEquals(TimerStart.STARTED, start())
            advance(45)
            assertEquals(TimerStart.ALREADY_RECORDED, start())
            assertTrue(stop(today))
            assertFalse("already stopped", stop(today))

            assertEquals(listOf(WorkoutTime(today, started, now())), times.all)
        }

    @Test
    fun `a start after midnight is for the new day, and a timer started before midnight stays on its day`() =
        runTest {
            clock.instant = Instant.parse("2026-12-02T22:30:00Z") // 23:30 in Amsterdam
            start()
            clock.instant = Instant.parse("2026-12-02T23:45:00Z") // 00:45 on the 3rd

            assertTrue(stop(today))
            assertEquals(today, times.all.single().date)
            assertEquals(listOf(WorkoutDuration(today, Duration.ofMinutes(75))), durations(today, today))
        }

    @Test
    fun `the day follows the device's time zone`() =
        runTest {
            clock.timeZone = ZoneId.of("Pacific/Auckland") // already 3 December, 07:00
            start()

            assertEquals(today.plusDays(1), times.all.single().date)
            assertEquals(
                ZoneOffset.ofHours(13),
                times.all
                    .single()
                    .start.offset,
            )
        }

    @Test
    fun `a timer left running yesterday refuses today's start unless the user lets it be stopped now`() =
        runTest {
            val left = WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))
            times.put(left)

            assertEquals(TimerStart.OTHER_RUNNING, start())
            assertEquals(listOf(left), times.all)

            assertEquals(TimerStart.STARTED, start(stopRunning = true))
            assertEquals(listOf(left.copy(end = now()), WorkoutTime(today, now())), times.all)
        }

    @Test
    fun `hand entry stores times for any day and refuses what the rules refuse`() =
        runTest {
            assertEquals(
                WorkoutTimeEntryOutcome.Saved,
                saveTime(yesterday, LocalTime.of(23, 0), LocalTime.of(0, 30), seen = null),
            )
            val stored = times.all.single()
            assertEquals(WorkoutTime(yesterday, at("2026-12-01T22:00:00Z"), at("2026-12-01T23:30:00Z")), stored)

            assertEquals(
                WorkoutTimeEntryOutcome.Invalid(WorkoutTimeProblem.END_MISSING),
                saveTime(yesterday, LocalTime.of(18, 0), null, seen = stored),
            )
            assertEquals(
                WorkoutTimeEntryOutcome.Invalid(WorkoutTimeProblem.IN_FUTURE),
                saveTime(today, LocalTime.of(18, 0), LocalTime.of(20, 0), seen = null),
            )
            assertEquals(listOf(stored), times.all)
        }

    @Test
    fun `hand entry over a record that changed since the dialog opened writes nothing`() =
        runTest {
            start()
            val seen = times.all.single()
            advance(30)
            stop(today)

            val outcome = saveTime(today, LocalTime.of(18, 0), null, seen = seen)

            assertEquals(WorkoutTimeEntryOutcome.Changed, outcome)
            assertFalse(times.all.single().isRunning)
        }

    @Test
    fun `hand entry may correct the start of a running timer and keep it running`() =
        runTest {
            start()
            val seen = times.all.single()

            assertEquals(WorkoutTimeEntryOutcome.Saved, saveTime(today, LocalTime.of(18, 15), null, seen))
            assertEquals(WorkoutTime(today, at("2026-12-02T17:15:00Z")), times.all.single())
        }

    @Test
    fun `clearing a day's time deletes it only if it is still what was shown`() =
        runTest {
            start()
            val shown = times.all.single()
            advance(10)
            stop(today)

            assertFalse(times.deleteWorkoutTime(today, shown))
            assertTrue(times.deleteWorkoutTime(today, times.all.single()))
            assertTrue(times.all.isEmpty())
        }

    @Test
    fun `resume runs today's finished timer again from its start, restart starts it now`() =
        runTest {
            start()
            val started = now()
            advance(30)
            stop(today)
            advance(10)

            assertEquals(WorkoutTimeWrite.DONE, restart(times.all.single(), TimerRestart.RESUME))
            assertEquals(WorkoutTime(today, started), times.all.single())

            stop(today)
            advance(5)
            assertEquals(WorkoutTimeWrite.DONE, restart(times.all.single(), TimerRestart.RESTART))
            assertEquals(WorkoutTime(today, now()), times.all.single())
        }

    @Test
    fun `resume and restart refuse another day's record, a running one and a changed one`() =
        runTest {
            val old = WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"), at("2026-12-01T19:00:00Z"))
            times.put(old)
            assertEquals(WorkoutTimeWrite.CHANGED, restart(old, TimerRestart.RESUME))

            start()
            assertEquals(WorkoutTimeWrite.CHANGED, restart(times.all.last(), TimerRestart.RESTART))
            stop(today)
            val stale = times.all.last().copy(end = at("2026-12-02T17:00:00Z"))
            assertEquals(WorkoutTimeWrite.CHANGED, restart(stale, TimerRestart.RESUME))
        }

    @Test
    fun `durations per day for a range skip running timers and days outside it`() =
        runTest {
            times.put(WorkoutTime(yesterday.minusDays(1), at("2026-11-30T18:00:00Z"), at("2026-11-30T19:00:00Z")))
            times.put(WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"), at("2026-12-01T18:40:00Z")))
            times.put(WorkoutTime(today, at("2026-12-02T17:00:00Z")))

            assertEquals(
                listOf(WorkoutDuration(yesterday, Duration.ofMinutes(40))),
                durations(yesterday, today),
            )
            assertEquals(emptyList<WorkoutDuration>(), durations(today, yesterday))
        }

    @Test
    fun `auto-start - the first set saved for today starts the timer when the option is on`() =
        runTest {
            options(autoStart = true)

            saveSet(bench, today, SetValues(80.0, 5))

            assertEquals(listOf(WorkoutTime(today, now())), times.all)
        }

    @Test
    fun `auto-start - nothing starts with the option off, on another day, by a copy or after the first set`() =
        runTest {
            saveSet(bench, today, SetValues(80.0, 5))
            assertTrue("option off", times.all.isEmpty())

            options(autoStart = true)
            saveSet(bench, today, SetValues(80.0, 5))
            assertTrue("not the first set of today", times.all.isEmpty())

            saveSet(bench, yesterday, SetValues(80.0, 5))
            assertTrue("another day", times.all.isEmpty())

            val tomorrow = today.plusDays(1)
            clock.instant = clock.instant.plus(Duration.ofDays(1))
            copySets(bench, workouts.allSets.filter { it.date == yesterday }, tomorrow)
            assertTrue("a copy onto today", times.all.isEmpty())
        }

    @Test
    fun `auto-start - never replaces today's time and never starts while another day's timer runs`() =
        runTest {
            options(autoStart = true)
            val entered = WorkoutTime(today, at("2026-12-02T07:00:00Z"), at("2026-12-02T08:00:00Z"))
            times.put(entered)
            saveSet(bench, today, SetValues(80.0, 5))
            assertEquals(listOf(entered), times.all)

            times.deleteWorkoutTime(today, entered)
            workouts.deleteSet(workouts.allSets.single().id)
            val left = WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))
            times.put(left)
            saveSet(bench, today, SetValues(80.0, 5))
            assertEquals(listOf(left), times.all)
        }

    private suspend fun logToday(count: Int): List<WorkoutSet> =
        List(count) { workouts.addSet(WorkoutSet(exerciseId = bench.id, date = today, weightKg = 80.0, reps = 5)) }

    @Test
    fun `auto-stop - ticking the last open set of today stops the timer`() =
        runTest {
            options(autoStop = true, markSetsComplete = true)
            val (first, second) = logToday(2)
            start()
            advance(50)

            completeSet(first.id, true)
            assertTrue("one set still open", times.all.single().isRunning)
            completeSet(second.id, true)

            assertEquals(now(), times.all.single().end)
            assertTrue(workouts.getSet(second.id)!!.isCompleted)
        }

    @Test
    fun `auto-stop - unticking never starts it again, and nothing stops without both options or for another day`() =
        runTest {
            options(autoStop = true, markSetsComplete = true)
            val (only) = logToday(1)
            start()
            completeSet(only.id, true)
            val stopped = times.all.single()
            completeSet(only.id, false)
            completeSet(only.id, true)
            assertEquals("untick and tick again change nothing", listOf(stopped), times.all)

            times.deleteWorkoutTime(today, stopped)
            completeSet(only.id, false)
            start()
            options(autoStop = true, markSetsComplete = false)
            completeSet(only.id, true)
            assertTrue("Mark sets complete off", times.all.single().isRunning)

            completeSet(only.id, false)
            options(autoStop = false, markSetsComplete = true)
            completeSet(only.id, true)
            assertTrue("option off", times.all.single().isRunning)

            options(autoStop = true, markSetsComplete = true)
            val old = workouts.addSet(WorkoutSet(exerciseId = bench.id, date = yesterday, weightKg = 80.0, reps = 5))
            completeSet(old.id, true)
            assertTrue("a set of another day", times.all.single().isRunning)
        }

    @Test
    fun `ticking a set that does not exist changes nothing`() =
        runTest {
            completeSet(42, true)

            assertNull(workouts.getSet(42))
            assertTrue(times.all.isEmpty())
        }
}
