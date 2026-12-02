package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.emissionsOf
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.morning
import io.github.tobinstultiens.setsmith.core.data.db.receiveUntil
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RoomMeasurementRepositoryTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: SetsmithDatabase
    private lateinit var repository: RoomMeasurementRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase(seeded = true)
        repository = repository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repository(
        database: SetsmithDatabase,
        dispatcher: kotlinx.coroutines.CoroutineDispatcher = this.dispatcher,
    ) = RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), dispatcher)

    private suspend fun builtIn(builtIn: BuiltInMeasurement): Measurement =
        repository.observeMeasurements().first().single { it.builtIn == builtIn }

    @Test
    fun aNewDatabaseHasTheBuiltInMeasurementsAsTheFakeDescribesThem() =
        runTest(dispatcher) {
            assertEquals(FakeMeasurementRepository.builtInMeasurements(), repository.observeMeasurements().first())
            assertEquals(
                listOf("Body Weight", "Body Fat"),
                repository.observeTrackedMeasurements().first().map { it.measurement.name },
            )
        }

    @Test
    fun addedMeasurementsGoLastAndKeepACustomUnitOnlyForCustom() =
        runTest(dispatcher) {
            val pulse = repository.addMeasurement("Resting pulse", MeasurementUnit.CUSTOM, "bpm")
            val arm = repository.addMeasurement("Flexed arm", MeasurementUnit.INCHES, "ignored")

            val all = repository.observeMeasurements().first()
            assertEquals(listOf(pulse, arm), all.takeLast(2))
            assertEquals(Measurement(pulse.id, "Resting pulse", MeasurementUnit.CUSTOM, "bpm", null, true, 11), pulse)
            assertEquals("", arm.customUnit)
            assertEquals(12, arm.position)
            assertEquals(
                listOf("Body Weight", "Body Fat", "Resting pulse", "Flexed arm"),
                repository.observeTrackedMeasurements().first().map { it.measurement.name },
            )
        }

    @Test
    fun measurementsAddedAtTheSameTimeGetDistinctPositions() =
        runTest(dispatcher) {
            val pool = Executors.newFixedThreadPool(4).asCoroutineDispatcher()
            try {
                val parallel = repository(database, pool)

                (1..20)
                    .map { async(pool) { parallel.addMeasurement("Custom $it", MeasurementUnit.PERCENT) } }
                    .awaitAll()

                assertEquals((0..30).toList(), repository.observeMeasurements().first().map { it.position })
            } finally {
                pool.close()
            }
        }

    @Test
    fun enablingDisablingAndReorderingShowInTheTrackedList() =
        runTest(dispatcher) {
            val weight = builtIn(BuiltInMeasurement.BODY_WEIGHT)
            val fat = builtIn(BuiltInMeasurement.BODY_FAT)
            val waist = builtIn(BuiltInMeasurement.WAIST)
            val tracked = backgroundScope.emissionsOf(repository.observeTrackedMeasurements())
            assertEquals(listOf(weight.id, fat.id), tracked.receive().map { it.measurement.id })

            repository.setMeasurementEnabled(waist.id, true)
            repository.setMeasurementEnabled(fat.id, false)
            assertEquals(
                listOf(weight.id, waist.id),
                tracked
                    .receiveUntil { list -> list.map { it.measurement.id } == listOf(weight.id, waist.id) }
                    .map { it.measurement.id },
            )

            val order = repository.observeMeasurements().first().map { it.id }
            repository.reorderMeasurements(listOf(waist.id) + (order - waist.id))
            val reordered = tracked.receiveUntil { it.first().measurement.id == waist.id }

            assertEquals(listOf(waist.id, weight.id), reordered.map { it.measurement.id })
            assertEquals(order.size, repository.observeMeasurements().first().size)
        }

    @Test
    fun entriesAreSavedEditedAndDeletedAndTheLatestFollows() =
        runTest(dispatcher) {
            val weight = builtIn(BuiltInMeasurement.BODY_WEIGHT).id
            val tracked = backgroundScope.emissionsOf(repository.observeTrackedMeasurements())
            assertNull(tracked.receive().first().latestEntry)

            val yesterday = MeasurementEntry(measurementId = weight, dateTime = morning.minusDays(1), value = 81.0)
            val yesterdayId = repository.saveEntry(yesterday)
            val today = MeasurementEntry(measurementId = weight, dateTime = morning, value = 80.5, comment = "fasted")
            val todayId = repository.saveEntry(today)

            assertEquals(
                today.copy(id = todayId),
                tracked
                    .receiveUntil {
                        it.first().latestEntry?.id == todayId
                    }.first()
                    .latestEntry,
            )
            assertEquals(listOf(todayId, yesterdayId), repository.observeEntries(weight).first().map { it.id })

            // Moving yesterday's entry after today's makes it the latest.
            val moved = yesterday.copy(id = yesterdayId, dateTime = morning.plusHours(1), comment = "evening")
            assertEquals(yesterdayId, repository.saveEntry(moved))
            assertEquals(moved, repository.getEntry(yesterdayId))
            assertEquals(moved, tracked.receiveUntil { it.first().latestEntry?.id == yesterdayId }.first().latestEntry)

            repository.deleteEntry(yesterdayId)
            assertNull(repository.getEntry(yesterdayId))
            assertEquals(
                todayId,
                tracked
                    .receiveUntil { it.first().latestEntry?.id == todayId }
                    .first()
                    .latestEntry
                    ?.id,
            )
        }

    @Test
    fun resetDeletesOnlyThatMeasurementsEntriesAndKeepsTheMeasurement() =
        runTest(dispatcher) {
            val weight = builtIn(BuiltInMeasurement.BODY_WEIGHT)
            val fat = builtIn(BuiltInMeasurement.BODY_FAT)
            repeat(3) {
                repository.saveEntry(
                    MeasurementEntry(
                        measurementId = weight.id,
                        dateTime = morning.minusDays(it.toLong()),
                        value = 80.0,
                    ),
                )
            }
            val fatEntry =
                repository.saveEntry(
                    MeasurementEntry(measurementId = fat.id, dateTime = morning, value = 18.0),
                )

            repository.resetMeasurement(weight.id)

            assertTrue(repository.observeEntries(weight.id).first().isEmpty())
            assertEquals(listOf(fatEntry), repository.observeEntries(fat.id).first().map { it.id })
            assertEquals(weight, builtIn(BuiltInMeasurement.BODY_WEIGHT))
            val tracked = repository.observeTrackedMeasurements().first()
            assertNull(tracked.single { it.measurement.id == weight.id }.latestEntry)
        }
}
