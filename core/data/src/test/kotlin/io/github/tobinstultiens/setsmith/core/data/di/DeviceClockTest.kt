package io.github.tobinstultiens.setsmith.core.data.di

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/** The injected clock follows the device's time zone while the app runs (LOG-10: a timer started after travelling). */
class DeviceClockTest {
    private val original = TimeZone.getDefault()

    @After
    fun restore() {
        TimeZone.setDefault(original)
    }

    @Test
    fun `the zone is the device's zone at the moment it is asked`() {
        val clock = DeviceClock
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Amsterdam"))
        assertEquals(ZoneId.of("Europe/Amsterdam"), clock.zone)

        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        assertEquals(ZoneId.of("America/New_York"), clock.zone)
        val point = TimePoint.now(clock)
        assertEquals(ZoneId.of("America/New_York").rules.getOffset(point.instant), point.offset)
    }

    @Test
    fun `the instant is the system's`() {
        val before = Instant.now()
        val now = DeviceClock.instant()

        assertTrue(Duration.between(before, now).abs() < Duration.ofSeconds(5))
        assertEquals(ZoneOffset.UTC, DeviceClock.withZone(ZoneOffset.UTC).zone)
    }
}
