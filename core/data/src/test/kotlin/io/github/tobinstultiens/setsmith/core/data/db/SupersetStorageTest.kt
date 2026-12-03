package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.export.Rfc4180
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutDays
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyPreviousWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySupersetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Supersets (LOG-11) on the real repositories: on the bundled SQLite driver the app ships ([BundledDriverSupersetTest])
 * and on the framework driver of the in-memory test database ([InMemorySupersetTest]).
 *
 * Every write of the superset repository is compared with a full dump of every table and the header: it changes only
 * the superset rows and, where members have to come together, the `exercise_position` of the sets that move; never a
 * value, comment, tick or record mark of a set. A write interrupted midway changes nothing. Every existing write path
 * (set delete, delete from the day, replace, reorder, bulk history deletion, deleting an exercise, copy and move)
 * keeps the invariants: members adjacent, no superset with fewer than two members, an exercise in at most one
 * superset per day; the foreign keys hold.
 */
abstract class SupersetStorageTest {
    internal lateinit var database: SetsmithDatabase
    private val workoutTimes get() = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
    private lateinit var workouts: RoomWorkoutRepository
    private lateinit var exercises: RoomExerciseRepository
    private lateinit var supersets: RoomSupersetRepository
    private lateinit var transfers: RoomWorkoutTransferRepository
    private lateinit var save: SaveSetUseCase
    private lateinit var bench: Exercise
    private lateinit var squat: Exercise
    private lateinit var run: Exercise
    private lateinit var row: Exercise

    /** The day the tests group: bench (two sets), squat, run, row, in that order. */
    private val day = LocalDate.of(2026, 12, 2)

    /** An earlier day: bench and squat. */
    private val earlier = LocalDate.of(2026, 11, 30)

    /** A later day with a squat. */
    private val later = LocalDate.of(2026, 12, 4)

    private val red = CategoryRules.palette[0]
    private val blue = CategoryRules.palette[1]

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
        supersets = RoomSupersetRepository(database.supersetDao(), database.workoutTransferDao(), Dispatchers.IO)
        transfers = RoomWorkoutTransferRepository(database.workoutTransferDao(), Dispatchers.IO)
        save =
            SaveSetUseCase(
                workouts,
                RebuildPersonalRecordsUseCase(
                    RoomRecordMarkRepository(database.workoutSetDao(), database, Dispatchers.IO),
                ),
                FakeSetAutomation(),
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
        row = all.first { it.type == ExerciseType.WEIGHT_AND_REPS && it.id !in listOf(bench.id, squat.id) }
        log(bench, earlier, 90.0)
        log(squat, earlier, 130.0)
        log(bench, day, 100.0)
        log(squat, day, 140.0)
        log(bench, day, 102.5)
        log(run, day, 0.0)
        log(row, day, 60.0)
        log(squat, later, 150.0)
        database.rebuildAndStampMarks()
    }

    private suspend fun log(
        exercise: Exercise,
        date: LocalDate,
        kg: Double,
    ): WorkoutSet {
        val values =
            if (exercise.type == ExerciseType.WEIGHT_AND_REPS) {
                SetValues(weightKg = kg, reps = 5)
            } else {
                SetValues(distanceMetres = 5000.0, durationSeconds = 1500)
            }
        return (save(exercise, date, values) as SaveSetResult.Saved).set
    }

    private suspend fun order(date: LocalDate) = WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first())

    private suspend fun supersetsOn(date: LocalDate) = supersets.observeSupersetsOn(date).first()

    private suspend fun group(
        vararg exercises: Exercise,
        date: LocalDate = day,
        name: String = "Superset 1",
        color: Int = red,
        restAfterFullRound: Boolean = false,
    ): Long {
        val settings = SupersetSettings(name, color, restAfterFullRound = restAfterFullRound)
        val result = supersets.createSuperset(date, exercises.map { it.id }, settings)
        return (result as SupersetWriteResult.Done).supersetId!!
    }

    /** Makes the next matching write of the writer connection fail, as a crash or a full disk would. */
    private suspend fun failOn(trigger: String) =
        database.useWriterConnection { connection ->
            connection.usePrepared("DROP TRIGGER IF EXISTS temp.fail") { it.step() }
            connection.usePrepared("CREATE TEMP TRIGGER fail $trigger BEGIN SELECT RAISE(ABORT, 'interrupted'); END") {
                it.step()
            }
        }

    private suspend fun stopFailing() =
        database.useWriterConnection { connection ->
            connection.usePrepared("DROP TRIGGER IF EXISTS temp.fail") { it.step() }
        }

    /** The workout_set rows of [dump] without their exercise position. */
    private fun setsWithoutPosition(dump: Map<String, List<List<String>>>): List<List<String>> {
        val position = dump.getValue("workout_set").first().indexOf("exercise_position")
        return dump.getValue("workout_set").map { row -> row.filterIndexed { index, _ -> index != position } }
    }

    /** Asserts the invariants of supersets on every day: at least two members, adjacent, members have sets. */
    private suspend fun assertInvariants() {
        val all = database.dumpEverything()
        val members = all.getValue("superset_exercise").drop(1)
        val supersetRows = all.getValue("superset").drop(1)
        for (superset in supersetRows) {
            val id = superset[0]
            val ofIt = members.filter { it[0] == id }
            assertTrue("superset $id has ${ofIt.size} members", ofIt.size >= 2)
            val date = LocalDate.parse(superset[1])
            val dayOrder = order(date)
            val places = ofIt.map { dayOrder.indexOf(it[2].toLong()) }.sorted()
            assertTrue("members of $id have sets that day: $places", places.first() >= 0)
            assertEquals("members of $id are next to each other", ofIt.size - 1, places.last() - places.first())
        }
        assertEquals(listOf("ok"), database.pragmaRows("PRAGMA integrity_check"))
        assertEquals(emptyList<String>(), database.pragmaRows("PRAGMA foreign_key_check"))
    }

    @Test
    fun groupingWritesOnlyTheSupersetRowsAndThePositionsThatMove() =
        runBlocking {
            val before = database.dumpEverything()

            val id = group(bench, run)

            val after = database.dumpEverything()
            val changed = setOf("superset", "superset_exercise", "workout_set", "sqlite_sequence")
            assertEquals(before - changed, after - changed)
            assertEquals(
                before.getValue("sqlite_sequence") + listOf(listOf("superset", id.toString())),
                after.getValue("sqlite_sequence").sortedBy { it[0] != "superset" }.let { rows ->
                    before.getValue("sqlite_sequence") + rows.filter { it[0] == "superset" }
                },
            )
            assertEquals(
                // Jump on, rest after a full round off: both options' defaults.
                listOf(listOf(id.toString(), day.toString(), "Superset 1", red.toString(), "1", "0")),
                after.getValue("superset").drop(1),
            )
            assertEquals(
                listOf(listOf(id, day, bench.id), listOf(id, day, run.id)).map { it.map(Any::toString) }.toSet(),
                after.getValue("superset_exercise").drop(1).toSet(),
            )
            // Values, comments, ticks and record marks of every set are untouched; only positions moved.
            assertEquals(setsWithoutPosition(before), setsWithoutPosition(after))
            assertEquals(listOf(bench.id, run.id, squat.id, row.id), order(day))
            assertTrue(database.marksAreCurrent())
            assertInvariants()
        }

    @Test
    fun editingAndDissolvingChangeNoSetAndNoTrophy() =
        runBlocking {
            val id = group(bench, run)
            val grouped = database.dumpEverything()

            assertEquals(
                SupersetWriteResult.Done(id),
                supersets.updateSuperset(id, SupersetSettings(" Arms ", blue, false, restAfterFullRound = true)),
            )
            val edited = database.dumpEverything()
            assertEquals(grouped - "superset", edited - "superset")
            assertEquals(
                listOf(listOf(id.toString(), day.toString(), "Arms", blue.toString(), "0", "1")),
                edited.getValue("superset").drop(1),
            )

            assertEquals(SupersetWriteResult.Done(null), supersets.dissolveSuperset(id))
            val dissolved = database.dumpEverything()
            assertEquals(
                grouped - setOf("superset", "superset_exercise"),
                dissolved - setOf("superset", "superset_exercise"),
            )
            assertEquals(1, dissolved.getValue("superset").size)
            assertEquals(1, dissolved.getValue("superset_exercise").size)
            // The exercises and their sets stay where they are.
            assertEquals(listOf(bench.id, run.id, squat.id, row.id), order(day))
            assertTrue(database.marksAreCurrent())
        }

    @Test
    fun addingAndRemovingKeepTheBlockAndTheLastButOneMemberDissolvesIt() =
        runBlocking {
            val id = group(bench, squat)
            assertEquals(SupersetWriteResult.Done(id), supersets.addToSuperset(id, listOf(row.id)))
            assertEquals(listOf(bench.id, squat.id, row.id, run.id), order(day))
            assertEquals(listOf(bench.id, squat.id, row.id), supersetsOn(day).single().exerciseIds)

            // A removed member stays in the day, directly after the superset.
            val beforeRemoval = database.dumpEverything()
            assertEquals(SupersetWriteResult.Done(id), supersets.removeFromSuperset(id, bench.id))
            assertEquals(listOf(squat.id, row.id, bench.id, run.id), order(day))
            assertEquals(setsWithoutPosition(beforeRemoval), setsWithoutPosition(database.dumpEverything()))
            assertInvariants()

            assertEquals(SupersetWriteResult.Done(null), supersets.removeFromSuperset(id, squat.id))
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertEquals(listOf(row.id, squat.id, bench.id, run.id), order(day))
            assertInvariants()
        }

    @Test
    fun aWriteThatDoesNotFitTheDayAnyMoreIsRefusedAndWritesNothing() =
        runBlocking {
            val id = group(bench, run)
            val before = database.dumpEverything()
            val settings = SupersetSettings("Superset 2", red)

            // An exercise not in the day, one already in a superset, a single one.
            assertEquals(
                SupersetWriteResult.Refused,
                supersets.createSuperset(later, listOf(bench.id, squat.id), settings),
            )
            assertEquals(
                SupersetWriteResult.Refused,
                supersets.createSuperset(day, listOf(bench.id, squat.id), settings),
            )
            assertEquals(SupersetWriteResult.Refused, supersets.createSuperset(day, listOf(squat.id), settings))
            // An empty name, a colour not in the palette, a superset that is gone, a member it does not have.
            assertEquals(
                SupersetWriteResult.Refused,
                supersets.createSuperset(day, listOf(squat.id, row.id), settings.copy(name = " ")),
            )
            assertEquals(SupersetWriteResult.Refused, supersets.updateSuperset(id, settings.copy(color = 0x0102)))
            assertEquals(SupersetWriteResult.Refused, supersets.updateSuperset(id + 1, settings))
            assertEquals(SupersetWriteResult.Refused, supersets.removeFromSuperset(id, squat.id))
            assertEquals(SupersetWriteResult.Refused, supersets.addToSuperset(id, listOf(bench.id)))
            assertEquals(SupersetWriteResult.Refused, supersets.dissolveSuperset(id + 1))

            assertEquals(before, database.dumpEverything())
        }

    @Test
    fun everyWriteInterruptedMidwayChangesNothing() =
        runBlocking {
            val id = group(bench, squat)
            val before = database.dumpEverything()
            val settings = SupersetSettings("Superset 2", red)

            // A new superset: its row is written, its members fail.
            failOn("BEFORE INSERT ON superset_exercise")
            assertTrue(runCatching { supersets.createSuperset(day, listOf(row.id, run.id), settings) }.isFailure)
            // Adding and removing: the members are written before the positions; the position write fails.
            failOn("BEFORE UPDATE OF exercise_position ON workout_set")
            assertTrue(runCatching { supersets.addToSuperset(id, listOf(row.id)) }.isFailure)
            assertTrue(runCatching { supersets.removeFromSuperset(id, bench.id) }.isFailure)
            // The member rows go with the superset row in one statement.
            failOn("BEFORE DELETE ON superset_exercise")
            assertTrue(runCatching { supersets.dissolveSuperset(id) }.isFailure)
            failOn("BEFORE UPDATE ON superset")
            assertTrue(runCatching { supersets.updateSuperset(id, settings) }.isFailure)
            stopFailing()
            assertEquals(before, database.dumpEverything())

            // Copies: the sets are in, the superset is not.
            val seen = supersetsOn(day).single()
            failOn("BEFORE INSERT ON superset_exercise")
            assertTrue(runCatching { CopySupersetUseCase(supersets)(SupersetCopyRequest(seen, later)) }.isFailure)
            // Copy previous onto the next day copies the day with the superset.
            assertTrue(runCatching { CopyPreviousWorkoutUseCase(transfers)(day.plusDays(1)) }.isFailure)
            // A move: the superset has moved, the sets not yet.
            failOn("BEFORE UPDATE OF date ON workout_set")
            val move = MoveWorkoutUseCase(workouts, transfers, supersets, workoutTimes)
            assertTrue(runCatching { move(move.plan(day, later.plusDays(2))) }.isFailure)
            stopFailing()
            assertEquals(before, database.dumpEverything())
        }

    @Test
    fun theForeignKeysKeepAMemberOnItsSupersetsDayAndAnExerciseInOneSupersetADay() =
        runBlocking {
            val id = group(bench, squat)
            val dao = database.supersetDao()
            // A member row on another day than its superset is refused (composite key).
            assertTrue(runCatching { dao.insertMembers(listOf(SupersetExerciseEntity(id, later, run.id))) }.isFailure)
            // The same exercise in a second superset on the same day is refused (primary key date, exercise).
            val other =
                dao.insertSuperset(
                    SupersetEntity(date = day, name = "Other", color = red, jumpBetweenExercises = true),
                )
            assertTrue(
                runCatching { dao.insertMembers(listOf(SupersetExerciseEntity(other, day, bench.id))) }.isFailure,
            )
            // A member of an exercise that does not exist is refused.
            assertTrue(runCatching { dao.insertMembers(listOf(SupersetExerciseEntity(other, day, 9_999))) }.isFailure)
            dao.deleteSuperset(other)

            // Changing a superset's date takes its members along (ON UPDATE CASCADE).
            database.workoutTransferDao().moveSuperset(id, later)
            assertEquals(
                setOf(
                    listOf(id.toString(), later.toString(), bench.id.toString()),
                    listOf(id.toString(), later.toString(), squat.id.toString()),
                ),
                database
                    .dumpEverything()
                    .getValue("superset_exercise")
                    .drop(1)
                    .toSet(),
            )
            database.workoutTransferDao().moveSuperset(id, day)

            // Deleting an exercise deletes its sets, its membership and so the superset of two (ON DELETE CASCADE
            // and the trigger).
            database.exerciseDao().deleteById(squat.id)
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertEquals(1, database.dumpEverything().getValue("superset_exercise").size)
            assertInvariants()
        }

    @Test
    fun aSetSavedLaterBelongsToTheSupersetAndDeletingTheLastSetOfAMemberRemovesIt() =
        runBlocking {
            val id = group(bench, squat, run)
            val membership = database.dumpEverything().getValue("superset_exercise")
            val extra = log(run, day, 0.0)
            assertEquals(membership, database.dumpEverything().getValue("superset_exercise"))
            assertEquals(listOf(bench.id, squat.id, run.id), supersetsOn(day).single().exerciseIds)

            // One of two bench sets: the bench stays a member.
            workouts.deleteSet(
                workouts
                    .observeSetsOn(day)
                    .first()
                    .first { it.exerciseId == bench.id }
                    .id,
            )
            assertEquals(listOf(bench.id, squat.id, run.id), supersetsOn(day).single().exerciseIds)
            // The last bench set: it leaves.
            workouts.deleteSet(
                workouts
                    .observeSetsOn(day)
                    .first()
                    .single { it.exerciseId == bench.id }
                    .id,
            )
            assertEquals(listOf(squat.id, run.id), supersetsOn(day).single().exerciseIds)
            // Both run sets: down to one member, dissolved.
            workouts.deleteSet(extra.id)
            workouts.deleteSet(
                workouts
                    .observeSetsOn(day)
                    .first()
                    .single { it.exerciseId == run.id }
                    .id,
            )
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertTrue(id > 0)
            assertInvariants()
        }

    @Test
    fun deletingAMemberFromTheDayRemovesItAndAPairDissolves() =
        runBlocking {
            group(bench, squat, run)
            val daySets = workouts.observeSetsOn(day).first()
            workouts.deleteExercisesOn(day, listOf(run.id), WorkoutRemoval.of(daySets, listOf(run.id)))
            assertEquals(listOf(bench.id, squat.id), supersetsOn(day).single().exerciseIds)
            val now = workouts.observeSetsOn(day).first()
            workouts.deleteExercisesOn(day, listOf(bench.id), WorkoutRemoval.of(now, listOf(bench.id)))
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertInvariants()
        }

    @Test
    fun aReplacementTakesTheMembersPlaceOrLeavesItAndAPairDissolves() =
        runBlocking {
            group(bench, squat, run)
            val press = exercises.observeExercises().first().first { it.name == "Overhead Press" || it.id == 5L }
            // New to the day: it takes the bench's place in the superset and in the day.
            workouts.moveSetsToExercise(day, bench.id, press.id)
            assertEquals(listOf(press.id, squat.id, run.id), supersetsOn(day).single().exerciseIds)
            assertEquals(listOf(press.id, squat.id, run.id, row.id), order(day))
            assertInvariants()
            // Already in the day (the row, in no superset): it keeps its own place; the squat leaves the superset.
            workouts.moveSetsToExercise(day, squat.id, row.id)
            assertEquals(listOf(press.id, run.id), supersetsOn(day).single().exerciseIds)
            assertInvariants()
            // Replaced by the other member: one is left, dissolved.
            workouts.moveSetsToExercise(day, run.id, press.id)
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertInvariants()
        }

    @Test
    fun aReorderMovesASupersetAsOneBlockAndAMemberOnlyWithinIt() =
        runBlocking {
            group(squat, run)
            assertEquals(listOf(bench.id, squat.id, run.id, row.id), order(day))
            // A request that would split the superset (row between its members) keeps it together.
            workouts.reorderExercises(day, listOf(squat.id, row.id, run.id, bench.id))
            assertEquals(listOf(squat.id, run.id, row.id, bench.id), order(day))
            // Within the block, the members may swap.
            workouts.reorderExercises(day, listOf(run.id, squat.id, row.id, bench.id))
            assertEquals(listOf(run.id, squat.id, row.id, bench.id), order(day))
            assertEquals(listOf(run.id, squat.id), supersetsOn(day).single().exerciseIds)
            assertInvariants()
        }

    @Test
    fun bulkHistoryDeletionLeavesNoSupersetWithFewerThanTwoAndNoneOnAnEmptiedDay() =
        runBlocking {
            group(bench, squat)
            group(bench, squat, date = earlier)
            val deletions = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)

            suspend fun delete(scope: HistoryScope) {
                val shown = deletions.observeCounts(scope).first()
                assertEquals(HistoryDeletion.Deleted(shown), DeleteWorkoutHistoryUseCase(deletions)(scope, shown))
            }
            delete(HistoryScope.DateRange(earlier, earlier))
            assertEquals(emptyList<Superset>(), supersetsOn(earlier))
            assertEquals(1, supersetsOn(day).size)
            delete(HistoryScope.OneExercise(squat.id))
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            group(bench, run)
            delete(HistoryScope.All)
            val dump = database.dumpEverything()
            assertEquals(1, dump.getValue("superset").size)
            assertEquals(1, dump.getValue("superset_exercise").size)
            assertInvariants()
        }

    @Test
    fun copyRecreatesTheSupersetAndMoveCarriesItAsItIs() =
        runBlocking {
            val id = group(bench, run, name = "Arms", restAfterFullRound = true)
            val seen = workouts.observeSetsOn(day).first()
            val seenSupersets = supersetsOn(day)
            val target = later.plusDays(1)
            val result =
                CopyWorkoutUseCase(transfers, exercises)(
                    WorkoutCopyRequest(day, target, seen, WorkoutTransfer.wholeDay(seen), seenSupersets),
                )
            assertTrue(result is WorkoutCopyResult.Copied)
            val copied = supersetsOn(target).single()
            assertNotEquals(id, copied.id)
            assertEquals(
                listOf("Arms", red, true, true),
                listOf(copied.name, copied.color, copied.jumpBetweenExercises, copied.restAfterFullRound),
            )
            assertEquals(listOf(bench.id, run.id), copied.exerciseIds)
            assertEquals(seenSupersets, supersetsOn(day))
            assertInvariants()

            // A copy from a view taken before the superset changed is refused.
            supersets.updateSuperset(id, SupersetSettings("Renamed", red))
            val stale =
                CopyWorkoutUseCase(transfers, exercises)(
                    WorkoutCopyRequest(day, target.plusDays(1), seen, WorkoutTransfer.wholeDay(seen), seenSupersets),
                )
            assertEquals(WorkoutCopyResult.SourceChanged, stale)

            // A move: the same superset, on the new day; a name the target day already has is allowed.
            val move = MoveWorkoutUseCase(workouts, transfers, supersets, workoutTimes)
            supersets.updateSuperset(copied.id, SupersetSettings("Renamed", red))
            val plan = move.plan(day, target)
            assertTrue(move(plan) is WorkoutMoveResult.Moved)
            val moved = supersetsOn(target)
            // bench and run were already in "Renamed" (the copy) on the target day: they stay there; the moved
            // superset keeps no member and is dissolved.
            assertEquals(listOf(copied.id), moved.map { it.id })
            assertEquals(emptyList<Superset>(), supersetsOn(day))
            assertInvariants()
        }

    @Test
    fun aMovedSupersetKeepsItsIdAndAMoveFromAStaleViewMovesNothing() =
        runBlocking {
            val id = group(squat, row, name = "Legs")
            val move = MoveWorkoutUseCase(workouts, transfers, supersets, workoutTimes)
            val target = later.plusDays(3)
            val plan = move.plan(day, target)
            supersets.updateSuperset(id, SupersetSettings("Legs and back", red))
            assertTrue(move(plan) is WorkoutMoveResult.Changed)
            assertEquals(1, supersetsOn(day).size)

            val before = database.dumpEverything()
            assertTrue(move(move.plan(day, target)) is WorkoutMoveResult.Moved)
            val moved = supersetsOn(target).single()
            assertEquals(
                listOf(id, "Legs and back", listOf(squat.id, row.id)),
                listOf(moved.id, moved.name, moved.exerciseIds),
            )
            // Only the date of the superset rows changed.
            val after = database.dumpEverything()
            assertEquals(
                before.getValue("superset").map { row ->
                    row.map { value -> if (value == day.toString()) target.toString() else value }
                },
                after.getValue("superset"),
            )
            assertInvariants()
        }

    @Test
    fun aCopiedMemberAlreadyInASupersetOnTheTargetDayStaysThere() =
        runBlocking {
            log(bench, later, 95.0)
            val there = group(squat, bench, date = later, name = "There")
            group(bench, squat, run, name = "Here")
            val result = CopyPreviousWorkoutUseCase(transfers)(later.plusDays(1))
            assertTrue(result is WorkoutCopyResult.Copied)
            // Copy previous takes the latest day before the target: "later" (squat and bench in "There").
            assertEquals(listOf(listOf(squat.id, bench.id)), supersetsOn(later.plusDays(1)).map { it.exerciseIds })

            // Copying "Here" to the later day: bench and squat stay in "There"; only run would be left, so no copy
            // of "Here" is made.
            val here = supersetsOn(day).single()
            assertTrue(CopySupersetUseCase(supersets)(SupersetCopyRequest(here, later)) is WorkoutCopyResult.Copied)
            assertEquals(listOf(there), supersetsOn(later).map { it.id })
            assertEquals(listOf(squat.id, bench.id), supersetsOn(later).single().exerciseIds)
            assertInvariants()
        }

    @Test
    fun copySupersetAddsItsExercisesAndSetsAsANewSupersetAndRebuildsTheMarks() =
        runBlocking {
            group(bench, run, name = "Pair", restAfterFullRound = true)
            val recent = supersets.observeRecentSupersets(later, 20).first()
            assertEquals(listOf("Pair"), recent.map { it.name })
            val target = later
            val before = database.dumpEverything()

            val result = CopySupersetUseCase(supersets)(SupersetCopyRequest(recent.single(), target))

            val copied = (result as WorkoutCopyResult.Copied).sets
            assertEquals(listOf(bench.id, bench.id, run.id), copied.map { it.exerciseId })
            assertEquals(listOf(squat.id, bench.id, run.id), order(target))
            assertEquals(listOf(bench.id, run.id), supersetsOn(target).single().exerciseIds)
            // The copy carries the superset's options too (TLS-01).
            assertEquals(true, supersetsOn(target).single().restAfterFullRound)
            assertTrue(copied.none { it.isCompleted || it.comment.isNotEmpty() })
            val after = database.dumpEverything()
            val untouched = setOf("superset", "superset_exercise", "workout_set", "sqlite_sequence")
            assertEquals(before - untouched, after - untouched)
            assertTrue(database.marksAreCurrent())
            assertInvariants()
        }

    /**
     * The members are next to each other in the stored order, so every reader of a day's order sees them together
     * without knowing about supersets: home and the training screen's "Exercises" sheet (the day's sets), the
     * calendar's day panel and list, the CSV export, the share text and "Add from workout". The exercise history
     * shows one exercise at a time, so it has no order of exercises to keep.
     */
    @Test
    fun everyReaderOfTheDaysOrderSeesTheMembersNextToEachOther() =
        runBlocking {
            // Bench, squat, run, row: grouping bench and run brings run up to the bench.
            group(bench, run)
            group(squat, row)
            val expected = listOf(bench.id, run.id, squat.id, row.id)
            val allExercises = exercises.observeExercises().first().associateBy { it.id }
            val names = expected.map { allExercises.getValue(it).name }

            // Home and the "Exercises" sheet.
            assertEquals(expected, WorkoutOrder.exerciseIds(workouts.observeSetsOn(day).first()))
            // The calendar: the day panel builds one day, the list view a range.
            val categories = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
            val categoryList = categories.observeCategories().first()
            val panel = WorkoutDays.build(workouts.observeSetsOn(day).first(), allExercises, categoryList).single()
            val list =
                WorkoutDays
                    .build(workouts.observeSetsBetween(earlier, later).first(), allExercises, categoryList)
                    .single { it.date == day }
            assertEquals(expected, panel.exercises.map { it.exercise.id })
            assertEquals(expected, list.exercises.map { it.exercise.id })
            // CSV export: by date, then the day's order.
            val measurements =
                RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), Dispatchers.IO)
            val csv = StringBuilder()
            CsvExportWriter(workouts, exercises, categories, measurements, FakeSettingsRepository())
                .writeWorkouts(ExportDateRange.All, csv)
            val rows = Rfc4180.parse(csv.toString().toByteArray()).drop(1).filter { it[0] == day.toString() }
            assertEquals(names, rows.map { it[1] }.distinct())
            // The share text.
            val share =
                BuildWorkoutShareUseCase(workouts, exercises, FakeSettingsRepository())(
                    day,
                    WorkoutShareOptions.Default,
                )
            assertEquals(names, share.exercises.map { it.name })
            // "Add from workout" of a routine day.
            assertEquals(expected, RoutineRules.exercisesOfWorkout(workouts.observeSetsOn(day).first()))
        }

    @Test
    fun theRecentSupersetsAreTheLatestBeforeTheDayNewestFirst() =
        runBlocking {
            group(bench, squat, date = earlier, name = "Old")
            group(bench, squat, name = "First")
            group(run, row, name = "Second")
            assertEquals(
                listOf("First", "Second", "Old"),
                supersets.observeRecentSupersets(later, 20).first().map { it.name },
            )
            assertEquals(listOf("First"), supersets.observeRecentSupersets(later, 1).first().map { it.name })
            assertEquals(listOf("Old"), supersets.observeRecentSupersets(day, 20).first().map { it.name })
            assertEquals(emptyList<Superset>(), supersets.observeRecentSupersets(earlier, 20).first())
        }
}

/** [SupersetStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverSupersetTest : SupersetStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "supersets.db"
    }
}

/** [SupersetStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemorySupersetTest : SupersetStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
