package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DayNavigationTest {
    private val day = LocalDate.of(2026, 12, 2)

    private fun move(
        from: LocalDate,
        direction: DayDirection,
        skip: Boolean,
        vararg workouts: LocalDate,
    ) = DayNavigation.move(from, direction, skip, workouts.toList())

    @Test
    fun `plain moves go one day, ignoring workouts`() {
        val workouts = arrayOf(day.minusDays(5), day.plusDays(5))

        assertEquals(day.plusDays(1), move(day, DayDirection.FORWARD, false, *workouts))
        assertEquals(day.minusDays(1), move(day, DayDirection.BACKWARD, false, *workouts))
    }

    @Test
    fun `skipping jumps to the nearest workout day in each direction`() {
        val workouts = arrayOf(day.minusDays(9), day.minusDays(3), day.plusDays(4), day.plusDays(2))

        assertEquals(day.plusDays(2), move(day, DayDirection.FORWARD, true, *workouts))
        assertEquals(day.minusDays(3), move(day, DayDirection.BACKWARD, true, *workouts))
    }

    @Test
    fun `the day itself is not a target`() {
        assertEquals(day.plusDays(1), move(day, DayDirection.FORWARD, true, day))
        assertEquals(day.minusDays(1), move(day, DayDirection.BACKWARD, true, day))
    }

    @Test
    fun `a workout on the neighbouring day is that day`() {
        assertEquals(day.plusDays(1), move(day, DayDirection.FORWARD, true, day.plusDays(1), day.plusDays(8)))
        assertEquals(day.minusDays(1), move(day, DayDirection.BACKWARD, true, day.minusDays(1), day.minusDays(8)))
    }

    @Test
    fun `with no workout in that direction skipping moves one day`() {
        assertEquals(day.plusDays(1), move(day, DayDirection.FORWARD, true, day.minusDays(2)))
        assertEquals(day.minusDays(1), move(day, DayDirection.BACKWARD, true, day.plusDays(2)))
        assertEquals(day.plusDays(1), move(day, DayDirection.FORWARD, true))
        assertEquals(day.minusDays(1), move(day, DayDirection.BACKWARD, true))
    }

    @Test
    fun `far apart dates are reached in one step`() {
        val far = LocalDate.of(2031, 3, 9)
        val long = LocalDate.of(2019, 7, 1)

        assertEquals(far, move(day, DayDirection.FORWARD, true, far))
        assertEquals(long, move(day, DayDirection.BACKWARD, true, long))
    }

    @Test
    fun `month and year boundaries are crossed`() {
        assertEquals(LocalDate.of(2027, 1, 1), move(LocalDate.of(2026, 12, 31), DayDirection.FORWARD, false))
        assertEquals(LocalDate.of(2026, 12, 31), move(LocalDate.of(2027, 1, 1), DayDirection.BACKWARD, false))
        assertEquals(LocalDate.of(2024, 2, 29), move(LocalDate.of(2024, 2, 28), DayDirection.FORWARD, false))
        assertEquals(LocalDate.of(2024, 3, 1), move(LocalDate.of(2024, 2, 29), DayDirection.FORWARD, false))
        assertEquals(
            LocalDate.of(2027, 1, 2),
            move(LocalDate.of(2026, 12, 30), DayDirection.FORWARD, true, LocalDate.of(2027, 1, 2)),
        )
        assertEquals(
            LocalDate.of(2025, 12, 31),
            move(LocalDate.of(2026, 1, 3), DayDirection.BACKWARD, true, LocalDate.of(2025, 12, 31)),
        )
    }

    @Test
    fun `nearest workout date is null when there is none that way`() {
        assertNull(DayNavigation.nearestWorkoutDate(day, DayDirection.FORWARD, listOf(day, day.minusDays(1))))
        assertNull(DayNavigation.nearestWorkoutDate(day, DayDirection.BACKWARD, listOf(day, day.plusDays(1))))
    }
}
