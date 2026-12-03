package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * The options of the rest timer (TLS-01). They are settings: kept in the settings file, so a backup carries them.
 *
 * @property autoStart saving a set (or, with "Mark sets complete", ticking one) starts the rest timer
 *   (`RestTimerRules.autoStarts`); off by default.
 * @property vibrate the phone vibrates when the rest is over; on by default.
 * @property beep a tone sounds when the rest is over; on by default.
 * @property beepVolumePercent the loudness of that tone, [MIN_BEEP_VOLUME] to [MAX_BEEP_VOLUME] percent of the
 *   alarm volume, in steps of [BEEP_VOLUME_STEP] ([beepVolume]).
 */
data class RestTimerOptions(
    val autoStart: Boolean = false,
    val vibrate: Boolean = true,
    val beep: Boolean = true,
    val beepVolumePercent: Int = DEFAULT_BEEP_VOLUME,
) {
    companion object {
        const val MIN_BEEP_VOLUME = 10
        const val MAX_BEEP_VOLUME = 100
        const val BEEP_VOLUME_STEP = 10
        const val DEFAULT_BEEP_VOLUME = 80

        val Default = RestTimerOptions()

        /**
         * A stored beep volume as the timer uses it: rounded to the nearest step of [BEEP_VOLUME_STEP]
         * and kept between [MIN_BEEP_VOLUME] and [MAX_BEEP_VOLUME]; none stored is
         * [DEFAULT_BEEP_VOLUME].
         */
        fun beepVolume(stored: Int?): Int {
            val step = BEEP_VOLUME_STEP
            val percent = stored ?: return DEFAULT_BEEP_VOLUME
            val rounded = (percent.coerceAtLeast(0) + step / 2) / step * step
            return rounded.coerceIn(MIN_BEEP_VOLUME, MAX_BEEP_VOLUME)
        }
    }
}

/** The stored rest timer settings, split off from [SettingsRepository] (which extends it) for the detekt limit. */
interface RestTimerSettings {
    /** The options last chosen; [RestTimerOptions.Default] until they are stored. */
    val restTimerOptions: Flow<RestTimerOptions>

    suspend fun setRestTimerOptions(options: RestTimerOptions)

    /**
     * The rest duration the user last set by hand, in seconds; `RestTimerRules.DEFAULT_SECONDS` until one is stored.
     * A stored value the rules do not accept (`RestTimerRules.isValidDuration`) reads as the default too.
     */
    val lastRestSeconds: Flow<Long>

    /** Stores [seconds] as the last used duration; it must be accepted by `RestTimerRules.isValidDuration`. */
    suspend fun setLastRestSeconds(seconds: Long)
}
