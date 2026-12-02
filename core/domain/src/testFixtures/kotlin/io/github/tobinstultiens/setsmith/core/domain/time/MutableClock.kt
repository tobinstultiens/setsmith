package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** A [Clock] in UTC that only moves when a test calls [advance] or sets [instant], for tests in any module. */
class MutableClock(
    var instant: Instant,
    private val zone: ZoneId = ZoneOffset.UTC,
) : Clock() {
    constructor(isoInstant: String) : this(Instant.parse(isoInstant))

    fun advance(duration: Duration) {
        instant += duration
    }

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = MutableClock(instant, zone)

    override fun instant(): Instant = instant
}
