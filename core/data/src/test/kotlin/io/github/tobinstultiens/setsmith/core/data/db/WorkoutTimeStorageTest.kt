package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetWorkoutDurationsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The workout timer's writes (LOG-10) on the real repository and a seeded database: the bundled SQLite driver the
 * app ships ([BundledDriverWorkoutTimeTest]) and the framework driver of the in-memory test database
 * ([InMemoryWorkoutTimeTest]).
 *
 * A full dump of every table and the database header before and after each write proves that it changes only the
 * expected row of `workout_time`; a write interrupted midway leaves everything as it was, and a write over a record
 * that changed meanwhile writes nothing.
 */
abstract class WorkoutTimeStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var times: RoomWorkoutTimeRepository

    private val yesterday = LocalDate.of(2026, 12, 1)
    private val today = LocalDate.of(2026, 12, 2)
    private val amsterdam = ZoneOffset.ofHours(1)

    private fun at(
        iso: String,
        offset: ZoneOffset = amsterdam,
    ) = TimePoint(Instant.parse(iso), offset)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    private fun row(
        date: LocalDate,
        startMillis: Long,
        startOffset: Int,
        endMillis: Long? = null,
        endOffset: Int? = null,
    ) = listOf(date.toString(), "$startMillis", "$startOffset", "$endMillis", "$endOffset")

    /** The dump without `workout_time`, and that table's rows. */
    private suspend fun dumped(): Pair<Map<String, List<List<String>>>, List<List<String>>> {
        val dump = database.dumpEverything()
        return (dump - WORKOUT_TIME_TABLE) to dump.getValue(WORKOUT_TIME_TABLE).drop(1)
    }

    @Test
    fun theColumnsAreWhereTheseTestsReadThem() =
        runBlocking {
            assertEquals(
                listOf("date", "start_utc_ms", "start_offset_s", "end_utc_ms", "end_offset_s"),
                database.dumpEverything().getValue(WORKOUT_TIME_TABLE).first(),
            )
        }

    @Test
    fun startAndStopWriteOnlyTheirRowToTheMillisecondWithTheOffset() =
        runBlocking {
            val (others, _) = dumped()
            val start = at("2026-12-02T17:00:00.123Z")
            val end = at("2026-12-02T18:30:00Z", ZoneOffset.ofHours(-5))

            assertEquals(TimerStart.STARTED, times.startWorkoutTime(today, start))
            assertEquals(others to listOf(row(today, 1796230800123, 3600)), dumped())
            assertEquals(WorkoutTime(today, start), times.observeWorkoutTime(today).first())
            assertEquals(listOf(WorkoutTime(today, start)), times.observeRunningWorkoutTimes().first())

            assertTrue(times.stopWorkoutTime(today, end))
            assertEquals(others to listOf(row(today, 1796230800123, 3600, 1796236200000, -18000)), dumped())
            assertEquals(WorkoutTime(today, start, end), times.observeWorkoutTime(today).first())
            assertEquals(emptyList<WorkoutTime>(), times.observeRunningWorkoutTimes().first())
        }

    @Test
    fun aDayWithARecordAndAnotherDaysRunningTimerRefuseAStartAndWriteNothing() =
        runBlocking {
            times.startWorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))
            val before = database.dumpEverything()

            assertEquals(TimerStart.ALREADY_RECORDED, times.startWorkoutTime(yesterday, at("2026-12-01T19:00:00Z")))
            assertEquals(TimerStart.OTHER_RUNNING, times.startWorkoutTime(today, at("2026-12-02T17:00:00Z")))
            assertFalse("not running", times.stopWorkoutTime(today, at("2026-12-02T18:00:00Z")))
            assertEquals(before, database.dumpEverything())
        }

    @Test
    fun aStartThatStopsYesterdaysTimerDoesBothInOneTransaction() =
        runBlocking {
            times.startWorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))
            val now = at("2026-12-02T17:00:00Z")
            failOn("BEFORE INSERT ON workout_time")
            val before = database.dumpEverything()

            assertTrue(runCatching { times.startWorkoutTime(today, now, stopRunning = true) }.isFailure)
            assertEquals("the stop of yesterday's timer is undone too", before, database.dumpEverything())

            database.useWriterConnection { it.usePrepared("DROP TRIGGER temp.fail") { s -> s.step() } }
            assertEquals(TimerStart.STARTED, times.startWorkoutTime(today, now, stopRunning = true))
            assertEquals(
                listOf(WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"), now), WorkoutTime(today, now)),
                times.getWorkoutTimesBetween(yesterday, today),
            )
        }

    @Test
    fun startsAtTheSameMomentLeaveExactlyOneRunningTimer() =
        runBlocking {
            val results =
                (0 until 8)
                    .map { i ->
                        async(Dispatchers.IO) {
                            times.startWorkoutTime(today.minusDays(i.toLong()), at("2026-12-02T17:00:00Z"))
                        }
                    }.awaitAll()

            assertEquals(1, results.count { it == TimerStart.STARTED })
            assertEquals(1, times.observeRunningWorkoutTimes().first().size)
        }

    @Test
    fun aSaveWritesOnlyOverTheRecordThatWasSeen() =
        runBlocking {
            val entered = WorkoutTime(yesterday, at("2026-12-01T22:00:00Z"), at("2026-12-01T23:30:00Z"))
            val (others, _) = dumped()

            assertEquals(WorkoutTimeWrite.DONE, times.saveWorkoutTime(entered, seen = null))
            assertEquals(others to listOf(row(yesterday, 1796162400000, 3600, 1796167800000, 3600)), dumped())

            val before = database.dumpEverything()
            val other = entered.copy(end = at("2026-12-01T23:00:00Z"))
            assertEquals(WorkoutTimeWrite.CHANGED, times.saveWorkoutTime(other, seen = null))
            assertEquals(WorkoutTimeWrite.CHANGED, times.saveWorkoutTime(other, seen = other))
            assertEquals(before, database.dumpEverything())

            assertEquals(WorkoutTimeWrite.DONE, times.saveWorkoutTime(other, seen = entered))
            assertEquals(other, times.observeWorkoutTime(yesterday).first())
        }

    @Test
    fun aSavedRunningRecordIsRefusedWhileAnotherDaysTimerRuns() =
        runBlocking {
            times.startWorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))
            val before = database.dumpEverything()

            val running = WorkoutTime(today, at("2026-12-02T17:00:00Z"))
            assertEquals(WorkoutTimeWrite.OTHER_RUNNING, times.saveWorkoutTime(running, seen = null))
            assertEquals(before, database.dumpEverything())

            val corrected = WorkoutTime(yesterday, at("2026-12-01T17:30:00Z"))
            assertEquals(
                WorkoutTimeWrite.DONE,
                times.saveWorkoutTime(corrected, WorkoutTime(yesterday, at("2026-12-01T18:00:00Z"))),
            )
        }

    @Test
    fun aDeleteRemovesOnlyTheRecordThatWasSeen() =
        runBlocking {
            val entered = WorkoutTime(yesterday, at("2026-12-01T22:00:00Z"), at("2026-12-01T23:30:00Z"))
            val (others, empty) = dumped()
            times.saveWorkoutTime(entered, seen = null)
            val before = database.dumpEverything()

            assertFalse(times.deleteWorkoutTime(yesterday, entered.copy(end = null)))
            assertEquals(before, database.dumpEverything())
            assertTrue(times.deleteWorkoutTime(yesterday, entered))
            assertEquals(others to empty, dumped())
            assertNull(times.observeWorkoutTime(yesterday).first())
        }

    @Test
    fun theDurationsPerDayOfARangeSkipRunningTimersAndOtherDays() =
        runBlocking {
            val durations = GetWorkoutDurationsUseCase(times)
            times.saveWorkoutTime(
                WorkoutTime(yesterday.minusDays(1), at("2026-11-30T18:00:00Z"), at("2026-11-30T19:00:00Z")),
                null,
            )
            // Past midnight, and stopped one time zone further west: still the 1st, 90 minutes.
            times.saveWorkoutTime(
                WorkoutTime(yesterday, at("2026-12-01T22:30:00Z"), at("2026-12-02T00:00:00Z", ZoneOffset.UTC)),
                null,
            )
            times.startWorkoutTime(today, at("2026-12-02T17:00:00Z"))

            assertEquals(
                listOf(WorkoutDuration(yesterday, Duration.ofMinutes(90))),
                durations(yesterday, today.plusDays(7)),
            )
            assertEquals(3, times.getWorkoutTimesBetween(LocalDate.MIN, LocalDate.MAX).size)
            assertEquals(emptyList<WorkoutDuration>(), durations(today, yesterday))
        }
}

/** [WorkoutTimeStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverWorkoutTimeTest : WorkoutTimeStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "workout-time.db"
    }
}

/** [WorkoutTimeStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryWorkoutTimeTest : WorkoutTimeStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
