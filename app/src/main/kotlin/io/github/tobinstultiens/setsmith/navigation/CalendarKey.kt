package io.github.tobinstultiens.setsmith.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation key of the calendar (PRG-05).
 *
 * Without [pickRequest] it is the calendar to browse: tapping a day shows its workout and "Go to day" opens the
 * day on the home screen. With a [pickRequest] it is a date picker: it shows the month view, tapping a day closes
 * it and hands the date to the caller under that request name (see [DatePickResults]). [date] is an ISO date
 * (`2026-12-02`) to open on and mark; null opens on today's month.
 */
@Serializable
data class CalendarKey(
    val pickRequest: String? = null,
    val date: String? = null,
) : NavKey {
    val isPicker: Boolean get() = pickRequest != null
}
