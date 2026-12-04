package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.entity.PlateEntity
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPlateRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The plates of the plate calculator and an exercise's bar weight (TLS-03) on the real repositories: on the bundled
 * SQLite driver the app ships ([BundledDriverPlateStorageTest]) and on the framework driver of the in-memory test
 * database ([InMemoryPlateStorageTest]). A new database has both default sets; custom plates are added, changed and
 * deleted under the plate rules; default plates are never deleted; restoring the defaults replaces one unit's plates in
 * one transaction; the bar weight is stored on the exercise, only by its own write, and history deletion leaves plates
 * alone.
 */
abstract class PlateStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var plates: RoomPlateRepository
    private lateinit var exercises: RoomExerciseRepository
    private val red = DefaultPlates.kilograms[1].color
    private val custom = Plate(weight = 7.5, unit = UnitSystem.METRIC, color = red, quantity = 2)

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        plates = RoomPlateRepository(database.plateDao, Dispatchers.IO)
        exercises = RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun stored(): List<Plate> = plates.observePlates().first()

    private suspend fun kilograms(): List<Plate> = stored().filter { it.unit == UnitSystem.METRIC }

    @Test
    fun aNewDatabaseHasBothDefaultSetsHeaviestFirst() =
        runBlocking {
            val all = stored()
            assertEquals(DefaultPlates.all, all.map { it.copy(id = 0) })
            assertEquals(
                listOf(50.0, 25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25, 1.0, 0.5, 0.25),
                all.filter { it.unit == UnitSystem.METRIC }.map { it.weight },
            )
            assertEquals(
                listOf(100.0, 55.0, 45.0, 35.0, 25.0, 10.0, 5.0, 2.5, 1.25, 1.0, 0.5, 0.25),
                all.filter { it.unit == UnitSystem.IMPERIAL }.map { it.weight },
            )
            assertTrue(all.all { it.isDefault && it.isEnabled && it.quantity == 10 })
        }

    @Test
    fun aCustomPlateIsAddedInItsPlaceChangedAndDeleted() =
        runBlocking {
            val id = plates.addPlate(custom.copy(id = 99, isDefault = true, position = 40))!!
            val added = kilograms().single { it.id == id }
            // Stored as custom, in its place between 10 kg and 5 kg, whatever id, flag or position it came with.
            assertEquals(custom.copy(id = id, position = 5), added)
            assertEquals((0..11).toList(), kilograms().map { it.position })

            // A new weight moves it; the unit and the default flag cannot be changed.
            assertTrue(plates.updatePlate(added.copy(weight = 30.0, unit = UnitSystem.IMPERIAL, isDefault = true)))
            val moved = kilograms().single { it.id == id }
            assertEquals(custom.copy(id = id, weight = 30.0, position = 1), moved)
            assertEquals(listOf(50.0, 30.0, 25.0), kilograms().take(3).map { it.weight })

            assertTrue(plates.deletePlate(id))
            assertEquals(DefaultPlates.kilograms.map { it.weight }, kilograms().map { it.weight })
            assertEquals((0..10).toList(), kilograms().map { it.position })
            assertFalse(plates.deletePlate(id))
        }

    @Test
    fun theRulesRefuseAPlateAndNothingIsStored() =
        runBlocking {
            val before = database.plateDao.getAll()
            assertNull(plates.addPlate(custom.copy(weight = 0.0)))
            assertNull(plates.addPlate(custom.copy(weight = -2.5)))
            // 20 kg is a default plate already; 20.001 rounds to it.
            assertNull(plates.addPlate(custom.copy(weight = 20.001)))
            assertNull(plates.addPlate(custom.copy(quantity = -1)))
            assertNull(plates.addPlate(custom.copy(color = 0x12345678)))
            val twenty = kilograms().single { it.weight == 20.0 }
            assertFalse(plates.updatePlate(twenty.copy(weight = 25.0)))
            assertFalse(plates.updatePlate(twenty.copy(quantity = -3)))
            assertFalse(plates.updatePlate(twenty.copy(id = 999)))
            assertEquals(before, database.plateDao.getAll())
            // The same weight in the other unit is another plate.
            assertNotNull(plates.addPlate(custom.copy(weight = 20.0, unit = UnitSystem.IMPERIAL)))
        }

    @Test
    fun aDefaultPlateIsSwitchedOffOrLimitedButNeverDeleted() =
        runBlocking {
            val twenty = kilograms().single { it.weight == 20.0 }
            assertFalse(plates.deletePlate(twenty.id))
            assertTrue(plates.updatePlate(twenty.copy(isEnabled = false, quantity = 0, color = red)))
            assertEquals(
                twenty.copy(isEnabled = false, quantity = 0, color = red),
                kilograms().single { it.id == twenty.id },
            )
        }

    @Test
    fun restoringTheDefaultsReplacesOnlyThatUnitsPlates() =
        runBlocking {
            plates.addPlate(custom)!!
            plates.addPlate(custom.copy(weight = 3.0, unit = UnitSystem.IMPERIAL))!!
            val twenty = kilograms().single { it.weight == 20.0 }
            plates.updatePlate(twenty.copy(isEnabled = false))
            val pounds = stored().filter { it.unit == UnitSystem.IMPERIAL }

            plates.restoreDefaults(UnitSystem.METRIC)

            assertEquals(DefaultPlates.kilograms.map { it.weight }, kilograms().map { it.weight })
            assertEquals(DefaultPlates.platesOf(UnitSystem.METRIC), kilograms().map { it.copy(id = 0) })
            assertEquals(pounds, stored().filter { it.unit == UnitSystem.IMPERIAL })
        }

    @Test
    fun restoringTheDefaultsIsOneTransaction() =
        runBlocking {
            plates.addPlate(custom)!!
            // Readers between the delete and the inserts would see no kilogram plates; none ever does.
            val emissions = mutableListOf<List<Plate>>()
            val reader =
                async(Dispatchers.IO) {
                    repeat(40) { emissions += database.plateDao.getAll().mapNotNull { it.toKilogramWeight() } }
                }
            List(5) { async(Dispatchers.IO) { plates.restoreDefaults(UnitSystem.METRIC) } }.awaitAll()
            reader.await()
            assertTrue(emissions.all { it.size == 11 || it.size == 12 })
            assertEquals(11, kilograms().size)
        }

    private fun PlateEntity.toKilogramWeight(): Plate? =
        takeIf { it.unit == "kg" }?.let {
            Plate(weight = it.weight, unit = UnitSystem.METRIC, color = it.color, quantity = it.quantity)
        }

    @Test
    fun twoAddsOfTheSameWeightAtTheSameTimeStoreOnePlate() =
        runBlocking {
            val ids = List(6) { async(Dispatchers.IO) { plates.addPlate(custom) } }.awaitAll()
            assertEquals(1, ids.count { it != null })
            assertEquals(1, kilograms().count { it.weight == 7.5 })
        }

    @Test
    fun theBarWeightIsStoredOnTheExerciseAndTheEditorKeepsIt() =
        runBlocking {
            val lifts = exercises.observeExercises().first().filter { it.type == ExerciseType.WEIGHT_AND_REPS }
            val bench = lifts[0]
            val squat = lifts[1]
            assertNull(bench.barWeightKg)

            assertTrue(exercises.setBarWeight(bench.id, 15.0))
            assertEquals(15.0, exercises.getExercise(bench.id)!!.barWeightKg!!, 0.0)
            assertNull("only that exercise", exercises.getExercise(squat.id)!!.barWeightKg)

            // An editor save, even one holding another bar weight, keeps the stored one.
            val edited: Exercise = bench.copy(notes = "Pause", barWeightKg = null)
            assertEquals(
                ExerciseUpdateResult.Updated,
                exercises.updateExercise(ExerciseUpdate(edited, exercises.getExercise(bench.id)!!)),
            )
            assertEquals(15.0, exercises.getExercise(bench.id)!!.barWeightKg!!, 0.0)
            assertEquals("Pause", exercises.getExercise(bench.id)!!.notes)

            assertTrue(exercises.setBarWeight(bench.id, null))
            assertNull(exercises.getExercise(bench.id)!!.barWeightKg)
            assertFalse(exercises.setBarWeight(9_999, 20.0))
        }

    @Test
    fun deletingTheWholeHistoryLeavesThePlates() =
        runBlocking {
            plates.addPlate(custom)!!
            val bench = exercises.observeExercises().first().first { it.type == ExerciseType.WEIGHT_AND_REPS }
            exercises.setBarWeight(bench.id, 15.0)
            database.workoutSetDao().insertAtEnd(set(bench.id, weightKg = 100.0, reps = 5))
            val before = database.plateDao.getAll()
            val history = RoomHistoryDeletionRepository(database.workoutSetDao(), Dispatchers.IO)

            val counts = history.observeCounts(HistoryScope.All).first()
            val result = history.deleteIfCountsAre(HistoryScope.All, counts, RecordRule { _, _ -> emptySet() })
            assertEquals(HistoryDeletion.Deleted(counts), result)

            assertEquals(before, database.plateDao.getAll())
            assertEquals(15.0, exercises.getExercise(bench.id)!!.barWeightKg!!, 0.0)
        }
}

/** [PlateStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverPlateStorageTest : PlateStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "plates.db"
    }
}

/** [PlateStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryPlateStorageTest : PlateStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
