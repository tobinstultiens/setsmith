package io.github.tobinstultiens.setsmith.core.domain.settings

import java.time.DayOfWeek

/** The weekday a calendar week starts on. */
enum class WeekStart(
    val firstDay: DayOfWeek,
) {
    MONDAY(DayOfWeek.MONDAY),
    SATURDAY(DayOfWeek.SATURDAY),
    SUNDAY(DayOfWeek.SUNDAY),
    ;

    companion object {
        val Default: WeekStart = MONDAY
    }
}
