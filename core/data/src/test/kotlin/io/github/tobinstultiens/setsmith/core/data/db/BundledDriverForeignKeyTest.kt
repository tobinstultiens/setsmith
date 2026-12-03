package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineDayEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterData
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The database as the app opens it: `Room.databaseBuilder` with [BundledSQLiteDriver] and the app's
 * configuration, exactly as `DatabaseModule.provideDatabase` builds it. Every other database test
 * uses the framework driver, so this one proves that the driver the app ships with seeds the
 * database and enforces foreign keys.
 */
@RunWith(AndroidJUnit4::class)
class BundledDriverForeignKeyTest {
    private lateinit var database: SetsmithDatabase

    @Before
    fun setUp() {
        database =
            Room
                .databaseBuilder(context, SetsmithDatabase::class.java, "bundled-driver.db")
                .applySetsmithConfiguration(BundledSQLiteDriver())
                .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun theStarterDataIsSeeded() =
        runTest {
            assertEquals(
                StarterData.categories.size,
                database
                    .categoryDao()
                    .observeAll()
                    .first()
                    .size,
            )
            assertEquals(
                StarterData.categories.sumOf { it.exercises.size },
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .size,
            )
            assertEquals(
                StarterMeasurements.measurements.size,
                database
                    .measurementDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    @Test
    fun deletingAnExerciseDeletesItsSets() =
        runTest {
            val bench =
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Barbell Bench Press" }
            val squat =
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Barbell Squat" }
            database.workoutSetDao().insert(set(bench.id))
            val kept = database.workoutSetDao().insert(set(squat.id))

            database.exerciseDao().deleteById(bench.id)

            assertEquals(
                listOf(kept),
                database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .map { it.id },
            )
        }

    @Test
    fun deletingACategoryDeletesItsExercisesAndTheirSets() =
        runTest {
            val chest =
                database
                    .categoryDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Chest" }
            val chestExercises =
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .filter { it.categoryId == chest.id }
            database.workoutSetDao().insert(set(chestExercises.first().id))

            database.categoryDao().deleteById(chest.id)

            val remaining = database.exerciseDao().observeAll().first()
            assertTrue(remaining.none { it.categoryId == chest.id })
            assertTrue(remaining.none { exercise -> chestExercises.any { it.id == exercise.id } })
            assertTrue(
                database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .isEmpty(),
            )
        }

    @Test
    fun deletingACategoryRemovesExactlyTheCountedRowsAndNothingOfOtherCategories() =
        runTest {
            val chest =
                database
                    .categoryDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Chest" }
            val exercises = database.exerciseDao().observeAll().first()
            val chestExercises = exercises.filter { it.categoryId == chest.id }
            val otherExercises = exercises.filter { it.categoryId != chest.id }
            // 1 + 2 + 3 sets on three chest exercises, on two days; one set on each of four other exercises.
            chestExercises.take(3).forEachIndexed { index, exercise ->
                repeat(index + 1) { order ->
                    database.workoutSetDao().insert(
                        set(exercise.id, date = day.plusDays(order % 2L), order = order + 1),
                    )
                }
            }
            otherExercises.take(4).forEach { database.workoutSetDao().insert(set(it.id)) }
            database.workoutCommentDao().upsert(WorkoutCommentEntity(date = day, comment = "heavy day"))
            val bodyWeight =
                database
                    .measurementDao()
                    .observeAll()
                    .first()
                    .first()
            database.measurementEntryDao().insert(entry(bodyWeight.id))
            val repository = RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
            val before = database.dumpAll()

            val shown = repository.getCategoryContents(chest.id)!!
            val result = repository.deleteCategory(chest.id, shown)
            val after = database.dumpAll()

            assertEquals(CategoryContents(exerciseCount = chestExercises.size, setCount = 6), shown)
            assertEquals(CategoryDeletion.Deleted(shown), result)
            val removed = dataTables.associateWith { table -> before.getValue(table) - after.getValue(table).toSet() }
            // The counts shown are exactly the rows removed, and every removed row belonged to the category.
            assertEquals(listOf(chest.id.toString()), removed.getValue("category").map { it[0] })
            assertEquals(shown.exerciseCount, removed.getValue("exercise").size)
            assertTrue(removed.getValue("exercise").all { it[2] == chest.id.toString() })
            assertEquals(shown.setCount, removed.getValue("workout_set").size)
            val chestExerciseIds = chestExercises.map { it.id.toString() }.toSet()
            assertTrue(removed.getValue("workout_set").all { it[1] in chestExerciseIds })
            // Nothing else was removed or changed.
            dataTables.forEach { table ->
                assertEquals(table, before.getValue(table) - removed.getValue(table).toSet(), after.getValue(table))
            }
            assertEquals(4, after.getValue("workout_set").size)
        }

    @Test
    fun deletingAnExerciseRemovesExactlyItsCountedSetsAndNothingOfAnyOtherExercise() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val bench = exercises.single { it.name == "Barbell Bench Press" }
            val others = exercises.filter { it.id != bench.id }
            // Three bench sets (one with a comment) on two days, and one set on each of five other exercises,
            // one of them on the same day as the bench sets.
            repeat(3) { order ->
                database.workoutSetDao().insert(
                    set(bench.id, date = day.plusDays(order % 2L), order = order + 1)
                        .copy(comment = if (order == 0) "felt easy" else ""),
                )
            }
            others.take(5).forEach { database.workoutSetDao().insert(set(it.id).copy(comment = "other ${it.id}")) }
            database.workoutCommentDao().upsert(WorkoutCommentEntity(date = day, comment = "heavy day"))
            database.workoutCommentDao().upsert(WorkoutCommentEntity(date = day.plusDays(1), comment = "bench only"))
            val repository = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
            val before = database.dumpAll()

            val shown = repository.getExerciseContents(bench.id)!!
            val result = repository.deleteExercise(bench.id, shown)
            val after = database.dumpAll()

            assertEquals(ExerciseContents(setCount = 3), shown)
            assertEquals(ExerciseDeletion.Deleted(shown), result)
            val removed = dataTables.associateWith { table -> before.getValue(table) - after.getValue(table).toSet() }
            assertEquals(listOf(bench.id.toString()), removed.getValue("exercise").map { it[0] })
            assertEquals(shown.setCount, removed.getValue("workout_set").size)
            assertTrue(removed.getValue("workout_set").all { it[1] == bench.id.toString() })
            // Nothing else was removed or changed: other exercises, their sets and comments, and both workout
            // comments, including the one of the day that has no sets left.
            dataTables.forEach { table ->
                assertEquals(table, before.getValue(table) - removed.getValue(table).toSet(), after.getValue(table))
            }
            assertEquals(5, after.getValue("workout_set").size)
            assertEquals(2, after.getValue("workout_comment").size)
        }

    @Test
    fun aTypeChangeRewritesOnlyTheSetsOfThatExercise() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val bench = exercises.single { it.name == "Barbell Bench Press" }
            database.workoutSetDao().insert(set(bench.id, weightKg = 100.0, reps = 5).copy(comment = "kept"))
            database.workoutSetDao().insert(set(bench.id, order = 2, weightKg = 20.0, reps = 0).copy(comment = "gone"))
            exercises.filter { it.id != bench.id }.take(5).forEach { database.workoutSetDao().insert(set(it.id)) }
            val repository = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
            val domainBench = repository.getExercise(bench.id)!!
            val before = database.dumpAll()

            val impact =
                TypeChangeRules.impact(domainBench.type, ExerciseType.REPS, repository.getLoggedSets(bench.id))
            val result =
                repository.updateExercise(
                    ExerciseUpdate(domainBench.copy(type = ExerciseType.REPS), domainBench, typeChange = impact),
                )
            val after = database.dumpAll()

            assertEquals(ExerciseUpdateResult.Updated, result)
            assertEquals(TypeChangeImpact(domainBench.type, ExerciseType.REPS, 2, 1, 1), impact)
            val benchId = bench.id.toString()
            assertEquals(
                before.getValue("workout_set").filter { it[1] != benchId },
                after.getValue("workout_set").filter { it[1] != benchId },
            )
            assertEquals(listOf("kept"), repository.getLoggedSets(bench.id).map { it.comment })
            assertEquals(
                before.getValue("exercise").filter { it[0] != benchId },
                after.getValue("exercise").filter { it[0] != benchId },
            )
            listOf("category", "measurement", "measurement_entry", "workout_comment").forEach {
                assertEquals(it, before.getValue(it), after.getValue(it))
            }
        }

    /**
     * Two routines with days; the bench press is in three days of both routines, twice in one of them. Returns the
     * ids of the routine exercise rows that hold the bench press.
     */
    private suspend fun routinesWithBench(
        bench: Long,
        others: List<Long>,
    ): RoutineFixture {
        val dao = database.routineDao()
        val push = dao.insertIfNameFree(routine("Push"))
        val full = dao.insertIfNameFree(routine("Full body"))
        val pushA = dao.insertDayAtEnd(push, "A")!!
        val pushB = dao.insertDayAtEnd(push, "B")!!
        val fullA = dao.insertDayAtEnd(full, "Monday")!!
        dao.appendExercises(pushA, listOf(bench, others[0], bench))
        dao.appendExercises(pushB, listOf(others[1], others[2]))
        dao.appendExercises(fullA, listOf(others[0], bench))
        val benchRows =
            listOf(pushA, pushB, fullA).flatMap { day -> dao.exercisesOf(day).filter { it.exerciseId == bench } }
        return RoutineFixture(push, full, pushA, pushB, fullA, benchRows.map { it.id.toString() }.toSet())
    }

    private data class RoutineFixture(
        val push: Long,
        val full: Long,
        val pushA: Long,
        val pushB: Long,
        val fullA: Long,
        val benchRows: Set<String>,
    )

    /** The rows of each data table in [before] that are not in [after]. */
    private fun removedRows(
        before: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
    ): Map<String, List<List<String>>> =
        dataTables.associateWith { table -> before.getValue(table) - after.getValue(table).toSet() }

    /** Nothing but [removed] differs between [before] and [after], and the foreign keys all hold. */
    private suspend fun assertOnlyRemoved(
        before: Map<String, List<List<String>>>,
        removed: Map<String, List<List<String>>>,
        after: Map<String, List<List<String>>>,
    ) {
        dataTables.forEach { table ->
            assertEquals(table, before.getValue(table) - removed.getValue(table).toSet(), after.getValue(table))
        }
        val violations =
            database.useWriterConnection { connection ->
                connection.usePrepared("PRAGMA foreign_key_check") { statement ->
                    buildList { while (statement.step()) add(statement.getText(0)) }
                }
            }
        assertEquals(emptyList<String>(), violations)
    }

    @Test
    fun deletingAnExerciseThroughTheExerciseEditorPathRemovesItFromEveryRoutineAndNothingElse() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val bench = exercises.single { it.name == "Barbell Bench Press" }.id
            val others = exercises.filter { it.id != bench }.take(3).map { it.id }
            val fixture = routinesWithBench(bench, others)
            repeat(2) { order -> database.workoutSetDao().insert(set(bench, order = order + 1)) }
            database.workoutSetDao().insert(set(others[0]))
            val repository = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
            val before = database.dumpAll()

            val shown = repository.getExerciseContents(bench)!!
            // Two sets, and in both routines (three routine rows): the delete confirmation names both.
            assertEquals(ExerciseContents(setCount = 2, routineCount = 2), shown)
            assertEquals(ExerciseDeletion.Deleted(shown), repository.deleteExercise(bench, shown))
            val after = database.dumpAll()

            val removed = removedRows(before, after)
            assertEquals(listOf(bench.toString()), removed.getValue("exercise").map { it[0] })
            assertEquals(2, removed.getValue("workout_set").size)
            // Exactly the three routine rows of the bench press, in both routines; days and routines stay.
            assertEquals(fixture.benchRows, removed.getValue("routine_exercise").map { it[0] }.toSet())
            assertEquals(3, fixture.benchRows.size)
            assertTrue(removed.getValue("routine").isEmpty())
            assertTrue(removed.getValue("routine_day").isEmpty())
            assertOnlyRemoved(before, removed, after)
            assertEquals(listOf(others[0]), database.routineDao().exercisesOf(fixture.pushA).map { it.exerciseId })
            assertEquals(listOf(others[0]), database.routineDao().exercisesOf(fixture.fullA).map { it.exerciseId })
            assertEquals(4, after.getValue("routine_exercise").size)
        }

    @Test
    fun deletingACategoryRemovesItsExercisesFromEveryRoutine() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val benchEntity = exercises.single { it.name == "Barbell Bench Press" }
            val chestIds = exercises.filter { it.categoryId == benchEntity.categoryId }.map { it.id }.toSet()
            val others = exercises.filter { it.categoryId != benchEntity.categoryId }.take(3).map { it.id }
            routinesWithBench(benchEntity.id, others)
            val before = database.dumpAll()

            database.categoryDao().deleteById(benchEntity.categoryId)
            val after = database.dumpAll()

            val removed = removedRows(before, after)
            assertEquals(3, removed.getValue("routine_exercise").size)
            assertTrue(after.getValue("routine_exercise").none { it[2].toLong() in chestIds })
            assertOnlyRemoved(before, removed, after)
        }

    @Test
    fun deletingARoutineRemovesItsDaysAndTheirExercisesAndNothingElse() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val bench = exercises.single { it.name == "Barbell Bench Press" }.id
            val fixture = routinesWithBench(bench, exercises.filter { it.id != bench }.take(3).map { it.id })
            val before = database.dumpAll()
            val repository = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)

            val shown = repository.getRoutineContents(fixture.push)!!
            assertEquals(RoutineDeletion.Deleted(shown), repository.deleteRoutine(fixture.push, shown))
            val after = database.dumpAll()

            assertEquals(RoutineContents(dayCount = 2, exerciseCount = 5), shown)
            val removed = removedRows(before, after)
            assertEquals(listOf(fixture.push.toString()), removed.getValue("routine").map { it[0] })
            assertEquals(
                setOf(fixture.pushA.toString(), fixture.pushB.toString()),
                removed.getValue("routine_day").map { it[0] }.toSet(),
            )
            assertEquals(shown.exerciseCount, removed.getValue("routine_exercise").size)
            assertTrue(removed.getValue("exercise").isEmpty())
            assertOnlyRemoved(before, removed, after)
            assertEquals(2, database.routineDao().exerciseCountOf(fixture.fullA))
        }

    @Test
    fun deletingADayRemovesItsExercisesAndNothingElse() =
        runTest {
            val exercises = database.exerciseDao().observeAll().first()
            val bench = exercises.single { it.name == "Barbell Bench Press" }.id
            val fixture = routinesWithBench(bench, exercises.filter { it.id != bench }.take(3).map { it.id })
            val before = database.dumpAll()
            val repository = RoomRoutineRepository(database.routineDao(), Dispatchers.IO)

            assertEquals(RoutineDayDeletion.Deleted(3), repository.deleteDay(fixture.pushA, confirmedExerciseCount = 3))
            val after = database.dumpAll()

            val removed = removedRows(before, after)
            assertEquals(listOf(fixture.pushA.toString()), removed.getValue("routine_day").map { it[0] })
            assertEquals(3, removed.getValue("routine_exercise").size)
            assertTrue(removed.getValue("routine").isEmpty())
            assertOnlyRemoved(before, removed, after)
        }

    @Test
    fun deletingAMeasurementDeletesItsEntries() =
        runTest {
            val measurements = database.measurementDao().observeAll().first()
            val weight = measurements.single { it.builtIn == "BODY_WEIGHT" }
            val fat = measurements.single { it.builtIn == "BODY_FAT" }
            database.measurementEntryDao().insert(entry(weight.id))
            val kept = database.measurementEntryDao().insert(entry(fat.id))

            // The app never deletes a measurement; this checks the cascade the schema declares.
            database.useWriterConnection { connection ->
                connection.usePrepared("DELETE FROM measurement WHERE id = ${weight.id}") { it.step() }
            }

            assertTrue(
                database
                    .measurementEntryDao()
                    .observeByMeasurement(weight.id)
                    .first()
                    .isEmpty(),
            )
            assertEquals(
                listOf(kept),
                database
                    .measurementEntryDao()
                    .observeByMeasurement(fat.id)
                    .first()
                    .map { it.id },
            )
        }

    @Test
    fun theAppsConnectionHasForeignKeysSwitchedOn() =
        runTest {
            val enabled =
                database.useWriterConnection { connection ->
                    connection.usePrepared("PRAGMA foreign_keys") {
                        it.step()
                        it.getLong(0)
                    }
                }

            assertEquals(1L, enabled)
        }

    @Test
    fun rowsThatBreakAForeignKeyAreRejected() =
        runTest {
            val chest =
                database
                    .categoryDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Chest" }
            val failures =
                listOf(
                    runCatching { database.exerciseDao().insert(exercise(categoryId = 9_999)) },
                    runCatching { database.workoutSetDao().insert(set(exerciseId = 9_999)) },
                    runCatching { database.measurementEntryDao().insert(entry(measurementId = 9_999)) },
                    runCatching {
                        database.routineDao().insertDay(RoutineDayEntity(routineId = 9_999, name = "A", position = 0))
                    },
                    runCatching {
                        val routine = database.routineDao().insertIfNameFree(routine("Orphans"))
                        val day = database.routineDao().insertDayAtEnd(routine, "A")!!
                        database.routineDao().insertDayExercise(
                            RoutineExerciseEntity(dayId = day, exerciseId = 9_999, position = 0),
                        )
                    },
                ).map { it.exceptionOrNull() }

            failures.forEach { failure ->
                assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("FOREIGN KEY"))
            }
            assertTrue(
                database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
                    .isEmpty(),
            )
            assertTrue(
                database
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .none { it.categoryId == 9_999L },
            )
            assertEquals(chest, database.categoryDao().getById(chest.id))
        }
}
