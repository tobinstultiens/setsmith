package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

/** The weekday a calendar week starts on. Any of the seven can be chosen, and a phone's region can mean any of them. */
enum class WeekStart(
    val firstDay: DayOfWeek,
) {
    MONDAY(DayOfWeek.MONDAY),
    TUESDAY(DayOfWeek.TUESDAY),
    WEDNESDAY(DayOfWeek.WEDNESDAY),
    THURSDAY(DayOfWeek.THURSDAY),
    FRIDAY(DayOfWeek.FRIDAY),
    SATURDAY(DayOfWeek.SATURDAY),
    SUNDAY(DayOfWeek.SUNDAY),
    ;

    companion object {
        /**
         * Only what a screen shows in its very first frame, before the settings have been read; every real value
         * comes from [effective].
         */
        val Default: WeekStart = MONDAY

        fun of(day: DayOfWeek): WeekStart = entries.first { it.firstDay == day }

        /**
         * The first day of the week to use: the user's [choice] when there is one, otherwise what the phone's
         * region (or its own first-day-of-week preference) says, which the caller reads from the device and passes
         * in as [deviceDefault].
         */
        fun effective(
            choice: WeekStart?,
            deviceDefault: WeekStart,
        ): WeekStart = choice ?: deviceDefault
    }
}

/**
 * The first day of the week the phone's region or preference means ("Phone default"). Implemented in `:core:data`;
 * the flow re-reads when the locale or the preference changes, so no restart is needed.
 */
interface DeviceWeekStart {
    val firstDay: Flow<WeekStart>
}
