package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class MeasurementSeriesTest {
    private val weight = MeasurementUnit.SYSTEM_WEIGHT
    private val firstDay = LocalDate.of(2026, 9, 1)

    private fun entry(
        id: Long,
        date: LocalDate,
        time: LocalTime,
        value: Double,
    ) = MeasurementEntry(id, 1, LocalDateTime.of(date, time), value)

    private fun point(
        date: LocalDate,
        value: Double,
    ) = GraphPoint(date.toEpochDay().toDouble(), value, date)

    @Test
    fun `a day with several entries uses its last entry by time, whatever the order they were added in`() {
        val entries =
            listOf(
                entry(1, firstDay, LocalTime.of(21, 0), 82.0),
                entry(2, firstDay, LocalTime.of(7, 0), 81.0),
                entry(3, firstDay, LocalTime.of(12, 30), 81.5),
            )
        assertEquals(
            listOf(point(firstDay, 82.0)),
            MeasurementSeries.of(entries, DateSpan.Unbounded, weight, METRIC),
        )
    }

    @Test
    fun `two entries at the same time on a day use the one added last`() {
        val entries =
            listOf(
                entry(7, firstDay, LocalTime.of(7, 0), 80.5),
                entry(4, firstDay, LocalTime.of(7, 0), 80.0),
            )
        assertEquals(listOf(point(firstDay, 80.5)), MeasurementSeries.of(entries, DateSpan.Unbounded, weight, METRIC))
    }

    @Test
    fun `one point per day with an entry, in date order, and a gap is no point`() {
        val entries =
            listOf(
                entry(1, firstDay.plusDays(21), LocalTime.of(7, 0), 79.0),
                entry(2, firstDay, LocalTime.of(7, 0), 82.0),
                entry(3, firstDay.plusDays(1), LocalTime.of(7, 0), 81.8),
                entry(4, firstDay.plusDays(1), LocalTime.of(6, 0), 85.0),
            )
        val points = MeasurementSeries.of(entries, DateSpan.Unbounded, weight, METRIC)
        assertEquals(
            listOf(point(firstDay, 82.0), point(firstDay.plusDays(1), 81.8), point(firstDay.plusDays(21), 79.0)),
            points,
        )
        // The x axis is a time axis: three weeks apart is twenty days further than one day apart.
        assertEquals(20.0, points[2].x - points[1].x, 0.0)
    }

    @Test
    fun `only days inside the range count, both ends included, and an inverted range has no point`() {
        val entries =
            (0L until 40L).map { offset ->
                entry(offset + 1, firstDay.plusDays(offset), LocalTime.of(23, 59), 80.0 + offset / 10.0)
            }
        val today = firstDay.plusDays(39)
        val month = GraphRanges.span(GraphRange.ONE_MONTH, today)
        val points = MeasurementSeries.of(entries, month, weight, METRIC)
        // One month before 10 October is 10 September: 31 days, both included.
        assertEquals(LocalDate.of(2026, 9, 10), points.first().date)
        assertEquals(today, points.last().date)
        assertEquals(31, points.size)
        assertEquals(40, MeasurementSeries.of(entries, GraphRanges.span(GraphRange.ALL, today), weight, METRIC).size)
        val custom = DateSpan(firstDay.plusDays(2), firstDay.plusDays(4))
        assertEquals(
            listOf(80.2, 80.3, 80.4),
            MeasurementSeries.of(entries, GraphRanges.span(GraphRange.CUSTOM, today, custom), weight, METRIC).map {
                it.value
            },
        )
        val inverted = DateSpan(firstDay.plusDays(4), firstDay.plusDays(2))
        assertEquals(emptyList<GraphPoint>(), MeasurementSeries.of(entries, inverted, weight, METRIC))
        assertEquals(emptyList<GraphPoint>(), MeasurementSeries.of(emptyList(), DateSpan.Unbounded, weight, METRIC))
    }

    @Test
    fun `values are in the shown unit at the shown precision`() {
        val entries = listOf(entry(1, firstDay, LocalTime.of(7, 0), 82.4))
        assertEquals(181.66, MeasurementSeries.of(entries, DateSpan.Unbounded, weight, IMPERIAL).single().value, 0.0)
        assertEquals(82.4, MeasurementSeries.of(entries, DateSpan.Unbounded, weight, METRIC).single().value, 0.0)
        val waist = listOf(entry(1, firstDay, LocalTime.of(7, 0), 81.28))
        assertEquals(
            32.0,
            MeasurementSeries.of(waist, DateSpan.Unbounded, MeasurementUnit.SYSTEM_LENGTH, IMPERIAL).single().value,
            0.0,
        )
        val custom = listOf(entry(1, firstDay, LocalTime.of(7, 0), 52.456))
        assertEquals(
            52.46,
            MeasurementSeries.of(custom, DateSpan.Unbounded, MeasurementUnit.CUSTOM, IMPERIAL).single().value,
            0.0,
        )
    }

    @Test
    fun `the trend line goes through the daily points`() {
        val entries = (0L until 5L).map { entry(it + 1, firstDay.plusDays(it * 2), LocalTime.NOON, 80.0 - it) }
        val trend = TrendLine.of(MeasurementSeries.of(entries, DateSpan.Unbounded, weight, METRIC))!!
        assertEquals(-0.5, trend.slope, 1e-9)
    }
}
