package io.github.tobinstultiens.setsmith.core.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.entry
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.measurement
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryEntry
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalDateTime

/** The combined history's query on an in-memory database: order, filters, limit and the previous value. */
@RunWith(AndroidJUnit4::class)
class RoomMeasurementHistoryRepositoryTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var repository: RoomMeasurementHistoryRepository
    private var weight = 0L
    private var fat = 0L
    private var waist = 0L

    private val dec1 = LocalDate.of(2026, 12, 1)
    private val dec2 = LocalDate.of(2026, 12, 2)

    @Before
    fun setUp() =
        runTest {
            database = inMemoryDatabase()
            repository = RoomMeasurementHistoryRepository(database.measurementEntryDao(), Dispatchers.Unconfined)
            val measurements = database.measurementDao()
            // Order: waist first, then weight, then body fat, regardless of the order they were added.
            weight = measurements.insertAtEnd(measurement("Body Weight", position = 1)).id
            fat = measurements.insertAtEnd(measurement("Body Fat", position = 2, unit = "percent")).id
            waist = measurements.insertAtEnd(measurement("Waist", position = 0, isEnabled = false)).id
            measurements.reorder(listOf(waist, weight, fat))
        }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun add(
        measurementId: Long,
        dateTime: LocalDateTime,
        value: Double,
    ) = database.measurementEntryDao().insert(entry(measurementId, dateTime, value))

    private suspend fun history(
        filter: HistoryFilter = HistoryFilter(),
        limit: Int = 100,
    ): List<HistoryEntry> = repository.observeHistory(filter, limit).first()

    private fun List<HistoryEntry>.summary() =
        map {
            val entry = it.entry
            "${entry.dateTime.toLocalDate().dayOfMonth} ${entry.measurementId} ${entry.value} ${it.previousValue}"
        }

    @Test
    fun `entries are grouped newest date first and in the measurements' order within a date`() =
        runTest {
            add(weight, dec1.atTime(7, 0), 81.0)
            add(fat, dec1.atTime(7, 5), 20.0)
            add(weight, dec2.atTime(7, 0), 80.5)
            add(waist, dec2.atTime(7, 10), 90.0)
            add(fat, dec2.atTime(7, 5), 19.5)

            val rows = history()

            // 2 Dec: waist (position 0), weight (1), fat (2); then 1 Dec: weight, fat.
            assertEquals(
                listOf(
                    "2 $waist 90.0 null",
                    "2 $weight 80.5 81.0",
                    "2 $fat 19.5 20.0",
                    "1 $weight 81.0 null",
                    "1 $fat 20.0 null",
                ),
                rows.summary(),
            )
        }

    @Test
    fun `several entries of one measurement on a date are newest first and each knows the one before`() =
        runTest {
            add(weight, dec2.atTime(7, 0), 81.0)
            add(weight, dec2.atTime(21, 0), 80.0)
            add(weight, dec2.atTime(12, 0), 80.5)
            // Added last but dated earlier than all of them.
            add(weight, dec1.atTime(23, 59), 82.0)

            assertEquals(
                listOf(
                    "2 $weight 80.0 80.5",
                    "2 $weight 80.5 81.0",
                    "2 $weight 81.0 82.0",
                    "1 $weight 82.0 null",
                ),
                history().summary(),
            )
        }

    @Test
    fun `two entries at the same time are ordered by when they were added`() =
        runTest {
            add(weight, dec2.atTime(7, 0), 81.0)
            add(weight, dec2.atTime(7, 0), 80.0)

            assertEquals(listOf("2 $weight 80.0 81.0", "2 $weight 81.0 null"), history().summary())
        }

    @Test
    fun `the filter narrows the history to one measurement and its previous value stays its own`() =
        runTest {
            add(weight, dec1.atTime(7, 0), 81.0)
            add(fat, dec1.atTime(7, 0), 20.0)
            add(weight, dec2.atTime(7, 0), 80.5)
            add(fat, dec2.atTime(7, 0), 19.5)

            val rows = history(HistoryFilter(measurementId = fat))

            assertEquals(listOf("2 $fat 19.5 20.0", "1 $fat 20.0 null"), rows.summary())
        }

    @Test
    fun `a single date lists only that day, and the first entry of the day still knows the day before`() =
        runTest {
            add(weight, dec1.atTime(23, 59, 59), 81.0)
            add(weight, dec2.atTime(0, 0, 0), 80.5)
            add(fat, dec2.atTime(23, 59, 59), 19.5)
            add(weight, dec2.plusDays(1).atTime(0, 0, 0), 80.0)

            val rows = history(HistoryFilter(date = dec2))

            assertEquals(listOf("2 $weight 80.5 81.0", "2 $fat 19.5 null"), rows.summary())
            assertEquals(
                listOf("2 $weight 80.5 81.0"),
                history(HistoryFilter(measurementId = weight, date = dec2)).summary(),
            )
        }

    @Test
    fun `the limit takes the first rows of the order and measurements without entries list nothing`() =
        runTest {
            add(weight, dec1.atTime(7, 0), 81.0)
            add(weight, dec2.atTime(7, 0), 80.5)
            add(fat, dec2.atTime(7, 0), 19.5)

            assertEquals(listOf("2 $weight 80.5 81.0", "2 $fat 19.5 null"), history(limit = 2).summary())
            assertEquals(3, history(limit = 3).size)
        }

    @Test
    fun `the measurements with entries are listed, disabled ones too`() =
        runTest {
            add(waist, dec1.atTime(7, 0), 90.0)
            add(weight, dec1.atTime(7, 0), 81.0)

            assertEquals(setOf(waist, weight), repository.observeMeasurementIdsWithEntries().first())
        }
}
