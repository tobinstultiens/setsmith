package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.applySetsmithConfiguration
import io.github.tobinstultiens.setsmith.core.data.db.context
import io.github.tobinstultiens.setsmith.core.data.db.dumpAll
import io.github.tobinstultiens.setsmith.core.data.export.Rfc4180
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDays
import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteExercisesFromWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseInWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseResult
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Reordering sets and exercises, replacing and deleting exercises of one day (LOG-07) on the real repositories, on
 * the database as the app opens it: a seeded file with the bundled SQLite driver the app ships. Every write is one
 * transaction (a write interrupted halfway leaves every table as it was), touches only its own day (every table is
 * compared row by row), and leaves no stale personal record mark.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomWorkoutDayWriterTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val databaseName = "day-writer.db"
    private lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var rebuild: RebuildPersonalRecordsUseCase
    private lateinit var replace: ReplaceExerciseInWorkoutUseCase
    private lateinit var delete: DeleteExercisesFromWorkoutUseCase
    private lateinit var reorderSets: ReorderSetsUseCase
    private var squat = 0L
    private var bench = 0L
    private var incline = 0L
    private var row = 0L

    private val day = LocalDate.of(2026, 12, 2)
    private val otherDay = LocalDate.of(2026, 11, 30)

    @Before
    fun setUp() =
        runTest(dispatcher) {
            context.deleteDatabase(databaseName)
            database =
                Room
                    .databaseBuilder(context, SetsmithDatabase::class.java, databaseName)
                    .applySetsmithConfiguration(BundledSQLiteDriver())
                    .build()
            workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), dispatcher)
            exercises = RoomExerciseRepository(database.exerciseDao(), dispatcher)
            rebuild =
                RebuildPersonalRecordsUseCase(RoomRecordMarkRepository(database.workoutSetDao(), database, dispatcher))
            replace = ReplaceExerciseInWorkoutUseCase(workouts, exercises, rebuild)
            delete = DeleteExercisesFromWorkoutUseCase(workouts, rebuild)
            reorderSets = ReorderSetsUseCase(workouts, rebuild)
            val byName = exercises.observeExercises().first().associate { it.name to it.id }
            squat = byName.getValue("Barbell Squat")
            bench = byName.getValue("Barbell Bench Press")
            incline = byName.getValue("Incline Dumbbell Press")
            row = byName.getValue("Barbell Row")
        }

    @After
    fun tearDown() {
        database.close()
        context.deleteDatabase(databaseName)
    }

    /** Logs a set as saving one does: added after the exercise's sets of that day, then the marks rebuilt. */
    private suspend fun log(
        exerciseId: Long,
        date: LocalDate = day,
        weightKg: Double = 80.0,
        reps: Int = 5,
        comment: String = "",
        completed: Boolean = false,
    ): WorkoutSet {
        val added =
            workouts.addSet(
                WorkoutSet(
                    exerciseId = exerciseId,
                    date = date,
                    weightKg = weightKg,
                    reps = reps,
                    comment = comment,
                    isCompleted = completed,
                ),
            )
        rebuild(exerciseId)
        return workouts.getSet(added.id)!!
    }

    private suspend fun exerciseOrder(date: LocalDate = day) =
        workouts
            .observeSetsOn(date)
            .first()
            .map { it.exerciseId }
            .distinct()

    private suspend fun setIds(
        exerciseId: Long,
        date: LocalDate = day,
    ) = workouts.observeSetsOn(date, exerciseId).first().map { it.id }

    private suspend fun marked(exerciseId: Long) =
        database
            .workoutSetDao()
            .getByExercise(exerciseId)
            .filter { it.isPersonalRecord }
            .map { it.id }
            .toSet()

    @Test
    fun `a set added by a calculator goes after its exercise's sets and a new exercise after the day's others`() =
        runTest(dispatcher) {
            val first = log(squat)
            log(bench)
            val second = log(squat)
            workouts.reorderExercises(day, listOf(bench, squat))
            val saveSet = SaveSetUseCase(workouts, rebuild, FakeSetAutomation())

            // What the 1RM and set calculators do (TLS-02): SaveSetUseCase on the day of the navigation key.
            saveSet(exercises.getExercise(squat)!!, day, SetValues(weightKg = 100.0, reps = 3))
            saveSet(exercises.getExercise(row)!!, day, SetValues(weightKg = 60.0, reps = 8))

            assertEquals(listOf(bench, squat, row), exerciseOrder())
            val squatSets = workouts.observeSetsOn(day, squat).first()
            assertEquals(listOf(first.id, second.id), squatSets.take(2).map { it.id })
            assertEquals(100.0, squatSets.last().weightKg, 0.0)
            assertEquals(listOf(1, 2, 3), squatSets.map { it.order })
        }

    /** Makes the next matching write of the writer connection fail, as a crash or a full disk would. */
    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    /**
     * Every row of every table, with the personal record mark of each set left out: the mark is derived from the
     * sets, so removing a day's record rightly hands it to a set of another day. The marks are checked on their own.
     */
    private suspend fun dumpWithoutMarks() =
        database.dumpAll().mapValues { (table, rows) ->
            if (table == "workout_set") rows.map { it.filterIndexed { index, _ -> index != MARK_COLUMN } } else rows
        }

    /** A realistic log: three exercises on [day] interleaved, one on [otherDay], a comment, a tick, a workout comment. */
    private suspend fun logTwoDays(): Map<String, WorkoutSet> {
        val sets =
            linkedMapOf(
                "squat1" to log(squat, weightKg = 100.0, comment = "Belt on"),
                "bench1" to log(bench, weightKg = 80.0),
                "squat2" to log(squat, weightKg = 105.0, completed = true),
                "row1" to log(row, weightKg = 70.0),
                "bench2" to log(bench, weightKg = 82.5, comment = "Paused"),
                "squat3" to log(squat, weightKg = 110.0),
                "otherBench" to log(bench, date = otherDay, weightKg = 90.0, comment = "Old best"),
                "otherSquat" to log(squat, date = otherDay, weightKg = 95.0),
            )
        workouts.saveWorkoutComment(WorkoutComment(day, "Heavy day"))
        workouts.saveWorkoutComment(WorkoutComment(otherDay, "Light day"))
        return sets
    }

    @Test
    fun newExercisesGoToTheEndAndAnExerciseWhoseLastSetIsDeletedComesBackAtTheEnd() =
        runTest(dispatcher) {
            val first = log(squat)
            log(bench)
            log(row)
            assertEquals(listOf(squat, bench, row), exerciseOrder())
            assertEquals(listOf(0, 1, 2), workouts.observeSetsOn(day).first().map { it.exercisePosition })

            workouts.reorderExercises(day, listOf(row, squat, bench))
            log(squat)
            assertEquals("a further set keeps its exercise's place", listOf(row, squat, bench), exerciseOrder())

            workouts.observeSetsOn(day, squat).first().forEach { workouts.deleteSet(it.id) }
            assertEquals("its last set deleted, it leaves the order", listOf(row, bench), exerciseOrder())
            log(squat)
            assertEquals("logged again, it comes back at the end", listOf(row, bench, squat), exerciseOrder())
            assertEquals(null, workouts.getSet(first.id))
        }

    /**
     * DAT-04's bulk deletes leave every remaining row as it was, positions included, so they can leave gaps in a day's
     * positions. The order rule sorts by position (then first logged), so a gap changes no order; a new exercise takes
     * one after the highest remaining position, and on an emptied day it starts at 0.
     */
    @Test
    fun bulkHistoryDeletesKeepTheRemainingOrderAndAnEmptiedDayStartsAFreshOne() =
        runTest(dispatcher) {
            logTwoDays()
            workouts.reorderExercises(day, listOf(row, squat, bench))
            workouts.reorderExercises(otherDay, listOf(squat, bench))
            val deletions = RoomHistoryDeletionRepository(database.workoutSetDao(), dispatcher)
            val deleteHistory = DeleteWorkoutHistoryUseCase(deletions)

            suspend fun delete(scope: HistoryScope) =
                assertTrue(deleteHistory(scope, deletions.observeCounts(scope).first()) is HistoryDeletion.Deleted)

            delete(HistoryScope.OneExercise(squat))

            assertEquals(listOf(row, bench), exerciseOrder())
            assertEquals(
                "a gap is left",
                setOf(0, 2),
                workouts
                    .observeSetsOn(day)
                    .first()
                    .map { it.exercisePosition }
                    .toSet(),
            )
            assertEquals(listOf(bench), exerciseOrder(otherDay))
            log(squat)
            assertEquals("logged again, it goes after the remaining ones", listOf(row, bench, squat), exerciseOrder())

            delete(HistoryScope.DateRange(otherDay, otherDay))

            assertEquals(emptyList<Long>(), exerciseOrder(otherDay))
            assertEquals("the other day is untouched", listOf(row, bench, squat), exerciseOrder())
            log(row, date = otherDay)
            log(bench, date = otherDay)
            assertEquals(listOf(row, bench), exerciseOrder(otherDay))
            assertEquals(listOf(0, 1), workouts.observeSetsOn(otherDay).first().map { it.exercisePosition })
        }

    @Test
    fun reorderingSetsRenumbersThemInOneTransactionAndTheirCommentsTicksAndValuesStay() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            // As stored now: each was the record when it was logged, the last one holds it now.
            val (s1, s2, s3) = listOf("squat1", "squat2", "squat3").map { workouts.getSet(sets.getValue(it).id)!! }
            val before = database.dumpAll()

            reorderSets(day, squat, listOf(s3.id, s1.id, s2.id))

            val after = workouts.observeSetsOn(day, squat).first()
            assertEquals(listOf(s3.id, s1.id, s2.id), after.map { it.id })
            assertEquals(listOf(1, 2, 3), after.map { it.order })
            assertEquals(
                "everything but the set order stays with each set",
                listOf(s3, s1, s2).map { it.copy(order = 0) },
                after.map { it.copy(order = 0) },
            )
            // Only the set order column of the squat sets of the day changed, nothing in any other row or table.
            val changed = database.dumpAll()
            assertEquals(before - "workout_set", changed - "workout_set")
            val untouched = { rows: List<List<String>> ->
                rows.filter { it[0].toLong() !in setOf(s1.id, s2.id, s3.id) }
            }
            assertEquals(untouched(before.getValue("workout_set")), untouched(changed.getValue("workout_set")))
        }

    @Test
    fun aSetReorderInterruptedHalfwayChangesNothing() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            val (s1, s2, s3) = listOf("squat1", "squat2", "squat3").map { sets.getValue(it) }
            // Reversing writes squat 1 (to 3) and then squat 3 (to 1): the second write fails.
            failOn("BEFORE UPDATE OF set_order ON workout_set WHEN NEW.id = ${s3.id}")
            val before = database.dumpAll()

            assertTrue(runCatching { workouts.reorderSets(day, squat, listOf(s3.id, s2.id, s1.id)) }.isFailure)

            assertEquals(before, database.dumpAll())
            assertEquals(listOf(s1.id, s2.id, s3.id), setIds(squat))
        }

    @Test
    fun reorderingTwoTiedSetsHandsTheTrophyToTheOneNowFirst() =
        runTest(dispatcher) {
            val first = log(bench, weightKg = 100.0, comment = "First")
            val second = log(bench, weightKg = 100.0)
            assertEquals(setOf(first.id), marked(bench))

            reorderSets(day, bench, listOf(second.id, first.id))

            // Of tied sets the earliest holds the record, and within a day the set order decides which is earliest.
            assertEquals(setOf(second.id), marked(bench))
            assertEquals("First", workouts.getSet(first.id)!!.comment)
        }

    @Test
    fun reorderingExercisesWritesOnlyPositionsOfThatDayAndChangesNoMark() =
        runTest(dispatcher) {
            logTwoDays()
            val before = database.dumpAll()

            workouts.reorderExercises(day, listOf(row, bench, squat))

            assertEquals(listOf(row, bench, squat), exerciseOrder())
            assertEquals(listOf(bench, squat), exerciseOrder(otherDay))
            val after = database.dumpAll()
            assertEquals(before - "workout_set", after - "workout_set")
            // Only the position column changes: every set keeps every other value, its mark included. (The position
            // was the last column until version 16 added the EFF-01 columns after it.)
            assertEquals(
                before.getValue("workout_set").map { row -> row.filterIndexed { i, _ -> i != POSITION_COLUMN } },
                after.getValue("workout_set").map { row -> row.filterIndexed { i, _ -> i != POSITION_COLUMN } },
            )
            // The other day keeps its positions too.
            val otherDayRows = { rows: List<List<String>> -> rows.filter { it[DATE_COLUMN] == otherDay.toString() } }
            assertEquals(otherDayRows(before.getValue("workout_set")), otherDayRows(after.getValue("workout_set")))
        }

    @Test
    fun anExerciseReorderInterruptedHalfwayChangesNothing() =
        runTest(dispatcher) {
            logTwoDays()
            failOn("BEFORE UPDATE OF exercise_position ON workout_set WHEN NEW.exercise_id = $squat")
            val before = database.dumpAll()

            assertTrue(runCatching { workouts.reorderExercises(day, listOf(row, bench, squat)) }.isFailure)

            assertEquals(before, database.dumpAll())
            assertEquals(listOf(squat, bench, row), exerciseOrder())
        }

    @Test
    fun replacingMovesOnlyThatDaysSetsWithCommentsAndTicksIntoTheOldPlace() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            val front = frontSquat()
            val before = dumpWithoutMarks()
            val squats = listOf("squat1", "squat2", "squat3").map { sets.getValue(it) }

            assertEquals(ReplaceExerciseResult.Replaced(3), replace(day, squat, front))

            assertEquals(listOf(front, bench, row), exerciseOrder())
            val moved = workouts.observeSetsOn(day, front).first()
            assertEquals(squats.map { it.id }, moved.map { it.id })
            assertEquals(listOf("Belt on", "", ""), moved.map { it.comment })
            assertEquals(listOf(false, true, false), moved.map { it.isCompleted })
            assertEquals(listOf(100.0, 105.0, 110.0), moved.map { it.weightKg })
            assertEquals(listOf(1, 2, 3), moved.map { it.order })
            // Every other row of every table is exactly as it was: other days, the workout comments, the exercises.
            val after = dumpWithoutMarks()
            assertEquals(before - "workout_set", after - "workout_set")
            val others = { rows: List<List<String>> -> rows.filter { it[0].toLong() !in squats.map { s -> s.id } } }
            assertEquals(others(before.getValue("workout_set")), others(after.getValue("workout_set")))
            // The squat record left with the day; the best squat of the other day holds it now.
            assertEquals(setOf(sets.getValue("otherSquat").id), marked(squat))
        }

    @Test
    fun anEditReadBeforeAReplaceDoesNotMoveTheSetBack() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            val edited = sets.getValue("squat2")
            // The edit read the set (UpdateSetUseCase: getSet), then a replace moved it to the row before the write.
            val readByTheEdit = workouts.getSet(edited.id)!!
            replace(day, squat, row)
            val moved = workouts.getSet(edited.id)!!

            workouts.updateSetValues(readByTheEdit.copy(weightKg = 107.5, reps = 4))

            assertEquals(moved.copy(weightKg = 107.5, reps = 4), workouts.getSet(edited.id))
            assertEquals(row, workouts.getSet(edited.id)!!.exerciseId)
            assertEquals(listOf(bench, row), exerciseOrder())
            assertEquals(listOf(1, 2, 3, 4), workouts.observeSetsOn(day, row).first().map { it.order })
        }

    @Test
    fun replacingIntoAnExerciseWithSetsThatDayAppendsThemAndItKeepsItsPlace() =
        runTest(dispatcher) {
            val sets = logTwoDays()

            replace(day, squat, row).let { assertEquals(ReplaceExerciseResult.Replaced(3), it) }

            assertEquals(listOf(bench, row), exerciseOrder())
            val rows = workouts.observeSetsOn(day, row).first()
            assertEquals(
                listOf("row1", "squat1", "squat2", "squat3").map { sets.getValue(it).id },
                rows.map { it.id },
            )
            assertEquals(listOf(1, 2, 3, 4), rows.map { it.order })
            assertEquals("the row's place, third as logged", setOf(2), rows.map { it.exercisePosition }.toSet())
            assertEquals(setOf(sets.getValue("otherSquat").id), setIds(squat, otherDay).toSet())
        }

    @Test
    fun replacingInterruptedHalfwayChangesNothing() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            val front = frontSquat()
            failOn("BEFORE UPDATE OF exercise_id ON workout_set WHEN NEW.id = ${sets.getValue("squat2").id}")
            val before = database.dumpAll()

            assertTrue(runCatching { replace(day, squat, front) }.isFailure)

            assertEquals(before, database.dumpAll())
        }

    @Test
    fun replacingHandsAMovedRecordBackAndJudgesTheMovedSetsAgainstTheNewExercisesHistory() =
        runTest(dispatcher) {
            val oldBest = log(squat, date = otherDay, weightKg = 120.0, reps = 3)
            val record = log(squat, weightKg = 130.0, reps = 3)
            val front = frontSquat()
            val frontHistory = log(front, date = otherDay, weightKg = 140.0, reps = 3)
            assertEquals(setOf(record.id), marked(squat))
            assertEquals(setOf(frontHistory.id), marked(front))

            replace(day, squat, front)

            assertEquals("the old exercise's next best set holds the trophy", setOf(oldBest.id), marked(squat))
            assertEquals("130 kg x 3 is no record next to 140 kg x 3", setOf(frontHistory.id), marked(front))
            // And the other way round: moved into an exercise with a lighter history, the set is its record.
            replace(otherDay, front, squat)
            assertEquals(setOf(frontHistory.id), marked(squat))
            assertEquals(setOf(record.id), marked(front))
        }

    @Test
    fun deletingRemovesOnlyThatDaysSetsOfTheChosenExercisesAndKeepsTheWorkoutComment() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            val before = dumpWithoutMarks()

            val removal = delete.removal(day, listOf(squat, row))
            assertEquals(WorkoutExerciseRemoval(exerciseCount = 2, setCount = 4, commentCount = 1), removal)
            assertEquals(WorkoutExerciseDeletion.Deleted(removal), delete(day, listOf(squat, row), removal))

            assertEquals(listOf(bench), exerciseOrder())
            val removed = listOf("squat1", "squat2", "squat3", "row1").map { sets.getValue(it).id.toString() }
            val after = dumpWithoutMarks()
            assertEquals(
                "the workout comments and every other table stay",
                before - "workout_set",
                after - "workout_set",
            )
            assertEquals(
                "every other set stays as it was",
                before.getValue("workout_set").filter { it[0] !in removed },
                after.getValue("workout_set"),
            )
            assertEquals(setOf(sets.getValue("otherSquat").id), marked(squat))
        }

    @Test
    fun deletingAfterTheSetsChangedRemovesNothingAndReportsTheNewCounts() =
        runTest(dispatcher) {
            logTwoDays()
            val removal = delete.removal(day, listOf(squat))
            log(squat, comment = "One more")
            val before = database.dumpAll()

            assertEquals(
                WorkoutExerciseDeletion.Changed(
                    WorkoutExerciseRemoval(exerciseCount = 1, setCount = 4, commentCount = 2),
                ),
                delete(day, listOf(squat), removal),
            )
            assertEquals(before, database.dumpAll())
        }

    @Test
    fun aDeleteInterruptedHalfwayChangesNothing() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            failOn("BEFORE DELETE ON workout_set WHEN OLD.id = ${sets.getValue("squat3").id}")
            val before = database.dumpAll()
            val removal = delete.removal(day, listOf(bench, squat))

            assertTrue(runCatching { delete(day, listOf(bench, squat), removal) }.isFailure)

            assertEquals(before, database.dumpAll())
        }

    @Test
    fun deletingARecordHandsTheTrophyToTheBestSetOfAnotherDayAndLeavesOtherExercisesMarks() =
        runTest(dispatcher) {
            val earlier = log(bench, date = otherDay, weightKg = 90.0)
            val record = log(bench, weightKg = 100.0)
            val squatRecord = log(squat, weightKg = 140.0)
            assertEquals(setOf(record.id), marked(bench))

            delete(day, listOf(bench), delete.removal(day, listOf(bench)))

            assertEquals(setOf(earlier.id), marked(bench))
            assertEquals(setOf(squatRecord.id), marked(squat))
        }

    @Test
    fun homeCalendarHistoryCsvExportAndAddFromWorkoutAllFollowTheStoredOrder() =
        runTest(dispatcher) {
            val sets = logTwoDays()
            workouts.reorderExercises(day, listOf(row, bench, squat))
            reorderSets(day, squat, listOf("squat3", "squat1", "squat2").map { sets.getValue(it).id })
            val expectedExercises = listOf(row, bench, squat)
            val expectedSquats = listOf("squat3", "squat1", "squat2").map { sets.getValue(it).id }
            val expectedDay =
                listOf("row1", "bench1", "bench2", "squat3", "squat1", "squat2").map { sets.getValue(it).id }

            // Home and the training screen's exercise sheet both read the day.
            assertEquals(expectedDay, workouts.observeSetsOn(day).first().map { it.id })

            // Calendar: the day panel builds one day, the list view a range.
            val allExercises = exercises.observeExercises().first().associateBy { it.id }
            val categoryList = categories().observeCategories().first()
            val panel = WorkoutDays.build(workouts.observeSetsOn(day).first(), allExercises, categoryList).single()
            val list =
                WorkoutDays
                    .build(workouts.observeSetsBetween(otherDay, day).first(), allExercises, categoryList)
                    .single { it.date == day }
            for (built in listOf(panel, list)) {
                assertEquals(expectedExercises, built.exercises.map { it.exercise.id })
                assertEquals(expectedDay, built.exercises.flatMap { it.sets }.map { it.id })
            }

            // History of the exercise: the day's sets in their order.
            val history = RoomExerciseHistoryRepository(database.workoutSetDao(), dispatcher)
            assertEquals(
                expectedSquats,
                history
                    .getHistoryPage(squat, null, 10)
                    .first { it.date == day }
                    .sets
                    .map { it.id },
            )

            // CSV export: by date, then the day's order.
            val measurements =
                RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), dispatcher)
            val csv = StringBuilder()
            CsvExportWriter(workouts, exercises, categories(), measurements, FakeSettingsRepository())
                .writeWorkouts(ExportDateRange.All, csv)
            val rows = Rfc4180.parse(csv.toString().toByteArray()).drop(1).filter { it[0] == day.toString() }
            val names = allExercises.mapValues { it.value.name }
            assertEquals(
                listOf(row, bench, bench, squat, squat, squat).map { names.getValue(it) },
                rows.map { it[1] },
            )
            assertEquals(listOf("110", "100", "105"), rows.takeLast(3).map { it[3] })

            // Add from workout puts the exercises into the routine day in the day's order.
            val routines = RoomRoutineRepository(database.routineDao(), dispatcher)
            val routineDay = routines.addDay(routines.addRoutine(Routine(name = "Split")), "A")!!
            val supersets = RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), dispatcher)
            AddWorkoutToRoutineDayUseCase(workouts, exercises, supersets, routines)(routineDay, day)
            assertEquals(expectedExercises, routines.observeDayExercises(routineDay).first().map { it.exerciseId })
        }

    private fun categories() = RoomCategoryRepository(database.categoryDao(), dispatcher)

    private companion object {
        /** Indexes of columns in a `workout_set` row of [dumpAll]: the table's column order. */
        const val DATE_COLUMN = 2
        const val MARK_COLUMN = 11
        const val POSITION_COLUMN = 14
    }

    /** A second weight-and-reps leg exercise of the user's own, created once. */
    private suspend fun frontSquat(): Long =
        exercises
            .observeExercises()
            .first()
            .firstOrNull { it.name == "Front Squat" }
            ?.id
            ?: exercises.addExercise(
                Exercise(
                    name = "Front Squat",
                    categoryId = exercises.getExercise(squat)!!.categoryId,
                    type = exercises.getExercise(squat)!!.type,
                ),
            )
}
