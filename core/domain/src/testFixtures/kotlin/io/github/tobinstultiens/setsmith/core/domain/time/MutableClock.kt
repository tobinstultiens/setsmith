package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * A [Clock] (in UTC unless given a zone) that only moves when a test calls [advance] or sets [instant], and changes
 * time zone when a test sets [timeZone] (the device travelling), for tests in any module.
 */
class MutableClock(
    var instant: Instant,
    var timeZone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    constructor(isoInstant: String) : this(Instant.parse(isoInstant))

    fun advance(duration: Duration) {
        instant += duration
    }

    override fun getZone(): ZoneId = timeZone

    override fun withZone(zone: ZoneId): Clock = MutableClock(instant, zone)

    override fun instant(): Instant = instant
}
