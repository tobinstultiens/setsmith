package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.useWriterConnection
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.entry
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.measurement
import io.github.tobinstultiens.setsmith.core.data.db.morning
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MeasurementDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var dao: MeasurementDao
    private lateinit var entries: MeasurementEntryDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        dao = database.measurementDao()
        entries = database.measurementEntryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertedMeasurementIsReadBackWithAllColumns() =
        runTest {
            val stored =
                measurement("Resting pulse", position = 3, unit = "custom", isEnabled = false)
                    .copy(customUnit = "bpm")

            val id = dao.insert(stored)

            assertEquals(stored.copy(id = id), dao.getById(id))
        }

    @Test
    fun columnsOmittedFromAnInsertGetTheirDefaults() =
        runTest {
            database.useWriterConnection { connection ->
                connection.usePrepared(
                    "INSERT INTO measurement (name, unit, position) VALUES ('Neck', 'length', 0)",
                ) { it.step() }
            }

            val stored = dao.observeAll().first().single()

            assertEquals("", stored.customUnit)
            assertNull(stored.builtIn)
            assertEquals(true, stored.isEnabled)
        }

    @Test
    fun measurementsAreInTheirPositionOrder() =
        runTest {
            val third = dao.insert(measurement("Hips", position = 2))
            val first = dao.insert(measurement("Neck", position = 0))
            val second = dao.insert(measurement("Chest", position = 1))

            assertEquals(listOf(first, second, third), dao.observeAll().first().map { it.id })
        }

    @Test
    fun insertAtEndPlacesEachNewMeasurementLast() =
        runTest {
            val first = dao.insertAtEnd(measurement("Neck", position = 42))
            val second = dao.insertAtEnd(measurement("Chest", position = 42))
            dao.reorder(listOf(second.id, first.id))
            val third = dao.insertAtEnd(measurement("Hips"))

            assertEquals(listOf(0, 1, 2), listOf(first.position, second.position, third.position))
            assertEquals(listOf(second.id, first.id, third.id), dao.observeAll().first().map { it.id })
        }

    @Test
    fun reorderGivesEachListedMeasurementItsIndex() =
        runTest {
            val neck = dao.insertAtEnd(measurement("Neck")).id
            val chest = dao.insertAtEnd(measurement("Chest")).id
            val hips = dao.insertAtEnd(measurement("Hips")).id

            dao.reorder(listOf(hips, neck, chest))

            assertEquals(listOf(hips, neck, chest), dao.observeAll().first().map { it.id })
            assertEquals(listOf(0, 1, 2), dao.observeAll().first().map { it.position })
        }

    @Test
    fun disabledMeasurementsAreNotTrackedButKeepTheirEntries() =
        runTest {
            val weight = dao.insertAtEnd(measurement("Body Weight")).id
            val waist = dao.insertAtEnd(measurement("Waist")).id
            entries.insert(entry(waist, value = 82.0))

            dao.setEnabled(waist, false)

            assertEquals(listOf(weight), dao.observeEnabledWithLatest().first().map { it.measurement.id })
            assertEquals(1, entries.observeByMeasurement(waist).first().size)

            dao.setEnabled(waist, true)

            assertEquals(listOf(weight, waist), dao.observeEnabledWithLatest().first().map { it.measurement.id })
        }

    @Test
    fun trackedMeasurementsCarryTheirOwnLatestEntry() =
        runTest {
            val weight = dao.insertAtEnd(measurement("Body Weight")).id
            val waist = dao.insertAtEnd(measurement("Waist")).id
            val neck = dao.insertAtEnd(measurement("Neck")).id
            entries.insert(entry(weight, morning.minusDays(1), 81.0))
            val latestWeight = entries.insert(entry(weight, morning, 80.5, "after run"))
            entries.insert(entry(weight, morning.minusDays(7), 82.0))
            // Two entries at the same time: the one added last is the latest.
            entries.insert(entry(waist, morning, 90.0))
            val latestWaist = entries.insert(entry(waist, morning, 89.0))

            val tracked = dao.observeEnabledWithLatest().first().associateBy { it.measurement.id }

            assertEquals(entry(weight, morning, 80.5, "after run").copy(id = latestWeight), tracked[weight]?.latest)
            assertEquals(latestWaist, tracked[waist]?.latest?.id)
            assertNull(tracked[neck]?.latest)
            assertEquals(listOf(weight, waist, neck), tracked.keys.toList())
        }

    @Test
    fun aBuiltInMeasurementCannotExistTwice() =
        runTest {
            dao.insert(measurement("Body Weight", builtIn = "BODY_WEIGHT"))
            dao.insert(measurement("Custom one"))
            dao.insert(measurement("Custom two"))

            val failure =
                runCatching {
                    dao.insert(
                        measurement("Weight again", builtIn = "BODY_WEIGHT"),
                    )
                }.exceptionOrNull()

            assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("UNIQUE"))
            assertEquals(3, dao.observeAll().first().size)
        }
}
