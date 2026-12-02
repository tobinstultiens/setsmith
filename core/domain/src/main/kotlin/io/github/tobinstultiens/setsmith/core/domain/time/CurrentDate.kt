package io.github.tobinstultiens.setsmith.core.domain.time

import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Today's date according to the injected [Clock], so tests can fix the date. */
class CurrentDate
    @Inject
    constructor(
        private val clock: Clock,
    ) {
        operator fun invoke(): LocalDate = LocalDate.now(clock)
    }
