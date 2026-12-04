package io.github.tobinstultiens.setsmith.core.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeEntryLogicTest {
    @Test
    fun `sanitize keeps digits, limits their number and drops leading zeros`() {
        assertEquals("12", TimeEntryLogic.sanitize("a1-2.", 3))
        assertEquals("123", TimeEntryLogic.sanitize("12345", 3))
        assertEquals("7", TimeEntryLogic.sanitize("007", 3))
        assertEquals("0", TimeEntryLogic.sanitize("00", 2))
        assertEquals("", TimeEntryLogic.sanitize("abc", 2))
    }

    @Test
    fun `an empty field is zero and the total carries minutes and seconds over`() {
        assertEquals(0L, TimeEntryLogic.parse(""))
        assertEquals(1500L, TimeEntryLogic.totalSeconds("", "25", ""))
        assertEquals(3723L, TimeEntryLogic.totalSeconds("1", "2", "3"))
        assertEquals(5400L, TimeEntryLogic.totalSeconds("0", "90", "0"))
        assertEquals(75L, TimeEntryLogic.totalSeconds("0", "0", "75"))
    }

    @Test
    fun `all fields empty is blank, one field typed makes the empty ones zero`() {
        assertEquals(null, TimeEntryLogic.totalSecondsOrBlank("", "", ""))
        assertEquals(null, TimeEntryLogic.totalSecondsOrBlank("5", "", "", withHours = false))
        assertEquals(0L, TimeEntryLogic.totalSecondsOrBlank("", "0", ""))
        assertEquals(3600L, TimeEntryLogic.totalSecondsOrBlank("1", "", ""))
        assertEquals(90L, TimeEntryLogic.totalSecondsOrBlank("", "", "90", withHours = false))
    }

    @Test
    fun `carrying is needed from 60 minutes or seconds`() {
        assertFalse(TimeEntryLogic.needsCarry("59", "59"))
        assertTrue(TimeEntryLogic.needsCarry("60", "0"))
        assertTrue(TimeEntryLogic.needsCarry("0", "99"))
    }

    @Test
    fun `without hours only seconds carry, into the minutes`() {
        assertFalse(TimeEntryLogic.needsCarry("90", "59", withHours = false))
        assertTrue(TimeEntryLogic.needsCarry("5", "75", withHours = false))
        assertEquals(Triple("", "90", "30"), TimeEntryLogic.fieldTexts(5430, withHours = false))
        assertEquals(Triple("1", "30", "30"), TimeEntryLogic.fieldTexts(5430))
        assertEquals(Triple("", "0", "0"), TimeEntryLogic.fieldTexts(0, withHours = false))
    }

    @Test
    fun `without hours the entry stops at 99 minutes 59 seconds`() {
        assertEquals(5999L, TimeEntryLogic.MAX_WITHOUT_HOURS)
        // Typed: 99 minutes and 60 or 99 seconds would carry to 100 minutes, more than two digits.
        assertEquals(5999L, TimeEntryLogic.totalSeconds("", "99", "60", withHours = false))
        assertEquals(5999L, TimeEntryLogic.totalSeconds("", "99", "99", withHours = false))
        assertEquals(5998L, TimeEntryLogic.totalSeconds("", "99", "58", withHours = false))
        assertEquals(5940L, TimeEntryLogic.totalSeconds("", "98", "60", withHours = false))
        // A hidden hours field never counts.
        assertEquals(90L, TimeEntryLogic.totalSeconds("7", "1", "30", withHours = false))
        // Shown: a total above it, as from outside, fits the two-digit field.
        assertEquals(Triple("", "99", "59"), TimeEntryLogic.fieldTexts(6000, withHours = false))
        assertEquals(Triple("", "99", "59"), TimeEntryLogic.fieldTexts(36_000, withHours = false))
        assertEquals(Triple("", "99", "59"), TimeEntryLogic.fieldTexts(5999, withHours = false))
        // With hours nothing changes: 99 minutes and 60 seconds are 1:40:00.
        assertEquals(6000L, TimeEntryLogic.totalSeconds("", "99", "60"))
        assertEquals(Triple("1", "40", "0"), TimeEntryLogic.fieldTexts(6000))
    }
}
