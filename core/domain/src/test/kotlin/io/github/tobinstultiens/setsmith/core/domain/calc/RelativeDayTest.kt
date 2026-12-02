package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RelativeDayTest {
    private val today = LocalDate.of(2026, 12, 31)

    @Test
    fun `dates around today are named, across a year boundary too`() {
        assertEquals(RelativeDay.TODAY, RelativeDay.of(today, today))
        assertEquals(RelativeDay.YESTERDAY, RelativeDay.of(LocalDate.of(2026, 12, 30), today))
        assertEquals(RelativeDay.TOMORROW, RelativeDay.of(LocalDate.of(2027, 1, 1), today))
    }

    @Test
    fun `other dates are not named`() {
        assertEquals(RelativeDay.OTHER, RelativeDay.of(LocalDate.of(2026, 12, 28), today))
        assertEquals(RelativeDay.OTHER, RelativeDay.of(LocalDate.of(2027, 1, 2), today))
    }
}
