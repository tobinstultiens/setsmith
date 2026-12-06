package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.RepRange

/**
 * The two reps values of the form of a routine's set (EFF-04): [from], the set's reps (null: blank, from the last
 * workout), and [to], the most reps of its range (null: no range). Equal values are one number, so [to] is never
 * stored equal to [from]; while the form is typed in, [to] may stand below [from] until [RepRangeEdits.normalized].
 */
data class RepRangeEntry(
    val from: Int?,
    val to: Int?,
) {
    /** The "to" value as the form shows it: its own value, else the same number as [from]. */
    val shownTo: Int? get() = to ?: from

    /** The range the two values make, or null when they make one number. */
    val range: RepRange? get() = RepRange.of(from, to)
}

/**
 * How the two reps values of a routine's set change (EFF-04; `docs/calculations.md`, "Predefined sets in routines"):
 * "to" is never below "from". Raising "from" pulls "to" up and lowering "to" pulls "from" down, so a step never makes
 * a range that is not one; the same number twice is a single number. A blank "from" has no range.
 */
object RepRangeEdits {
    /** "From" became [value] (stepped or typed): a "to" at or below it is pulled up to it, which is no range. */
    fun from(
        entry: RepRangeEntry,
        value: Int?,
    ): RepRangeEntry =
        if (value == null) {
            RepRangeEntry(null, null)
        } else {
            RepRangeEntry(value, entry.to?.takeIf { it > value })
        }

    /**
     * "To" was stepped to [value]: below "from" it pulls "from" down to it (one number); a blank "from" takes it as
     * one number too. Null clears the range.
     */
    fun to(
        entry: RepRangeEntry,
        value: Int?,
    ): RepRangeEntry {
        val from = entry.from
        return when {
            value == null -> entry.copy(to = null)
            from == null || value <= from -> RepRangeEntry(value, null)
            else -> RepRangeEntry(from, value)
        }
    }

    /**
     * "To" was typed as [value]: kept as typed, also below "from" (the first digit of "12" is a 1), until the form
     * stores it ([normalized]). A blank "from" takes it as one number; empty is no range.
     */
    fun typedTo(
        entry: RepRangeEntry,
        value: Int?,
    ): RepRangeEntry =
        when {
            value == null -> entry.copy(to = null)
            entry.from == null -> RepRangeEntry(value, null)
            else -> RepRangeEntry(entry.from, value)
        }

    /** One step of [by] on "from" (never below zero, a blank one steps from zero), by [from]. */
    fun stepFrom(
        entry: RepRangeEntry,
        by: Int,
    ): RepRangeEntry = from(entry, ((entry.from ?: 0) + by).coerceAtLeast(0))

    /** One step of [by] on "to" as shown (never below zero, a blank one steps from zero), by [to]. */
    fun stepTo(
        entry: RepRangeEntry,
        by: Int,
    ): RepRangeEntry = to(entry, ((entry.shownTo ?: 0) + by).coerceAtLeast(0))

    /** [entry] as it is stored: a typed "to" below "from" pulls "from" down, the same number twice is one number. */
    fun normalized(entry: RepRangeEntry): RepRangeEntry = to(entry, entry.to)
}
