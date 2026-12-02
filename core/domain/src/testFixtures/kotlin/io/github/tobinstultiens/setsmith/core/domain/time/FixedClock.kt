package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** A [Clock] that always reports [isoInstant] in UTC, for tests in any module. */
fun fixedClock(isoInstant: String = "2026-01-15T12:00:00Z"): Clock =
    Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC)
