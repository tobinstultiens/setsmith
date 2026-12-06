package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumnKinds
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValueKind

/**
 * The widths of the value columns of one list of set rows, so the numbers and units of all its rows line up. They are
 * minimum widths in `sp` (they grow with the font size) of the longest value the column can hold: 1000.25 for a
 * weight or a distance, 100 for reps, 99:59:59 for a time. The first column's number takes the space that is left, so
 * it needs none. A value that is wider than its column (a time of 100 hours) pushes the row wider instead of being
 * cut off or wrapped.
 *
 * Make one with [of] for the exercise type of the list (the exercise block of the home screen, the Track and History
 * tabs), not per row. [effort] is the width of the effort marker's column ("@10"), 0 when the list has none
 * ([withEffort]).
 */
@Immutable
class SetColumnWidths(
    val firstUnit: TextUnit,
    val secondNumber: TextUnit,
    val secondUnit: TextUnit,
    val effort: TextUnit = 0.sp,
) {
    /**
     * These widths with the effort marker's column when [shown] (EFF-02: "Track effort" is on and a set of the list
     * has an effort), else without it.
     */
    fun withEffort(shown: Boolean): SetColumnWidths =
        SetColumnWidths(firstUnit, secondNumber, secondUnit, if (shown) EFFORT_WIDTH else 0.sp)

    /**
     * These widths with the column of the marks after the values when the list shows an effort ([effort]: "Track
     * effort" is on and a set of the list has one) or has a drop ([drops], whose rows say "drop" there, EFF-03).
     */
    fun withMarks(
        effort: Boolean,
        drops: Boolean,
    ): SetColumnWidths = withEffort(effort || drops)

    /**
     * These widths with room for a rep range ("8–12", EFF-04) in the reps column when [shown] (a planned set of the
     * list has one), so its rows line up with the others.
     */
    fun withRange(shown: Boolean): SetColumnWidths =
        if (shown && secondNumber == REPS_NUMBER_WIDTH) {
            SetColumnWidths(firstUnit, RANGE_NUMBER_WIDTH, secondUnit, effort)
        } else {
            this
        }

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
