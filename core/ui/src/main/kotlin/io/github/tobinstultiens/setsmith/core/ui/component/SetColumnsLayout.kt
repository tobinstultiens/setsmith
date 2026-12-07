package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumnKinds
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValueKind
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnText
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts

/**
 * The widths of the value columns of one list of set rows, so the numbers and units of all its rows line up. They are
 * minimum widths in `sp` (they grow with the font size): 100 for reps, 99:59:59 for a time, the unit "reps". The
 * first column's number takes the space that is left, so it needs none.
 *
 * Make one with [of] for the exercise type of the list (the exercise block of the home screen, the Track and History
 * tabs), not per row, and give it the texts of all the list's rows with [withTexts]: each column is then as wide as
 * its widest text in the list, and every row of the list decides the same way whether its values fit on one line
 * beside its controls or break under the set number (see [SetColumnsRow]), so the columns line up also then. [effort]
 * is the width of the effort marker's column ("@10"), 0 when the list has none ([withEffort]).
 */
@Immutable
class SetColumnWidths internal constructor(
    val firstUnit: TextUnit,
    val secondNumber: TextUnit,
    val secondUnit: TextUnit,
    val effort: TextUnit = 0.sp,
    /** Whether the marks' column holds the word "drop" (EFF-03): it is then at least as wide as that word. */
    internal val hasDrops: Boolean = false,
    /** The widest texts of the list's columns ([withTexts]), or null when they were not given. */
    internal val longest: SetColumnTexts? = null,
) {
    /**
     * These widths with the effort marker's column when [shown] (EFF-02: "Track effort" is on and a set of the list
     * has an effort), else without it.
     */
    fun withEffort(shown: Boolean): SetColumnWidths = copy(effort = if (shown) EFFORT_WIDTH else 0.sp)

    /**
     * These widths with the column of the marks after the values when the list shows an effort ([effort]: "Track
     * effort" is on and a set of the list has one) or has a drop ([drops], whose rows say "drop" there, EFF-03).
     */
    fun withMarks(
        effort: Boolean,
        drops: Boolean,
    ): SetColumnWidths = withEffort(effort || drops).copy(hasDrops = drops)

    /**
     * These widths with room for a rep range ("8–12", EFF-04) in the reps column when [shown] (a planned set of the
     * list has one), so its rows line up with the others.
     */
    fun withRange(shown: Boolean): SetColumnWidths =
        if (shown && secondNumber == REPS_NUMBER_WIDTH) copy(secondNumber = RANGE_NUMBER_WIDTH) else this

    /**
     * These widths knowing the [texts] of every row of the list (issue 173): each column is at least as wide as the
     * widest of them, and all rows break their line the same way when the widest do not fit.
     */
    fun withTexts(texts: Iterable<SetColumnTexts>): SetColumnWidths {
        var first = ""
        var firstUnit = ""
        var second = ""
        var secondUnit = ""
        for (row in texts) {
            row.first?.let {
                first = wider(first, it.number)
                firstUnit = wider(firstUnit, it.unit)
            }
            second = wider(second, row.second.number)
            secondUnit = wider(secondUnit, row.second.unit)
        }
        val firstColumn = SetColumnText(first, firstUnit).takeIf { first.isNotEmpty() || firstUnit.isNotEmpty() }
        return copy(longest = SetColumnTexts(firstColumn, SetColumnText(second, secondUnit)))
    }

    private fun copy(
        secondNumber: TextUnit = this.secondNumber,
        effort: TextUnit = this.effort,
        hasDrops: Boolean = this.hasDrops,
        longest: SetColumnTexts? = this.longest,
    ) = SetColumnWidths(firstUnit, secondNumber, secondUnit, effort, hasDrops, longest)

    companion object {
        /** The widths that fit the values of the columns [kinds]. */
        fun of(kinds: SetColumnKinds): SetColumnWidths =
            SetColumnWidths(
                firstUnit = kinds.first?.let(::unitWidth) ?: 0.sp,
                secondNumber = numberWidth(kinds.second),
                secondUnit = unitWidth(kinds.second),
            )

        private fun numberWidth(kind: SetValueKind): TextUnit =
            when (kind) {
                SetValueKind.WEIGHT, SetValueKind.DISTANCE -> WEIGHT_NUMBER_WIDTH
                SetValueKind.REPS -> REPS_NUMBER_WIDTH
                SetValueKind.TIME -> TIME_NUMBER_WIDTH
            }

        private fun unitWidth(kind: SetValueKind): TextUnit =
            when (kind) {
                SetValueKind.WEIGHT, SetValueKind.DISTANCE -> SHORT_UNIT_WIDTH
                SetValueKind.REPS -> REPS_UNIT_WIDTH
                SetValueKind.TIME -> 0.sp
            }

        /**
         * The wider of two texts, estimated from their characters: in the tabular figures of the value columns every
         * digit is as wide as the next, a separator about half as wide.
         */
        private fun wider(
            a: String,
            b: String,
        ): String = if (estimatedWidth(b) > estimatedWidth(a)) b else a

        private fun estimatedWidth(text: String): Int = text.sumOf { if (it in NARROW) 1 else 2 }

        private const val NARROW = ".,:' "
        private val WEIGHT_NUMBER_WIDTH = 60.sp
        private val REPS_NUMBER_WIDTH = 28.sp
        private val RANGE_NUMBER_WIDTH = 44.sp
        private val TIME_NUMBER_WIDTH = 64.sp
        private val SHORT_UNIT_WIDTH = 14.sp
        private val REPS_UNIT_WIDTH = 24.sp
        private val EFFORT_WIDTH = 26.sp
    }
}

/** How tall a [SetColumnsRow] is and whether it can be tapped. */
enum class SetColumnsHeight {
    /** 32 dp, not tappable on its own: a set inside an exercise block, where the block is the tap target. */
    Dense,

    /** 48 dp and tappable: a set that can be selected, edited or reordered (Track and History). */
    Touch,
}
