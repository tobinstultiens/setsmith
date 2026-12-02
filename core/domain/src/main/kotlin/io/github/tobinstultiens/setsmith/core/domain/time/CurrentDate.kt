package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject

/** Today's date according to the injected [Clock], so tests can fix the date. */
class CurrentDate
    @Inject
    constructor(
        private val clock: Clock,
    ) {
        operator fun invoke(): LocalDate = LocalDate.now(clock)

        /** How long until the next midnight in the clock's time zone, that is until [invoke] changes. */
        fun untilTomorrow(): Duration {
            val now = clock.instant().atZone(clock.zone)
            return Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(clock.zone))
        }
    }
