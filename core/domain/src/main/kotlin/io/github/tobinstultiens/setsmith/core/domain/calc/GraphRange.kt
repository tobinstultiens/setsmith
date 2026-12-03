package io.github.tobinstultiens.setsmith.core.domain.calc

import java.time.LocalDate

/** The ranges the Graph tab offers (PRG-03). */
enum class GraphRange(
    /** How many calendar months back a fixed range starts; null for [ALL] and [CUSTOM]. */
    val months: Int?,
) {
    ONE_MONTH(months = 1),
    THREE_MONTHS(months = 3),
    SIX_MONTHS(months = 6),
    ONE_YEAR(months = 12),
    ALL(months = null),
    CUSTOM(months = null),
    ;

    companion object {
        /** The range called [name], or [fallback] for null and for a name this version does not know. */
        fun fromName(
            name: String?,
            fallback: GraphRange,
        ): GraphRange = entries.firstOrNull { it.name == name } ?: fallback
    }
}

/** The dates a [GraphRange] covers; documented in `docs/calculations.md`, "Exercise graphs". */
object GraphRanges {
    /**
     * The dates [range] covers. A fixed range ends on [today] and starts the same day of the month that many months
     * back, both included; a month without that day gives its last day (3 months before 31 May is 28 February, one
     * year before 29 February 2028 is 28 February 2027). All is open on both sides. Custom is [custom] as it is: a
     * span whose start is after its end holds no date ([DateSpan.isInverted]) and a null side is open, as on the
     * statistics screen.
     */
    fun span(
        range: GraphRange,
        today: LocalDate,
        custom: DateSpan = DateSpan.Unbounded,
    ): DateSpan =
        when (range) {
            GraphRange.ALL -> DateSpan.Unbounded
            GraphRange.CUSTOM -> custom
            else -> DateSpan(today.minusMonths(checkNotNull(range.months).toLong()), today)
        }
}
