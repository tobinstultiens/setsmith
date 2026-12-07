package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/**
 * How the month grid and the day panel share the height under the weekday names (#146), as plain functions so they
 * can be tested without a screen.
 *
 * The grid keeps its 50 dp cells while the panel below it still has room for two exercise lines and the "+N more"
 * line; on a shorter screen its cells shrink only as far as that needs (or, where two lines cannot fit, one), never
 * below the height of a day's number and dots. The panel then shows as many whole lines as fit and counts the exercises it does not show.
 */
internal object DayPanelFit {
    /** What the panel needs under the grid with two exercise lines and the "+N more" line, and with one line. */
    data class PanelReserve(
        val twoLines: Dp,
        val oneLine: Dp,
    ) {
        companion object {
            val None = PanelReserve(0.dp, 0.dp)
        }
    }

    /**
     * The height of one grid cell for a month of [rows] weeks: [natural] when the grid of natural cells and the panel's
     * [reserve] fit in [available]; otherwise as much as is left for the grid, divided over the rows. Where even cells of
     * [minCell] leave too little for two lines, the grid leaves room for one line and the "+N more" line instead, so it
     * does not shrink for a second line that would not fit anyway. Never below [minCell].
     */
    fun cellHeight(
        rows: Int,
        available: Dp,
        reserve: PanelReserve,
        minCell: Dp,
        natural: Dp,
        gap: Dp,
    ): Dp {
        val gaps = gap * (rows - 1)
        val forTwoLines = (available - reserve.twoLines - gaps) / rows
        val cell = if (forTwoLines >= minCell) forTwoLines else (available - reserve.oneLine - gaps) / rows
        return cell.coerceIn(min(minCell, natural), natural)
    }

    /**
     * How many of the block's leading items (the workout comment, if any, then one per exercise; each [itemHeights] in
     * px) are shown whole in [available] px. All of them when they fit; otherwise as many as fit above the "+N more"
     * line of [moreHeight] px, which may be none.
     */
    fun visibleItems(
        itemHeights: List<Int>,
        moreHeight: Int,
        available: Int,
    ): Int {
        if (itemHeights.sum() <= available) return itemHeights.size
        var used = 0
        var count = 0
        for (height in itemHeights) {
            if (used + height > available - moreHeight) break
            used += height
            count++
        }
        return count
    }

    /**
     * The number of exercises the "+N more" line counts: the exercise items (all items from [firstExercise] on) of which
     * less than half is inside the viewport of [viewport] px scrolled by [scroll] px. Lines scrolled out at the top
     * count too, so the number does not drop to 0 while lines are out of view. At rest the viewport holds only whole
     * lines, so this is the number of lines under it.
     */
    fun hiddenExercises(
        itemHeights: List<Int>,
        firstExercise: Int,
        scroll: Int,
        viewport: Int,
    ): Int {
        var top = 0
        var hidden = 0
        itemHeights.forEachIndexed { index, height ->
            val bottom = top + height
            val inView = minOf(bottom, scroll + viewport) - maxOf(top, scroll)
            if (index >= firstExercise && inView * 2 < height) hidden++
            top = bottom
        }
        return hidden
    }
}
