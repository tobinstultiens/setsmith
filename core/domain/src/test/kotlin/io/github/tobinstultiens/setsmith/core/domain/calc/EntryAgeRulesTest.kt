package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class EntryAgeRulesTest {
    // Today as the entry screen reads it, from the injected Clock.
    private val today = LocalDate.now(fixedClock("2026-12-02T23:59:00Z"))

    private fun ago(days: Long) = EntryAgeRules.of(today.minusDays(days), today)

    @Test
    fun `today and yesterday are named`() {
        assertEquals(EntryAge.Today, ago(0))
        assertEquals(EntryAge.Yesterday, ago(1))
    }

    @Test
    fun `two to thirteen days are counted in days`() {
        assertEquals(EntryAge.Days(2), ago(2))
        assertEquals(EntryAge.Days(13), ago(13))
    }

    @Test
    fun `fourteen to fifty nine days are whole weeks, rounded down`() {
        assertEquals(EntryAge.Weeks(2), ago(14))
        assertEquals(EntryAge.Weeks(2), ago(20))
        assertEquals(EntryAge.Weeks(3), ago(21))
        assertEquals(EntryAge.Weeks(8), ago(59))
    }

    @Test
    fun `sixty days and more are whole calendar months`() {
        // 2026-12-02 minus 60 days is 2026-10-03: two months less a day.
        assertEquals(EntryAge.Months(1), ago(60))
        assertEquals(EntryAge.Months(2), EntryAgeRules.of(LocalDate.of(2026, 10, 2), today))
        assertEquals(EntryAge.Months(14), EntryAgeRules.of(LocalDate.of(2025, 10, 2), today))
    }

    @Test
    fun `a date in the future counts as today`() {
        assertEquals(EntryAge.Today, EntryAgeRules.of(today.plusDays(3), today))
    }
}
