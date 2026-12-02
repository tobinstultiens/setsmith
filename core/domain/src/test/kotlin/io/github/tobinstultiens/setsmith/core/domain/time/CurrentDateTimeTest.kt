package io.github.tobinstultiens.setsmith.core.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class CurrentDateTimeTest {
    @Test
    fun `returns the date and time of the injected clock to the minute`() {
        val currentDateTime = CurrentDateTime(fixedClock("2026-03-09T23:30:42.123Z"))

        assertEquals(LocalDateTime.of(2026, 3, 9, 23, 30), currentDateTime())
    }
}
