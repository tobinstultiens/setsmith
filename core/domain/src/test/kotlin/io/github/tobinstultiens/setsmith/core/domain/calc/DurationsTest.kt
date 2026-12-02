package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationsTest {
    @Test
    fun `hours, minutes and seconds are stored as seconds`() {
        assertEquals(1500, Durations.toSeconds(0, 25, 0))
        assertEquals(3723, Durations.toSeconds(1, 2, 3))
        assertEquals(0, Durations.toSeconds(0, 0, 0))
    }

    @Test
    fun `minutes and seconds above 59 are carried over`() {
        assertEquals(Durations.toSeconds(1, 30, 0), Durations.toSeconds(0, 90, 0))
        assertEquals(Durations.toSeconds(0, 1, 15), Durations.toSeconds(0, 0, 75))
        assertEquals(DurationParts(2, 0, 0), Durations.split(Durations.toSeconds(0, 119, 60)))
    }

    @Test
    fun `split is the inverse of toSeconds for normal times`() {
        for (total in listOf(0L, 1L, 59L, 60L, 61L, 1500L, 3599L, 3600L, 3723L, 86_399L, 359_999L)) {
            val parts = Durations.split(total)
            assertEquals(total, Durations.toSeconds(parts.hours, parts.minutes.toLong(), parts.seconds.toLong()))
        }
        assertEquals(DurationParts(1, 2, 3), Durations.split(3723))
    }

    @Test
    fun `nothing is below zero and the total is limited`() {
        assertEquals(0, Durations.toSeconds(-1, -5, -9))
        assertEquals(DurationParts(0, 0, 0), Durations.split(-30))
        assertEquals(Durations.MAX_SECONDS, Durations.toSeconds(5000, 0, 0))
        assertEquals(DurationParts(999, 59, 59), Durations.split(Durations.MAX_SECONDS))
    }
}
