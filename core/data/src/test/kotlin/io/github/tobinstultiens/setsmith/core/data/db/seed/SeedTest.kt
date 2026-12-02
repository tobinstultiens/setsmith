package io.github.tobinstultiens.setsmith.core.data.db.seed

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.fileDatabase
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeedTest {
    private val starterCategories = listOf("Abs", "Back", "Biceps", "Cardio", "Chest", "Legs", "Shoulders", "Triceps")

    @Test
    fun firstLaunchHasTheStarterCategoriesEachWithAColourAndFiveExercises() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories = database.categoryDao().observeAll().first()
                val exercises = database.exerciseDao().observeAll().first()

                assertEquals(starterCategories, categories.map { it.name })
                assertEquals("every category has its own colour", 8, categories.map { it.color }.toSet().size)
                categories.forEach { category ->
                    assertEquals("${category.name} is opaque", 0xFF, category.color ushr 24)
                    val count = exercises.count { it.categoryId == category.id }
                    assertTrue("${category.name} has $count exercises", count >= 5)
                }
                assertEquals("exercise names are unique", exercises.size, exercises.map { it.name }.toSet().size)
            } finally {
                database.close()
            }
        }

    @Test
    fun starterExercisesHaveASensibleType() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categoryNames =
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .associate { it.id to it.name }
                val exercises = database.exerciseDao().observeAll().first()
                val typeOf = exercises.associate { it.name to StorageCodes.exerciseType(it.type) }

                assertEquals(ExerciseType.WEIGHT_AND_REPS, typeOf["Barbell Bench Press"])
                assertEquals(ExerciseType.WEIGHT_AND_REPS, typeOf["Barbell Squat"])
                assertEquals(ExerciseType.DISTANCE_AND_TIME, typeOf["Running"])
                assertEquals(ExerciseType.TIME, typeOf["Plank"])
                assertEquals(ExerciseType.REPS, typeOf["Push-Up"])
                exercises.filter { categoryNames[it.categoryId] == "Cardio" }.forEach {
                    val type = StorageCodes.exerciseType(it.type)
                    assertTrue("${it.name} measures distance or time", type.hasDistance || type.hasTime)
                }
            } finally {
                database.close()
            }
        }

    @Test
    fun theSeedRunsOnceAndDeletedStarterDataStaysDeleted() =
        runTest {
            val name = "seed-once.db"
            val first = fileDatabase(name)
            val abs =
                first
                    .categoryDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Abs" }
            val running =
                first
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .single { it.name == "Running" }
            val exerciseCount =
                first
                    .exerciseDao()
                    .observeAll()
                    .first()
                    .size
            first.categoryDao().deleteById(abs.id)
            first.exerciseDao().deleteById(running.id)
            val remainingExercises = first.exerciseDao().observeAll().first()
            first.close()

            val reopened = fileDatabase(name)
            try {
                val categories = reopened.categoryDao().observeAll().first()
                val exercises = reopened.exerciseDao().observeAll().first()

                assertEquals(starterCategories - "Abs", categories.map { it.name })
                assertFalse(exercises.any { it.name == "Running" })
                assertEquals(remainingExercises, exercises)
                assertTrue(exercises.size < exerciseCount)
            } finally {
                reopened.close()
            }
        }

    @Test
    fun aFailedFirstOpenLeavesNothingBehindAndTheRetrySeedsOnce() =
        runTest {
            val name = "seed-interrupted.db"
            val crashAfterSeed =
                object : RoomDatabase.Callback() {
                    override suspend fun onCreate(connection: SQLiteConnection) = error("process died while creating")
                }
            val interrupted = fileDatabase(name, crashAfterSeed)
            val failure = runCatching { interrupted.categoryDao().observeAll().first() }.exceptionOrNull()
            interrupted.close()
            assertNotNull("the first open fails", failure)

            val retried = fileDatabase(name)
            try {
                val categories = retried.categoryDao().observeAll().first()
                val exercises = retried.exerciseDao().observeAll().first()

                assertEquals(starterCategories, categories.map { it.name })
                assertEquals(StarterData.categories.sumOf { it.exercises.size }, exercises.size)
            } finally {
                retried.close()
            }
        }

    @Test
    fun firstLaunchHasTheBuiltInMeasurementsWithWeightAndFatEnabled() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val measurements = database.measurementDao().observeAll().first()

                assertEquals(
                    StarterMeasurements.measurements.map { MeasurementStorageCodes.of(it.builtIn) },
                    measurements.map { it.builtIn },
                )
                assertEquals(
                    StarterMeasurements.measurements.map {
                        Triple(
                            it.name,
                            MeasurementStorageCodes.of(it.unit),
                            it.isEnabled,
                        )
                    },
                    measurements.map { Triple(it.name, it.unit, it.isEnabled) },
                )
                assertEquals((0..10).toList(), measurements.map { it.position })
                assertEquals(
                    listOf("Body Weight", "Body Fat"),
                    measurements.filter { it.isEnabled }.map { it.name },
                )
                assertEquals(
                    listOf("Neck", "Shoulders", "Chest", "Upper Arm", "Forearm", "Waist", "Hips", "Thigh", "Calf"),
                    measurements.filter { !it.isEnabled }.map { it.name },
                )
                assertTrue(measurements.filter { !it.isEnabled }.all { it.unit == "length" })
                assertEquals("weight", measurements.single { it.name == "Body Weight" }.unit)
                assertEquals("%", measurements.single { it.name == "Body Fat" }.unit)
            } finally {
                database.close()
            }
        }

    @Test
    fun theSeedIsTheStarterDataDefinition() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories = database.categoryDao().observeAll().first()
                val exercises = database.exerciseDao().observeAll().first()

                StarterData.categories.forEach { starter ->
                    val stored = categories.single { it.name == starter.name }
                    assertEquals(starter.color, stored.color)
                    assertEquals(
                        starter.exercises.map { it.name to StorageCodes.of(it.type) }.toSet(),
                        exercises.filter { it.categoryId == stored.id }.map { it.name to it.type }.toSet(),
                    )
                }
            } finally {
                database.close()
            }
        }
}
