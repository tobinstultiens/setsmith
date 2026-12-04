package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The goals of body tracker measurements (BDY-02) on the real repository: on the bundled SQLite driver the app ships
 * ([BundledDriverMeasurementGoalStorageTest]) and on the framework driver of the in-memory test database
 * ([InMemoryMeasurementGoalStorageTest]). A new database's measurements have no goal; a goal is set, changed and
 * cleared on one measurement only, with exactly the columns the kind needs; a goal that is not valid or a measurement
 * that does not exist stores nothing; entries and the order of the measurements are left alone.
 */
abstract class MeasurementGoalStorageTest {
    internal lateinit var database: SetsmithDatabase
    private lateinit var repository: RoomMeasurementRepository

    internal abstract fun openDatabase(): SetsmithDatabase

    internal abstract fun deleteDatabase()

    @Before
    fun setUp() {
        deleteDatabase()
        database = openDatabase()
        repository =
            RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), Dispatchers.IO)
    }

    @After
    fun tearDown() {
        database.close()
        deleteDatabase()
    }

    private suspend fun goals(): Map<String, MeasurementGoal> =
        repository.observeMeasurements().first().associate { it.name to it.goal }

    private suspend fun id(builtIn: BuiltInMeasurement): Long =
        repository
            .observeMeasurements()
            .first()
            .single { it.builtIn == builtIn }
            .id

    /** The stored goal columns of every measurement, by id, as text. */
    private suspend fun goalColumns(): List<List<String>> =
        database.useReaderConnection { connection ->
            connection.usePrepared("SELECT id, goal_kind, goal_value FROM measurement ORDER BY id") { statement ->
                buildList {
                    while (statement.step()) {
                        val value = if (statement.isNull(2)) "null" else statement.getDouble(2).toString()
                        add(listOf(statement.getLong(0).toString(), statement.getText(1), value))
                    }
                }
            }
        }

    @Test
    fun aNewDatabaseHasNoGoals() =
        runBlocking {
            assertTrue(goals().values.all { it == MeasurementGoal.None })
            assertEquals(setOf(listOf("none", "null")), goalColumns().map { it.drop(1) }.toSet())
        }

    @Test
    fun aGoalIsSetChangedAndClearedOnOneMeasurementOnly() =
        runBlocking {
            val weight = id(BuiltInMeasurement.BODY_WEIGHT)
            val fat = id(BuiltInMeasurement.BODY_FAT)
            assertTrue(repository.setGoal(weight, MeasurementGoal.Increase))
            assertEquals(MeasurementGoal.Increase, goals().getValue("Body Weight"))
            assertEquals(MeasurementGoal.None, goals().getValue("Body Fat"))

            assertTrue(repository.setGoal(weight, MeasurementGoal.Decrease))
            assertEquals(MeasurementGoal.Decrease, goals().getValue("Body Weight"))

            // A specific value in pounds' kilograms is stored to the last digit.
            assertTrue(repository.setGoal(weight, MeasurementGoal.SpecificValue(74.84274105)))
            assertEquals(MeasurementGoal.SpecificValue(74.84274105), goals().getValue("Body Weight"))
            assertEquals(listOf(weight.toString(), "value", "74.84274105"), goalColumns().single { it[0] == "$weight" })

            // Back to a direction: the value goes with the kind.
            assertTrue(repository.setGoal(weight, MeasurementGoal.Increase))
            assertEquals(listOf(weight.toString(), "increase", "null"), goalColumns().single { it[0] == "$weight" })

            assertTrue(repository.setGoal(fat, MeasurementGoal.SpecificValue(15.0)))
            assertTrue(repository.setGoal(weight, MeasurementGoal.None))
            assertEquals(MeasurementGoal.None, goals().getValue("Body Weight"))
            assertEquals(MeasurementGoal.SpecificValue(15.0), goals().getValue("Body Fat"))
            assertEquals(listOf(weight.toString(), "none", "null"), goalColumns().single { it[0] == "$weight" })
        }

    @Test
    fun aGoalThatIsNotValidOrOfNoMeasurementStoresNothing() =
        runBlocking {
            val weight = id(BuiltInMeasurement.BODY_WEIGHT)
            assertTrue(repository.setGoal(weight, MeasurementGoal.Decrease))
            val before = goalColumns()

            assertFalse(repository.setGoal(weight, MeasurementGoal.SpecificValue(0.0)))
            assertFalse(repository.setGoal(weight, MeasurementGoal.SpecificValue(-80.0)))
            assertFalse(repository.setGoal(weight, MeasurementGoal.SpecificValue(Double.NaN)))
            assertFalse(repository.setGoal(weight, MeasurementGoal.SpecificValue(Double.POSITIVE_INFINITY)))
            assertFalse(repository.setGoal(999, MeasurementGoal.Increase))
            assertEquals(before, goalColumns())
        }

    @Test
    fun aGoalLeavesEntriesOrderAndTheRestOfTheMeasurementAlone() =
        runBlocking {
            val arm = repository.addMeasurement("Flexed arm", MeasurementUnit.INCHES)
            repository.saveEntry(MeasurementEntry(measurementId = arm.id, dateTime = morning, value = 38.1))
            val before = repository.observeMeasurements().first()
            val entries = repository.observeEntries(arm.id).first()

            assertTrue(repository.setGoal(arm.id, MeasurementGoal.SpecificValue(40.64)))

            val after = repository.observeMeasurements().first()
            assertEquals(
                before.map { it.copy(goal = MeasurementGoal.None) },
                after.map { it.copy(goal = MeasurementGoal.None) },
            )
            assertEquals(MeasurementGoal.SpecificValue(40.64), after.single { it.id == arm.id }.goal)
            assertEquals(entries, repository.observeEntries(arm.id).first())
            // Switching the measurement off and back on and moving it keep its goal.
            repository.setMeasurementEnabled(arm.id, false)
            repository.reorderMeasurements(after.map { it.id }.reversed())
            repository.setMeasurementEnabled(arm.id, true)
            assertEquals(MeasurementGoal.SpecificValue(40.64), goals().getValue("Flexed arm"))
            assertEquals(
                MeasurementGoal.SpecificValue(40.64),
                repository
                    .observeTrackedMeasurements()
                    .first()
                    .single { it.measurement.id == arm.id }
                    .measurement.goal,
            )
        }

    @Test
    fun goalsSetAtTheSameTimeOnDifferentMeasurementsAreAllStored() =
        runBlocking {
            val ids = repository.observeMeasurements().first().map { it.id }
            ids
                .mapIndexed { index, id ->
                    async(Dispatchers.IO) { repository.setGoal(id, MeasurementGoal.SpecificValue(index + 1.0)) }
                }.awaitAll()
                .forEach { assertTrue(it) }
            assertEquals(
                ids.indices.map { MeasurementGoal.SpecificValue(it + 1.0) },
                repository.observeMeasurements().first().map { it.goal },
            )
        }
}

/** [MeasurementGoalStorageTest] on a database file opened with the bundled SQLite driver, as the app opens it. */
@RunWith(AndroidJUnit4::class)
class BundledDriverMeasurementGoalStorageTest : MeasurementGoalStorageTest() {
    override fun openDatabase(): SetsmithDatabase =
        Room
            .databaseBuilder(context, SetsmithDatabase::class.java, FILE)
            .applySetsmithConfiguration(BundledSQLiteDriver())
            .build()

    override fun deleteDatabase() {
        context.deleteDatabase(FILE)
    }

    private companion object {
        const val FILE = "measurement-goals.db"
    }
}

/** [MeasurementGoalStorageTest] on the in-memory test database (framework driver), seeded like the app's. */
@RunWith(AndroidJUnit4::class)
class InMemoryMeasurementGoalStorageTest : MeasurementGoalStorageTest() {
    override fun openDatabase(): SetsmithDatabase = inMemoryDatabase(seeded = true)

    override fun deleteDatabase() = Unit
}
