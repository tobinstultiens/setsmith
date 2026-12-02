package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * The current date and time according to the injected [Clock], to the minute: the precision the
 * user picks times in, so a default "now" never carries hidden seconds.
 */
class CurrentDateTime
    @Inject
    constructor(
        private val clock: Clock,
    ) {
        operator fun invoke(): LocalDateTime = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES)
    }
