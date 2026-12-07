package io.github.tobinstultiens.setsmith.core.data.db.seed

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.EquipmentCodes
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.fileDatabase
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.fixture.StarterLibrary
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class SeedTest {
    /** The categories of a new installation, alphabetically (as `observeAll` lists them). */
    private val starterCategories =
        listOf("Abs", "Back", "Biceps", "Cardio", "Chest", "Forearms", "Glutes", "Legs", "Shoulders", "Triceps")

    @Test
    fun firstLaunchHasTheStarterCategoriesEachWithAColourAndFiveExercises() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories = database.categoryDao().observeAll().first()
                val exercises = database.exerciseDao().observeAll().first()

                assertEquals(starterCategories, categories.map { it.name })
                assertEquals("every category has its own colour", 10, categories.map { it.color }.toSet().size)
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
                // Burpee is the one Cardio exercise counted in reps: LIB-01's list gives it that type.
                val cardio = exercises.filter { categoryNames[it.categoryId] == "Cardio" }
                assertEquals(ExerciseType.REPS, typeOf["Burpee"])
                cardio.filter { it.name != "Burpee" }.forEach {
                    val type = StorageCodes.exerciseType(it.type)
                    assertTrue("${it.name} measures distance or time", type.hasDistance || type.hasTime)
                }
                assertEquals(13, cardio.size)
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

    /** LIB-01: the first edition's 46 and the 122 of the issue's list, per category. */
    @Test
    fun theLibraryHasTheListedNumberOfExercisesInEachOfTheTenCategories() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val names =
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .associate { it.id to it.name }
                val perCategory =
                    database
                        .exerciseDao()
                        .observeAll()
                        .first()
                        .groupingBy { names.getValue(it.categoryId) }
                        .eachCount()
                assertEquals(
                    mapOf(
                        "Abs" to 20,
                        "Back" to 23,
                        "Biceps" to 15,
                        "Cardio" to 13,
                        "Chest" to 21,
                        "Forearms" to 7,
                        "Glutes" to 8,
                        "Legs" to 29,
                        "Shoulders" to 18,
                        "Triceps" to 14,
                    ),
                    perCategory,
                )
                assertEquals(168, perCategory.values.sum())
                val exercises = StarterData.categories.flatMap { it.exercises }
                assertEquals(46, exercises.count { it.addedIn == StarterData.FIRST_EDITION })
                assertEquals(122, exercises.count { it.addedIn == StarterData.LIB_01_EDITION })
                assertEquals(listOf(StarterData.FIRST_EDITION, StarterData.LIB_01_EDITION), StarterData.editions)
                // The new categories hold only exercises of LIB-01.
                StarterData.categories
                    .filter { it.name in listOf("Forearms", "Glutes") }
                    .forEach { category ->
                        assertTrue(category.exercises.all { it.addedIn == StarterData.LIB_01_EDITION })
                    }
            } finally {
                database.close()
            }
        }

    @Test
    fun noTwoStarterExercisesOrCategoriesShareANameIgnoringCaseAndSpaces() {
        val exercises = StarterData.categories.flatMap { it.exercises }.map { it.name }
        val categories = StarterData.categories.map { it.name }
        for (names in listOf(exercises, categories)) {
            names.forEach { assertEquals("'$it' is stored trimmed", it.trim(), it) }
            val duplicates = names.groupBy { it.trim().lowercase(Locale.ROOT) }.filterValues { it.size > 1 }
            assertEquals(emptyMap<String, List<String>>(), duplicates)
        }
    }

    @Test
    fun everyStoredTypeIsAKnownTypeAndTheListsBracketedTypesAreKept() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val typeOf =
                    database.exerciseDao().observeAll().first().associate {
                        it.name to
                            StorageCodes.exerciseType(it.type)
                    }
                assertTrue(typeOf.values.all { it in ExerciseType.entries })
                // The types the issue names in brackets; everything else is weight and reps.
                val named =
                    mapOf(
                        "Side Plank" to ExerciseType.TIME,
                        "Chin-Up" to ExerciseType.REPS,
                        "Treadmill Run" to ExerciseType.DISTANCE_AND_TIME,
                        "Stair Climber" to ExerciseType.TIME,
                        "Burpee" to ExerciseType.REPS,
                        "Chest Dip" to ExerciseType.REPS,
                        "Farmer's Walk" to ExerciseType.WEIGHT_AND_DISTANCE,
                        "Plate Pinch" to ExerciseType.WEIGHT_AND_TIME,
                        "Dead Hang" to ExerciseType.TIME,
                        "Single-Leg Glute Bridge" to ExerciseType.REPS,
                        "Wall Sit" to ExerciseType.TIME,
                        "Handstand Push-Up" to ExerciseType.REPS,
                        "Diamond Push-Up" to ExerciseType.REPS,
                        "Dumbbell Bench Press" to ExerciseType.WEIGHT_AND_REPS,
                        "Kettlebell Swing" to ExerciseType.WEIGHT_AND_REPS,
                    )
                named.forEach { (name, type) -> assertEquals(name, type, typeOf[name]) }
            } finally {
                database.close()
            }
        }

    @Test
    fun everyStarterExerciseHasTheDefaultsOfANewExercise() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val extras =
                    database.exerciseDao().observeAll().first().map {
                        listOf(
                            it.notes,
                            it.weightUnit,
                            it.link,
                            it.weightIncrementKg,
                            it.restSeconds,
                            it.defaultGraph,
                            it.isFavourite,
                            it.barWeightKg,
                        )
                    }
                assertEquals(setOf(listOf("", "app", "", null, null, null, false, null)), extras.toSet())
            } finally {
                database.close()
            }
        }

    /**
     * The manual order of a new installation is the list order: the first eight alphabetically, then Forearms and
     * Glutes (where the migration puts them on an untouched installation). Every colour is from the palette, and the
     * two new categories have colours no other starter category has.
     */
    @Test
    fun theCategoriesAreInListOrderWithPaletteColoursOfTheirOwn() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories =
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .sortedBy { it.position }
                assertEquals(StarterData.categories.map { it.name }, categories.map { it.name })
                assertEquals((0..9).toList(), categories.map { it.position })
                assertTrue(categories.all { it.color in CategoryRules.palette })
                assertEquals(categories.size, categories.map { it.color }.toSet().size)
                assertEquals(0xFF546E7A.toInt(), categories.single { it.name == "Forearms" }.color)
                assertEquals(0xFFD81B60.toInt(), categories.single { it.name == "Glutes" }.color)
            } finally {
                database.close()
            }
        }

    /**
     * Other modules test against `StarterLibrary` (they cannot read the seed); it has to be exactly what the seed
     * stores: the same categories with the same colours in the same manual order, the same exercises with the same
     * types and equipment in each.
     */
    @Test
    fun theSharedStarterLibraryFixtureIsTheSeed() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories =
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .sortedBy { it.position }
                val exercises = database.exerciseDao().observeAll().first()
                assertEquals(
                    StarterLibrary.categories().map { Triple(it.name, it.color, it.position) },
                    categories.map { Triple(it.name, it.color, it.position) },
                )
                StarterLibrary.library.forEach { expected ->
                    val stored = categories.single { it.name == expected.name }
                    assertEquals(
                        expected.name,
                        expected.exercises
                            .map { (name, type, equipment) ->
                                Triple(name, StorageCodes.of(type), EquipmentCodes.encode(equipment))
                            }.sortedBy { it.first },
                        exercises
                            .filter {
                                it.categoryId == stored.id
                            }.map { Triple(it.name, it.type, it.equipment) }
                            .sortedBy { it.first },
                    )
                }
                assertEquals(StarterLibrary.exercises().size, exercises.size)
            } finally {
                database.close()
            }
        }
}
