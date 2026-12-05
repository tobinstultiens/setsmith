package io.github.tobinstultiens.setsmith.core.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** GAP-07: what "Phone default" means for a locale and for the system's first-day-of-week preference. */
@RunWith(AndroidJUnit4::class)
class AndroidDeviceWeekStartTest {
    private fun firstDay(tag: String) = AndroidDeviceWeekStart.firstDayOf(Locale.forLanguageTag(tag))

    @Test
    fun `a Sunday-first region starts the week on Sunday`() {
        assertEquals(WeekStart.SUNDAY, firstDay("en-US"))
    }

    @Test
    fun `a Monday-first region starts the week on Monday`() {
        assertEquals(WeekStart.MONDAY, firstDay("nl-NL"))
    }

    @Test
    fun `a Saturday-first region starts the week on Saturday`() {
        assertEquals(WeekStart.SATURDAY, firstDay("ar-EG"))
        assertEquals(WeekStart.SATURDAY, firstDay("fa-IR"))
    }

    @Test
    fun `the system's first-day preference wins over the region`() {
        assertEquals(WeekStart.WEDNESDAY, firstDay("en-US-u-fw-wed"))
        assertEquals(WeekStart.SUNDAY, firstDay("nl-NL-u-fw-sun"))
        assertEquals(WeekStart.MONDAY, firstDay("ar-EG-u-fw-mon"))
    }
}
