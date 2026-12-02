package io.github.tobinstultiens.setsmith.core.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CurrentDateTest {
    @Test
    fun `returns the date of the injected clock`() {
        val currentDate = CurrentDate(fixedClock("2026-03-09T23:30:00Z"))

        assertEquals(LocalDate.of(2026, 3, 9), currentDate())
    }
}
