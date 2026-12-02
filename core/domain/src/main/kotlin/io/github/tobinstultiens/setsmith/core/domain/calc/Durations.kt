package io.github.tobinstultiens.setsmith.core.domain.calc

/** A duration split into the hours, minutes and seconds the user enters; minutes and seconds are 0 to 59. */
data class DurationParts(
    val hours: Long,
    val minutes: Int,
    val seconds: Int,
)

/** Durations are stored in seconds and entered as hours, minutes and seconds. */
object Durations {
    const val SECONDS_PER_MINUTE = 60
    const val SECONDS_PER_HOUR = 3600

    /** Most hours the time entry accepts (three digits). */
    const val MAX_HOURS = 999L

    /** The longest duration that can be entered: 999 hours, 59 minutes and 59 seconds. */
    const val MAX_SECONDS = MAX_HOURS * SECONDS_PER_HOUR + SECONDS_PER_HOUR - 1

    /**
     * The seconds for [hours], [minutes] and [seconds]. Minutes and seconds above 59 are carried over, so 90
     * minutes are 1 hour 30 minutes. Nothing is below zero and the total is limited to [MAX_SECONDS].
     */
    fun toSeconds(
        hours: Long,
        minutes: Long,
        seconds: Long,
    ): Long {
        val total =
            hours.coerceAtLeast(0) * SECONDS_PER_HOUR +
                minutes.coerceAtLeast(0) * SECONDS_PER_MINUTE +
                seconds.coerceAtLeast(0)
        return total.coerceAtMost(MAX_SECONDS)
    }

    /** [totalSeconds] (below zero counts as zero) as hours, minutes and seconds. */
    fun split(totalSeconds: Long): DurationParts {
        val total = totalSeconds.coerceAtLeast(0)
        return DurationParts(
            hours = total / SECONDS_PER_HOUR,
            minutes = (total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE).toInt(),
            seconds = (total % SECONDS_PER_MINUTE).toInt(),
        )
    }
}
