package io.github.tobinstultiens.setsmith.core.ui.component

import io.github.tobinstultiens.setsmith.core.domain.calc.Durations

/**
 * The text rules of the time entry, kept free of Compose so they are unit tested.
 *
 * Each of the three fields (hours, minutes, seconds) holds whole digits only. Minutes and seconds may be typed
 * above 59; they are carried over (see [Durations.toSeconds]) as soon as they are typed, so 75 seconds become
 * 1 minute 15 seconds. An empty field counts as zero.
 *
 * Without an hours field the entry holds at most [MAX_WITHOUT_HOURS] (99:59), the most its two-digit minutes field
 * can show: a carry that would go past it, such as 99 minutes and 60 seconds, stops at 99:59, and that is also the
 * total reported.
 */
object TimeEntryLogic {
    const val HOURS_DIGITS = 3
    const val MINUTES_DIGITS = 2
    const val SECONDS_DIGITS = 2

    /** The longest duration an entry without an hours field shows and reports: 99 minutes 59 seconds. */
    const val MAX_WITHOUT_HOURS: Long = 99L * Durations.SECONDS_PER_MINUTE + 59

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

    /**
     * The seconds the three field texts stand for, with minutes and seconds carried over. Without an hours field
     * ([withHours] false) the hours text is ignored and the total is at most [MAX_WITHOUT_HOURS].
     */
    fun totalSeconds(
        hours: String,
        minutes: String,
        seconds: String,
        withHours: Boolean = true,
    ): Long =
        if (withHours) {
            Durations.toSeconds(parse(hours), parse(minutes), parse(seconds))
        } else {
            Durations.toSeconds(0, parse(minutes), parse(seconds)).coerceAtMost(MAX_WITHOUT_HOURS)
        }

    /**
     * Like [totalSeconds], but null when every field shown is empty: a duration left blank (`OptionalTimeEntry`). As
     * soon as one field holds a number, the empty ones count as zero.
     */
    fun totalSecondsOrBlank(
        hours: String,
        minutes: String,
        seconds: String,
        withHours: Boolean = true,
    ): Long? =
        if (listOfNotNull(hours.takeIf { withHours }, minutes, seconds).all { it.isEmpty() }) {
            null
        } else {
            totalSeconds(hours, minutes, seconds, withHours)
        }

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
     * false) the hours text is empty, every whole minute is in the minutes, and a total above [MAX_WITHOUT_HOURS]
     * is shown as 99:59 so it fits the two-digit minutes field.
     */
    fun fieldTexts(
        total: Long,
        withHours: Boolean = true,
    ): Triple<String, String, String> =
        if (withHours) {
            val parts = Durations.split(total)
            Triple(parts.hours.toString(), parts.minutes.toString(), parts.seconds.toString())
        } else {
            val shown = total.coerceIn(0L, MAX_WITHOUT_HOURS)
            val minutes = shown / Durations.SECONDS_PER_MINUTE
            Triple("", minutes.toString(), (shown % Durations.SECONDS_PER_MINUTE).toString())
        }
}
