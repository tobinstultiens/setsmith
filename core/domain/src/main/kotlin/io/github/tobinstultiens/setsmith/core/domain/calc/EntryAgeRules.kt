package io.github.tobinstultiens.setsmith.core.domain.calc

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How long ago an entry was recorded, in the coarse steps the entry screen says it in. */
sealed interface EntryAge {
    data object Today : EntryAge

    data object Yesterday : EntryAge

    /** [count] days, 2 to 13. */
    data class Days(
        val count: Int,
    ) : EntryAge

    /** [count] whole weeks, 2 to 8. */
    data class Weeks(
        val count: Int,
    ) : EntryAge

    /** [count] whole calendar months, 1 and more (60 days or more ago, so in practice 1 or 2 and up). */
    data class Months(
        val count: Int,
    ) : EntryAge
}

/** The "how long ago" of the entry screen; documented in `docs/calculations.md`, "Body tracker: change per entry". */
object EntryAgeRules {
    private const val DAYS_PER_WEEK = 7L
    private const val FIRST_WEEKS_DAY = 14L
    private const val FIRST_MONTHS_DAY = 60L

    /**
     * How long before [today] the entry dated [recorded] was recorded, counted in calendar days (the time of day does
     * not matter): 0 days is [EntryAge.Today], 1 [EntryAge.Yesterday], 2 to 13 days [EntryAge.Days], 14 to 59 days
     * whole [EntryAge.Weeks] (rounded down), 60 days and more whole calendar months ([EntryAge.Months], rounded down).
     * An entry dated in the future counts as today.
     */
    fun of(
        recorded: LocalDate,
        today: LocalDate,
    ): EntryAge {
        val days = ChronoUnit.DAYS.between(recorded, today)
        return when {
            days <= 0 -> EntryAge.Today
            days == 1L -> EntryAge.Yesterday
            days < FIRST_WEEKS_DAY -> EntryAge.Days(days.toInt())
            days < FIRST_MONTHS_DAY -> EntryAge.Weeks((days / DAYS_PER_WEEK).toInt())
            else -> EntryAge.Months(ChronoUnit.MONTHS.between(recorded, today).toInt())
        }
    }
}
