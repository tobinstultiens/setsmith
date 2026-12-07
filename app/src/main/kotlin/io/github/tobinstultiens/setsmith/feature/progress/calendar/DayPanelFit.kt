package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.min

/**
 * How the month grid and the day panel share the height under the weekday names (#146), as plain functions so they
 * can be tested without a screen.
 *
 * The grid keeps its 50 dp cells while the panel below it still has room for two exercise lines and the "+N more"
 * line; on a shorter screen its cells shrink only as far as that needs, never below the height of a day's number and
 * dots. The panel then shows as many whole lines as fit and counts the exercises it does not show.
 */
internal object DayPanelFit {
    /**
     * The height of one grid cell for a month of [rows] weeks: [natural] when the grid of natural cells and
     * [panelReserve] (the panel with two exercise lines and the "+N more" line) fit in [available]; otherwise as much as
     * is left for the grid, divided over the rows, but at least [minCell].
     */
    fun cellHeight(
        rows: Int,
        available: Dp,
        panelReserve: Dp,
        minCell: Dp,
        natural: Dp,
        gap: Dp,
    ): Dp {
        val gaps = gap * (rows - 1)
        val forGrid = (available - panelReserve - gaps) / rows
        return forGrid.coerceIn(min(minCell, natural), natural)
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
     * The number of exercises the "+N more" line counts: the exercise items (all items from [firstExercise] on) that are
     * not whole inside the viewport of [viewport] px scrolled by [scroll] px. Lines scrolled out at the top count too,
     * so the number is never 0 while some line is hidden.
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
            if (index >= firstExercise && (top < scroll || bottom > scroll + viewport)) hidden++
            top = bottom
        }
        return hidden
    }
}
