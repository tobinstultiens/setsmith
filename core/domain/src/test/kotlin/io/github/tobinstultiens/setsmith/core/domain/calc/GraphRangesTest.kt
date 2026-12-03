package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GraphRangesTest {
    private fun span(
        range: GraphRange,
        today: String,
        custom: DateSpan = DateSpan.Unbounded,
    ) = GraphRanges.span(range, LocalDate.parse(today), custom)

    @Test
    fun `fixed ranges end today and start the same day of the month back`() {
        assertEquals(
            DateSpan(LocalDate.parse("2026-11-15"), LocalDate.parse("2026-12-15")),
            span(GraphRange.ONE_MONTH, "2026-12-15"),
        )
        assertEquals(
            DateSpan(LocalDate.parse("2026-09-15"), LocalDate.parse("2026-12-15")),
            span(GraphRange.THREE_MONTHS, "2026-12-15"),
        )
        assertEquals(
            DateSpan(LocalDate.parse("2026-06-15"), LocalDate.parse("2026-12-15")),
            span(GraphRange.SIX_MONTHS, "2026-12-15"),
        )
        assertEquals(
            DateSpan(LocalDate.parse("2025-12-15"), LocalDate.parse("2026-12-15")),
            span(GraphRange.ONE_YEAR, "2026-12-15"),
        )
    }

    @Test
    fun `a month without the day gives its last day`() {
        assertEquals(LocalDate.parse("2026-02-28"), span(GraphRange.ONE_MONTH, "2026-03-31").start)
        assertEquals(LocalDate.parse("2026-02-28"), span(GraphRange.THREE_MONTHS, "2026-05-31").start)
        assertEquals(LocalDate.parse("2028-02-29"), span(GraphRange.ONE_MONTH, "2028-03-31").start)
        assertEquals(LocalDate.parse("2026-11-30"), span(GraphRange.ONE_MONTH, "2026-12-31").start)
    }

    @Test
    fun `leap day`() {
        assertEquals(LocalDate.parse("2027-02-28"), span(GraphRange.ONE_YEAR, "2028-02-29").start)
        assertEquals(LocalDate.parse("2027-08-29"), span(GraphRange.SIX_MONTHS, "2028-02-29").start)
        assertEquals(LocalDate.parse("2028-02-28"), span(GraphRange.ONE_YEAR, "2029-02-28").start)
    }

    @Test
    fun `year boundaries`() {
        assertEquals(LocalDate.parse("2025-12-01"), span(GraphRange.ONE_MONTH, "2026-01-01").start)
        assertEquals(LocalDate.parse("2025-10-31"), span(GraphRange.THREE_MONTHS, "2026-01-31").start)
    }

    @Test
    fun `all is open and custom is taken as chosen, both edges included`() {
        assertEquals(DateSpan.Unbounded, span(GraphRange.ALL, "2026-12-15"))
        val custom = DateSpan(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-02-28"))
        val chosen = span(GraphRange.CUSTOM, "2026-12-15", custom)
        assertEquals(custom, chosen)
        assertTrue(LocalDate.parse("2026-02-01") in chosen)
        assertTrue(LocalDate.parse("2026-02-28") in chosen)
        assertTrue(LocalDate.parse("2026-03-01") !in chosen)
        assertTrue(LocalDate.parse("2026-01-31") !in chosen)
    }

    @Test
    fun `a custom range with its start after its end holds no date and an open side is open`() {
        val inverted =
            span(
                GraphRange.CUSTOM,
                "2026-12-15",
                DateSpan(LocalDate.parse("2026-03-02"), LocalDate.parse("2026-03-01")),
            )
        assertTrue(inverted.isInverted)
        assertTrue(LocalDate.parse("2026-03-01") !in inverted)
        val openEnd = span(GraphRange.CUSTOM, "2026-12-15", DateSpan(LocalDate.parse("2026-03-02"), null))
        assertTrue(LocalDate.parse("2030-01-01") in openEnd)
    }

    @Test
    fun `a stored range name that is unknown reads as the fallback`() {
        assertEquals(GraphRange.THREE_MONTHS, GraphRange.fromName("THREE_MONTHS", GraphRange.ALL))
        assertEquals(GraphRange.ALL, GraphRange.fromName("TEN_YEARS", GraphRange.ALL))
        assertEquals(GraphRange.ALL, GraphRange.fromName(null, GraphRange.ALL))
    }
}
