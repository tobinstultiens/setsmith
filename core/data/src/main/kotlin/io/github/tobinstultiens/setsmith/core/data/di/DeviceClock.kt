package io.github.tobinstultiens.setsmith.core.data.di

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The system clock in the time zone the device has now. `Clock.systemDefaultZone()` keeps the zone it was created
 * with, so a ViewModel or service holding one would keep the old zone after the user travels; this one asks every
 * time (Android updates the default zone of a running process when the device's zone changes). Today's date and the
 * offset stored with a workout time (LOG-10) follow the device that way.
 */
internal object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = Clock.system(zone)

    override fun instant(): Instant = Instant.now()

    override fun millis(): Long = System.currentTimeMillis()
}
