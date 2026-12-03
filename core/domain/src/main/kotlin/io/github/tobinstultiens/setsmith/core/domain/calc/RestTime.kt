package io.github.tobinstultiens.setsmith.core.domain.calc

/** Why a typed default rest time of an exercise is refused. */
enum class RestTimeError {
    /** Longer than [RestTime.MAX_SECONDS]. */
    TOO_LONG,
}

/**
 * An exercise's default rest time (EXR-03): whole seconds between sets, entered as minutes and seconds. It is
 * optional; without one the rest timer (TLS-01) uses the duration last set in its panel, else 1:30. Zero, which is
 * also what an empty entry reads as, means "not set". At most [MAX_SECONDS] (30 minutes): rests between sets are
 * minutes long, and a longer value is far more likely a typing mistake than a rest.
 */
object RestTime {
    /** The longest default rest time that is accepted: 30 minutes. */
    const val MAX_SECONDS = 30L * Durations.SECONDS_PER_MINUTE

    /** What is wrong with [seconds], or null when it may be stored (zero included: it means not set). */
    fun error(seconds: Long): RestTimeError? = if (seconds > MAX_SECONDS) RestTimeError.TOO_LONG else null

    /** [seconds] as it is stored: null (the app's default) for zero or less. */
    fun toStored(seconds: Long): Long? = seconds.takeIf { it > 0 }
}
