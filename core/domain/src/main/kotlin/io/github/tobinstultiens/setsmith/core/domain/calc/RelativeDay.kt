package io.github.tobinstultiens.setsmith.core.domain.calc

import java.time.LocalDate

/** How a date relates to today, for showing "Today" instead of a full date. */
enum class RelativeDay {
    YESTERDAY,
    TODAY,
    TOMORROW,
    OTHER,
    ;

    companion object {
        fun of(
            date: LocalDate,
            today: LocalDate,
        ): RelativeDay =
            when (date) {
                today.minusDays(1) -> YESTERDAY
                today -> TODAY
                today.plusDays(1) -> TOMORROW
                else -> OTHER
            }
    }
}
