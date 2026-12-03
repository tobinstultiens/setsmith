package io.github.tobinstultiens.setsmith.core.ui.component

import io.github.tobinstultiens.setsmith.core.domain.calc.Durations

/**
 * The text rules of the time entry, kept free of Compose so they are unit tested.
 *
 * Each of the three fields (hours, minutes, seconds) holds whole digits only. Minutes and seconds may be typed
 * above 59; they are carried over (see [Durations.toSeconds]) as soon as they are typed, so 75 seconds become
 * 1 minute 15 seconds. An empty field counts as zero.
 */
object TimeEntryLogic {
    const val HOURS_DIGITS = 3
    const val MINUTES_DIGITS = 2
    const val SECONDS_DIGITS = 2

    /** [text] reduced to at most [maxDigits] digits without leading zeros ("007" is "7", "00" is "0"). */
    fun sanitize(
        text: String,
        maxDigits: Int,
    ): String {
        val digits = text.filter { it in '0'..'9' }.take(maxDigits)
        if (digits.isEmpty()) return ""
        return digits.trimStart('0').ifEmpty { "0" }
    }

    /** The number in a field's [text]; empty is zero. */
    fun parse(text: String): Long = text.filter { it in '0'..'9' }.toLongOrNull() ?: 0

    /** The seconds the three field texts stand for, with minutes and seconds carried over. */
    fun totalSeconds(
        hours: String,
        minutes: String,
        seconds: String,
    ): Long = Durations.toSeconds(parse(hours), parse(minutes), parse(seconds))

    /**
     * Whether the minutes or seconds text is above 59 and has to be rewritten as carried over. Without an hours field
     * ([withHours] false) only seconds are carried, into the minutes; the minutes stay as typed (at most 99).
     */
    fun needsCarry(
        minutes: String,
        seconds: String,
        withHours: Boolean = true,
    ): Boolean =
        (withHours && parse(minutes) >= Durations.SECONDS_PER_MINUTE) || parse(seconds) >= Durations.SECONDS_PER_MINUTE

    /**
     * [total] seconds as the texts of the hours, minutes and seconds fields. Without an hours field ([withHours]
     * false) the hours text is empty and every whole minute is in the minutes.
     */
    fun fieldTexts(
        total: Long,
        withHours: Boolean = true,
    ): Triple<String, String, String> {
        val parts = Durations.split(total)
        return if (withHours) {
            Triple(parts.hours.toString(), parts.minutes.toString(), parts.seconds.toString())
        } else {
            val minutes = total.coerceAtLeast(0) / Durations.SECONDS_PER_MINUTE
            Triple("", minutes.toString(), parts.seconds.toString())
        }
    }
}
