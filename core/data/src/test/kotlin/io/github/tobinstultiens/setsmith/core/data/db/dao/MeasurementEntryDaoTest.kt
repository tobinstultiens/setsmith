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
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class MeasurementEntryDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var dao: MeasurementEntryDao
    private var weight = 0L
    private var waist = 0L

    @Before
    fun setUp() =
        runTest {
            database = inMemoryDatabase()
            dao = database.measurementEntryDao()
            weight = database.measurementDao().insertAtEnd(measurement("Body Weight", unit = "weight")).id
            waist = database.measurementDao().insertAtEnd(measurement("Waist")).id
        }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertedEntryIsReadBackWithAllColumns() =
        runTest {
            val stored = entry(weight, LocalDateTime.of(2026, 1, 15, 23, 59, 30), 81.65, "after breakfast")

            val id = dao.insert(stored)

            assertEquals(stored.copy(id = id), dao.getById(id))
        }

    @Test
    fun dateTimeIsStoredAsFixedWidthText() =
        runTest {
            dao.insert(entry(weight, LocalDateTime.of(2026, 1, 5, 7, 0)))

            val text =
                database.useWriterConnection { connection ->
                    connection.usePrepared("SELECT date_time FROM measurement_entry") {
                        it.step()
                        it.getText(0)
                    }
                }

            assertEquals("2026-01-05T07:00:00", text)
        }

    @Test
    fun historyIsNewestFirstAndOnlyOfItsMeasurement() =
        runTest {
            val older = dao.insert(entry(weight, morning.minusDays(1)))
            val newest = dao.insert(entry(weight, morning.plusHours(12)))
            val sameTimeFirst = dao.insert(entry(weight, morning))
            val sameTimeLast = dao.insert(entry(weight, morning))
            val oldest = dao.insert(entry(weight, morning.minusYears(1)))
            dao.insert(entry(waist, morning.plusDays(1)))

            assertEquals(
                listOf(newest, sameTimeLast, sameTimeFirst, older, oldest),
                dao.observeByMeasurement(weight).first().map { it.id },
            )
        }

    @Test
    fun anEntryCanBeEditedAndDeleted() =
        runTest {
            val id = dao.insert(entry(weight, value = 80.0))
            val edited = entry(weight, morning.minusHours(1), 79.5, "corrected").copy(id = id)

            dao.update(edited)
            assertEquals(edited, dao.getById(id))

            dao.deleteById(id)
            assertNull(dao.getById(id))
            assertTrue(dao.observeByMeasurement(weight).first().isEmpty())
        }

    @Test
    fun resetDeletesAllEntriesOfOneMeasurementOnly() =
        runTest {
            repeat(5) { dao.insert(entry(weight, morning.minusDays(it.toLong()))) }
            val kept = dao.insert(entry(waist))

            dao.deleteAllOf(weight)

            assertTrue(dao.observeByMeasurement(weight).first().isEmpty())
            assertEquals(listOf(kept), dao.observeByMeasurement(waist).first().map { it.id })
            assertEquals(
                2,
                database
                    .measurementDao()
                    .observeAll()
                    .first()
                    .size,
            )
        }

    @Test
    fun anEntryForAMissingMeasurementIsRejected() =
        runTest {
            val failure = runCatching { dao.insert(entry(measurementId = 9_999)) }.exceptionOrNull()

            assertTrue(failure?.message.orEmpty(), failure?.message.orEmpty().contains("FOREIGN KEY"))
        }

    @Test
    fun deletingAMeasurementDeletesItsEntries() =
        runTest {
            dao.insert(entry(weight))
            val kept = dao.insert(entry(waist))

            database.useWriterConnection { connection ->
                connection.usePrepared("DELETE FROM measurement WHERE id = $weight") { it.step() }
            }

            assertTrue(dao.observeByMeasurement(weight).first().isEmpty())
            assertEquals(listOf(kept), dao.observeByMeasurement(waist).first().map { it.id })
        }
}
