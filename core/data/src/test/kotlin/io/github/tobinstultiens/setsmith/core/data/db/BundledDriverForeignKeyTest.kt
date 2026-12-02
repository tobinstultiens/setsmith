package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterData
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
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
