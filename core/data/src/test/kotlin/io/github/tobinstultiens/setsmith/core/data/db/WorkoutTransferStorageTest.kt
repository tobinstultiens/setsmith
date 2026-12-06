package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.export.Rfc4180
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDays
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.MoveRefusal
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyPreviousWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.MoveWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * "Copy workout", "Copy previous workout" and "Move workout" (LOG-08) on the real repositories, on a seeded database:
 * the bundled SQLite driver the app ships ([BundledDriverWorkoutTransferTest]) and the framework driver of the
 * in-memory test database ([InMemoryWorkoutTransferTest]).
 *
 * A full dump of every table (read from `sqlite_master`, so a table added later is compared too) and the database
 * header before and after each write proves that a copy only adds the expected rows to `workout_set` and that a move
 * only changes the date and order columns of the moved rows and the two days' `workout_comment` rows. A write
 * interrupted midway leaves everything as it was, and a source day that changed since the user saw it is not
 * written. The record marks are right afterwards, the stamp stays valid, and every reader of a day's order agrees.
 */
abstract class WorkoutTransferStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var transfers: RoomWorkoutTransferRepository
    private lateinit var copy: CopyWorkoutUseCase
    private lateinit var copyPrevious: CopyPreviousWorkoutUseCase
    private lateinit var move: MoveWorkoutUseCase
    private lateinit var times: RoomWorkoutTimeRepository
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var run: Exercise
    private lateinit var landmine: Exercise
    private lateinit var logged: Map<String, WorkoutSet>

    /** The day the tests copy from and move away: bench, squat and a run, with comments, ticks and a comment. */
    private val day = LocalDate.of(2026, 12, 2)

    /** An earlier day: bench, a pound exercise and a shorter run. */
    private val earlier = LocalDate.of(2026, 11, 30)

    /** A later day that already has a workout: a squat and a workout comment. */
    private val later = LocalDate.of(2026, 12, 4)

    /** A day without sets. */
    private val empty = LocalDate.of(2026, 12, 3)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        copy = CopyWorkoutUseCase(transfers, exercises)
        copyPrevious = CopyPreviousWorkoutUseCase(transfers)
        times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
        move =
            MoveWorkoutUseCase(
                workouts,
                transfers,
                RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), Dispatchers.IO),
                times,
            )
        runBlocking { fill() }
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun fill() {
        val all = exercises.observeExercises().first()
        bench = all.single { it.name == "Barbell Bench Press" }
        squat = all.single { it.name == "Barbell Squat" }
        run = all.single { it.name == "Running" }
        landmine =
            exercises.getExercise(
                exercises.addExercise(
                    Exercise(
                        name = "Landmine Twist",
                        categoryId = bench.categoryId,
                        type = ExerciseType.WEIGHT_AND_REPS,
                        weightUnit = ExerciseWeightUnit.POUNDS,
                    ),
                ),
            )!!
        val save =
            SaveSetUseCase(
                workouts,
                RebuildPersonalRecordsUseCase(
                    RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO),
                ),
                FakeSetAutomation(),
            )

        suspend fun log(
            exercise: Exercise,
            date: LocalDate,
            values: SetValues,
            comment: String = "",
            completed: Boolean = false,
        ): WorkoutSet {
            val set = (save(exercise, date, values) as SaveSetResult.Saved).set
            if (comment.isNotEmpty()) workouts.updateSetComment(set.id, comment)
            if (completed) workouts.updateSetCompleted(set.id, true)
            return set
        }

        fun lift(kg: Double) = SetValues(weightKg = kg, reps = 5)

        fun km(km: Double) =
            SetValues(distanceMetres = km * 1000, distanceUnit = DistanceUnit.KILOMETRES, durationSeconds = 1500)
        logged =
            linkedMapOf(
                "earlierBench" to log(bench, earlier, lift(95.0)),
                "earlierLandmine" to log(landmine, earlier, lift(102.0583), comment = "225 lb"),
                "earlierRun" to log(run, earlier, km(3.0)),
                "bench1" to log(bench, day, lift(100.0), comment = "Belt on", completed = true),
                "squat1" to log(squat, day, lift(140.0)),
                "bench2" to log(bench, day, lift(102.5), comment = "Paused"),
                "run1" to log(run, day, km(5.0), comment = "Easy", completed = true),
                "laterSquat" to log(squat, later, lift(150.0), completed = true),
            )
        workouts.saveWorkoutComment(WorkoutComment(day, "Heavy day"))
        workouts.saveWorkoutComment(WorkoutComment(later, "Rest after"))
        workouts.saveWorkoutComment(WorkoutComment(empty, "Only a comment"))
        val routines = database.routineDao()
        val push = routines.insertIfNameFree(routine("Push", notes = "Mondays"))
        routines.appendExercises(routines.insertDayAtEnd(push, "A")!!, listOf(bench.id, squat.id))
        val measurements = database.measurementDao().observeAll().first()
        database.measurementEntryDao().insert(entry(measurements[0].id, value = 82.5, comment = "morning"))
        database.rebuildAndStampMarks()
    }

    private fun id(name: String) = logged.getValue(name).id

    private suspend fun daySets(date: LocalDate) = workouts.observeSetsOn(date).first()

    private suspend fun marked(): Set<Long> =
        database.useReaderConnection { connection ->
            connection.usePrepared("SELECT id FROM workout_set WHERE is_personal_record = 1") {
                buildSet { while (it.step()) add(it.getLong(0)) }
            }
        }

    /** Every table of the database by name (its column names, then its rows) and the database header. */
    private suspend fun dumpEverything(): Map<String, List<List<String>>> =
        database.useReaderConnection { connection ->
            val tables =
                connection.usePrepared("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name") {
                    buildList { while (it.step()) add(it.getText(0)) }
                }
            val header =
                listOf("PRAGMA application_id", "PRAGMA user_version").associateWith { pragma ->
                    connection.usePrepared(pragma) {
                        it.step()
                        listOf(listOf(it.getLong(0).toString()))
                    }
                }
            header +
                tables.associateWith { table ->
                    connection.usePrepared("SELECT * FROM \"$table\" ORDER BY 1") { statement ->
                        val columns = (0 until statement.getColumnCount()).map { statement.getColumnName(it) }
                        val rows =
                            buildList {
                                while (statement.step()) {
                                    add(
                                        (0 until statement.getColumnCount()).map {
                                            if (statement.isNull(it)) "null" else statement.getText(it)
                                        },
                                    )
                                }
                            }
                        listOf(columns) + rows
                    }
                }
        }

    /** Makes the next matching write of the writer connection fail, as a crash or a full disk would. */
    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    private fun rowsOf(
        dump: Map<String, List<List<String>>>,
        table: String,
    ) = dump.getValue(table).drop(1)

    /**
     * Every table but `workout_set` and the header are as they were. The one exception is SQLite's own counter of
     * `AUTOINCREMENT` ids in `sqlite_sequence`: for `workout_set` it now stands at the last [copied] id, nothing
     * else in it changed.
     */
    private fun assertOnlySetsAdded(
        before: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
        copied: List<WorkoutSet>,
    ) {
        val unchanged = setOf("workout_set", SEQUENCE)
        assertEquals("every other table and the header", before - unchanged, after - unchanged)
        val expectedSequence =
            before.getValue(SEQUENCE).map { row ->
                if (row.first() == "workout_set") listOf("workout_set", copied.maxOf { it.id }.toString()) else row
            }
        assertEquals("only the id counter of workout_set moved on", expectedSequence, after.getValue(SEQUENCE))
    }

    private suspend fun copyRequest(
        picks: List<CopyPick>,
        seen: List<WorkoutSet>? = null,
        target: LocalDate = later,
    ) = WorkoutCopyRequest(day, target, seen ?: daySets(day), picks)

    private fun unchanged(name: String) = logged.getValue(name).let { CopyPick(it.id, SetValues.of(it)) }

    @Test
    fun theColumnsAreWhereTheseTestsReadThem() =
        runBlocking {
            assertEquals(WORKOUT_SET_COLUMNS, dumpEverything().getValue("workout_set").first())
        }

    @Test
    fun aCopyOnlyAddsTheExpectedRowsToWorkoutSet() =
        runBlocking {
            val before = dumpEverything()
            // Bench 1 changed to 97.5 kg x 5, bench 2 unticked, the squat as it is, the run unticked.
            val picks = listOf(CopyPick(id("bench1"), SetValues(weightKg = 97.5, reps = 5)), unchanged("squat1"))

            val result = copy(copyRequest(picks))

            val after = dumpEverything()
            val copied = (result as WorkoutCopyResult.Copied).sets
            assertOnlySetsAdded(before, after, copied)
            val oldRows = rowsOf(before, "workout_set")
            val newRows = rowsOf(after, "workout_set")
            assertEquals("every existing row as it was, its mark included", oldRows, newRows.take(oldRows.size))
            val sourceRow = { name: String -> oldRows.single { it[ID] == id(name).toString() } }
            assertEquals(
                listOf(
                    // The bench is new on that day: after its squat (position 0), numbered from 1, the changed weight.
                    copiedRow(sourceRow("bench1"), copied[0].id, order = 1, position = 1, weight = "97.5"),
                    // The squat is already there: it keeps its place and follows its own set.
                    copiedRow(sourceRow("squat1"), copied[1].id, order = 2, position = 0),
                ),
                newRows.drop(oldRows.size),
            )
            assertEquals(
                logged.getValue("squat1").weightKg.toRawBits(),
                workouts.getSet(copied[1].id)!!.weightKg.toRawBits(),
            )
            assertTrue(database.marksAreCurrent())
        }

    /** [source] as a copy on [later]: new id, the date, places, not completed, no comment, mark or link. */
    private fun copiedRow(
        source: List<String>,
        id: Long,
        order: Int,
        position: Int,
        weight: String = source[WEIGHT],
        date: LocalDate = later,
    ) = source.toMutableList().apply {
        set(ID, id.toString())
        set(DATE, date.toString())
        set(ORDER, order.toString())
        set(WEIGHT, weight)
        set(COMMENT, "")
        set(COMPLETED, "0")
        set(MARK, "0")
        set(PARENT, "null")
        set(POSITION, position.toString())
    }

    @Test
    fun copyPreviousCopiesTheLatestEarlierWorkoutWholeAndATiedCopyTakesNoTrophy() =
        runBlocking {
            val before = dumpEverything()
            val marks = marked()

            val result = copyPrevious(empty)

            assertEquals(day, (result as WorkoutCopyResult.Copied).source)
            val after = dumpEverything()
            assertOnlySetsAdded(before, after, result.sets)
            val oldRows = rowsOf(before, "workout_set")
            assertEquals(oldRows, rowsOf(after, "workout_set").take(oldRows.size))
            val sources =
                listOf("bench1", "bench2", "squat1", "run1").map { name ->
                    oldRows.single { it[ID] == id(name).toString() }
                }
            val places = listOf(1 to 0, 2 to 0, 1 to 1, 1 to 2)
            assertEquals(
                sources.zip(places).zip(result.sets) { (row, place), set ->
                    copiedRow(row, set.id, place.first, place.second, date = empty)
                },
                rowsOf(after, "workout_set").drop(oldRows.size),
            )
            // 102.5 kg x 5 copied to a later day ties the record: the earlier set keeps the trophy, the copy gets none.
            assertEquals(marks, marked())
            assertEquals(WorkoutComment(empty, "Only a comment"), workouts.observeWorkoutComment(empty).first())
        }

    @Test
    fun aCopyInterruptedMidwayChangesNothing() =
        runBlocking {
            failOn("BEFORE INSERT ON workout_set WHEN NEW.exercise_id = ${squat.id}")
            val before = dumpEverything()

            assertTrue(runCatching { copy(copyRequest(listOf(unchanged("bench1"), unchanged("squat1")))) }.isFailure)
            assertTrue(runCatching { copyPrevious(empty) }.isFailure)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aCopyWhoseRecordRebuildFailsAddsNothingEither() =
        runBlocking {
            // 110 kg beats the bench record, so the rebuild must move the trophy; that write fails.
            failOn("BEFORE UPDATE OF is_personal_record ON workout_set")
            val before = dumpEverything()

            val picks = listOf(CopyPick(id("bench1"), SetValues(weightKg = 110.0, reps = 5)))
            assertTrue(runCatching { copy(copyRequest(picks)) }.isFailure)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aSourceThatChangedSinceTheUserSawItIsNotCopied() =
        runBlocking {
            val seen = daySets(day)
            workouts.deleteSet(id("bench2"))
            val before = dumpEverything()

            assertEquals(WorkoutCopyResult.SourceChanged, copy(copyRequest(listOf(unchanged("bench1")), seen)))
            assertEquals(before, dumpEverything())

            val seenAgain = daySets(day)
            workouts.addSet(WorkoutSet(exerciseId = squat.id, date = day, weightKg = 145.0, reps = 3))
            val withAdded = dumpEverything()
            assertEquals(WorkoutCopyResult.SourceChanged, copy(copyRequest(listOf(unchanged("bench1")), seenAgain)))
            assertEquals(withAdded, dumpEverything())
        }

    @Test
    fun aMoveOnlyChangesDateAndOrderOfTheMovedRowsAndTheTwoDaysComments() =
        runBlocking {
            val before = dumpEverything()
            val plan = move.plan(day, later)
            assertEquals(4, plan.moved.setCount)
            assertEquals(1, plan.target.setCount)

            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            val after = dumpEverything()
            assertEquals(before - "workout_set" - "workout_comment", after - "workout_set" - "workout_comment")
            val moved = listOf("bench1", "bench2", "squat1", "run1").map { id(it).toString() }
            // Bench and the run are new on that day, after its squat; the squat keeps its place and follows its set.
            val places = mapOf(moved[0] to (1 to 1), moved[1] to (2 to 1), moved[2] to (2 to 0), moved[3] to (1 to 2))
            val expected =
                rowsOf(before, "workout_set").map { row ->
                    val place = places[row[ID]] ?: return@map row
                    row.toMutableList().apply {
                        set(DATE, later.toString())
                        set(ORDER, place.first.toString())
                        set(POSITION, place.second.toString())
                    }
                }
            assertEquals("same ids, same values, comments, ticks and marks", expected, rowsOf(after, "workout_set"))
            assertEquals(
                "the old day's comment is gone, the target's has both, target first",
                listOf(
                    listOf(empty.toString(), "Only a comment"),
                    listOf(later.toString(), "Rest after\nHeavy day"),
                ),
                rowsOf(after, "workout_comment"),
            )
            assertEquals(listOf(squat.id, bench.id, run.id), WorkoutOrder.exerciseIds(daySets(later)))
            assertEquals(emptyList<WorkoutSet>(), daySets(day))
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun aMoveInterruptedMidwayChangesNothing() =
        runBlocking {
            val plan = move.plan(day, later)
            failOn("BEFORE UPDATE OF date ON workout_set WHEN NEW.id = ${id("run1")}")
            val before = dumpEverything()

            assertTrue(runCatching { move(plan) }.isFailure)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aMoveWhoseCommentWriteFailsMovesNoSetEither() =
        runBlocking {
            val plan = move.plan(day, later)
            // The sets are moved first; the comment of the old day is removed last, and that fails.
            failOn("BEFORE DELETE ON workout_comment")
            val before = dumpEverything()

            assertTrue(runCatching { move(plan) }.isFailure)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aMoveAfterEitherDayChangedMovesNothingAndStatesTheDaysAgain() =
        runBlocking {
            val plan = move.plan(day, later)
            workouts.saveWorkoutComment(WorkoutComment(later, "Changed meanwhile"))
            val before = dumpEverything()

            val result = move(plan)

            assertEquals(WorkoutMoveResult.Changed(move.plan(day, later)), result)
            assertEquals(before, dumpEverything())
            val again = move.plan(day, later)
            workouts.deleteSet(id("bench2"))
            assertTrue(move(again) is WorkoutMoveResult.Changed)
        }

    @Test
    fun aJoinedCommentUpToTheLimitIsKeptWholeAndOneLongerRefusesTheMove() =
        runBlocking {
            val target = "t".repeat(600)
            workouts.saveWorkoutComment(WorkoutComment(later, target))
            workouts.saveWorkoutComment(WorkoutComment(day, "m".repeat(CommentText.MAX_LENGTH - 600)))
            val before = dumpEverything()

            assertEquals(WorkoutMoveResult.Refused(MoveRefusal.COMMENT_TOO_LONG), move(move.plan(day, later)))
            // Even a plan that skipped the check is refused by the write itself.
            assertEquals(
                WorkoutMoveResult.Refused(MoveRefusal.COMMENT_TOO_LONG),
                transfers.moveWorkout(move.plan(day, later), recordRule),
            )
            assertEquals(before, dumpEverything())

            val fits = "m".repeat(CommentText.MAX_LENGTH - 600 - 1)
            workouts.saveWorkoutComment(WorkoutComment(day, fits))
            assertTrue(move(move.plan(day, later)) is WorkoutMoveResult.Moved)
            val joined = workouts.observeWorkoutComment(later).first()!!.text
            assertEquals("$target\n$fits", joined)
            assertEquals(CommentText.MAX_LENGTH, joined.length)
        }

    @Test
    fun aMovedRecordKeepsOrHandsOverTheTrophyByItsNewDateAndOrder() =
        runBlocking {
            // A second 102.5 kg x 5 bench on the later day ties the record of the day: the earlier set holds it.
            val tie =
                workouts.addSet(
                    WorkoutSet(exerciseId = bench.id, date = later.plusDays(1), weightKg = 102.5, reps = 5),
                )
            database.workoutSetDao().rebuildMarks(bench.id, recordRule)
            assertTrue(id("bench2") in marked())

            // Moved after the tie, the set that was first is second now and hands the trophy over.
            move(move.plan(day, later.plusDays(2)))

            assertTrue(tie.id in marked())
            assertTrue(id("bench2") !in marked())
            assertTrue(database.marksAreCurrent())
            assertEquals(0, database.workoutSetDao().rebuildAllMarks(recordRule))
        }

    @Test
    fun homeCalendarHistoryAndCsvExportFollowTheOrderAfterACopyAndAMove() =
        runBlocking {
            copy(copyRequest(listOf(unchanged("run1"), unchanged("squat1"), unchanged("bench1"))))
            move(move.plan(earlier, later))
            val expected = WorkoutOrder.sort(daySets(later))
            // Squat (already there, first), then bench, the run (copied in that order), then the pound exercise.
            assertEquals(listOf(squat.id, bench.id, run.id, landmine.id), WorkoutOrder.exerciseIds(expected))
            val expectedIds = expected.map { it.id }

            // Home and the training screen's exercise sheet read the day.
            assertEquals(expectedIds, daySets(later).map { it.id })
            // Calendar: the day panel builds one day, the list view a range.
            val allExercises = exercises.observeExercises().first().associateBy { it.id }
            val categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
            val categoryList = categories.observeCategories().first()
            val panel = WorkoutDays.build(daySets(later), allExercises, categoryList).single()
            val list =
                WorkoutDays
                    .build(workouts.observeSetsBetween(earlier, later).first(), allExercises, categoryList)
                    .single { it.date == later }
            for (built in listOf(
                panel,
                list,
            )) {
                assertEquals(expectedIds, built.exercises.flatMap { it.sets }.map { it.id })
            }
            // History of the bench: the day's sets in their order (the moved one and the copy).
            val history = RoomExerciseHistoryRepository(database.workoutSetDao(), Dispatchers.IO)
            assertEquals(
                expected.filter { it.exerciseId == bench.id }.map { it.id },
                history
                    .getHistoryPage(bench.id, null, 10)
                    .first { it.date == later }
                    .sets
                    .map { it.id },
            )
            // CSV export: by date, then the day's order, weights in each exercise's unit.
            val measurements =
                RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), Dispatchers.IO)
            val csv = StringBuilder()
            CsvExportWriter(workouts, exercises, categories, measurements, FakeSettingsRepository())
                .writeWorkouts(ExportDateRange.All, csv)
            val rows = Rfc4180.parse(csv.toString().toByteArray()).drop(1).filter { it[0] == later.toString() }
            assertEquals(expected.map { allExercises.getValue(it.exerciseId).name }, rows.map { it[1] })
            assertEquals(listOf("225", "lb"), rows.last().subList(3, 5))
        }

    private fun time(
        date: LocalDate,
        hour: Int,
        running: Boolean = false,
    ): WorkoutTime {
        val start = TimePoint(date.atTime(hour, 0).toInstant(ZoneOffset.UTC), ZoneOffset.ofHours(1))
        return WorkoutTime(date, start, if (running) null else start.copy(instant = start.instant.plusSeconds(4500)))
    }

    @Test
    fun aMoveTakesTheWorkoutTimeAlongAndChangesOnlyItsDate() =
        runBlocking {
            val recorded = time(day, 17)
            times.saveWorkoutTime(recorded, seen = null)
            val before = dumpEverything()
            val plan = move.plan(day, later)
            assertEquals(recorded, plan.moved.time)

            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            val after = dumpEverything()
            val changed = listOf("workout_set", "workout_comment", WORKOUT_TIME_TABLE)
            assertEquals(before - changed.toSet(), after - changed.toSet())
            val expected = rowsOf(before, WORKOUT_TIME_TABLE).map { listOf(later.toString()) + it.drop(1) }
            assertEquals(
                "the same instants and offsets, now on the target day",
                expected,
                rowsOf(after, WORKOUT_TIME_TABLE),
            )
            assertEquals(recorded.copy(date = later), times.observeWorkoutTime(later).first())
        }

    @Test
    fun aMoveOntoADayWithItsOwnTimeKeepsThatOneAndDeletesTheMovedOne() =
        runBlocking {
            times.saveWorkoutTime(time(day, 17), seen = null)
            val kept = time(later, 7, running = true)
            times.saveWorkoutTime(kept, seen = null)
            val plan = move.plan(day, later)
            assertTrue(WorkoutMove.dropsMovedTime(plan))

            assertEquals(WorkoutMoveResult.Moved(plan), move(plan))

            assertEquals(listOf(kept), times.getWorkoutTimesBetween(LocalDate.MIN, LocalDate.MAX))
        }

    @Test
    fun aMoveWhoseTimeWriteFailsMovesNothing() =
        runBlocking {
            times.saveWorkoutTime(time(day, 17), seen = null)
            val plan = move.plan(day, later)
            failOn("BEFORE UPDATE ON workout_time")
            val before = dumpEverything()

            assertTrue(runCatching { move(plan) }.isFailure)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aTimeStartedSinceTheConfirmationMovesNothing() =
        runBlocking {
            val plan = move.plan(day, later)
            times.startWorkoutTime(later, time(later, 7).start)
            val before = dumpEverything()

            assertTrue(move(plan) is WorkoutMoveResult.Changed)

            assertEquals(before, dumpEverything())
        }

    @Test
    fun aCopyNeverCopiesTheWorkoutTime() =
        runBlocking {
            times.saveWorkoutTime(time(day, 17), seen = null)
            val before = rowsOf(dumpEverything(), WORKOUT_TIME_TABLE)

            copy(copyRequest(listOf(unchanged("bench1")), target = empty))
            copyPrevious(empty.plusDays(7))

            assertEquals(before, rowsOf(dumpEverything(), WORKOUT_TIME_TABLE))
        }

    internal companion object {
        const val SEQUENCE = "sqlite_sequence"
        val WORKOUT_SET_COLUMNS =
            listOf(
                "id",
                "exercise_id",
                "date",
                "set_order",
                "weight_kg",
                "reps",
                "distance_m",
                "duration_s",
                "distance_unit",
                "comment",
                "is_completed",
                "is_personal_record",
                "set_type",
                "parent_set_id",
                "exercise_position",
                // Added in version 16 (EFF-01).
                "effort",
                "plan_reps_min",
                "plan_reps_max",
                "plan_effort",
                "drop_percent",
                "is_planned",
            )
        val ID = WORKOUT_SET_COLUMNS.indexOf("id")
        val DATE = WORKOUT_SET_COLUMNS.indexOf("date")
        val ORDER = WORKOUT_SET_COLUMNS.indexOf("set_order")
        val WEIGHT = WORKOUT_SET_COLUMNS.indexOf("weight_kg")
        val COMMENT = WORKOUT_SET_COLUMNS.indexOf("comment")
        val COMPLETED = WORKOUT_SET_COLUMNS.indexOf("is_completed")
        val MARK = WORKOUT_SET_COLUMNS.indexOf("is_personal_record")
        val PARENT = WORKOUT_SET_COLUMNS.indexOf("parent_set_id")
        val POSITION = WORKOUT_SET_COLUMNS.indexOf("exercise_position")
    }
}

/** [WorkoutTransferStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverWorkoutTransferTest : WorkoutTransferStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "workout-transfer.db"
    }
}

/** [WorkoutTransferStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryWorkoutTransferTest : WorkoutTransferStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
