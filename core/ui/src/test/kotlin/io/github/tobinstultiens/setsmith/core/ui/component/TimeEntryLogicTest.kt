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
}
