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
 * below the height of a day's number and dots. The panel
 * then shows as many whole lines as fit and counts the exercises it does not show, but never an empty block.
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
     * How the block of the day's items (the workout comment, if any, then one per exercise; each [itemHeights] in px)
     * fits in [available] px: [viewport] is the height of its scrolling part (null: as tall as its items, which all
     * fit), and [more] says whether the "+N more" line of [moreHeight] px sits under it.
     */
    data class BlockLayout(
        val viewport: Int?,
        val more: Boolean,
    )

    /**
     * All items when they fit. Otherwise, where the block holds more than one item and at least one exercise, the
     * leading items that fit whole above the "+N more" line; where not even the first fits whole, the first item gets
     * all the room above that line and scrolls, so the block is never empty. A block of one item (a comment alone or a
     * single exercise) that does not fit has no "+N more" line, since there is nothing else to count: it scrolls in all
     * of [available].
     */
    fun blockLayout(
        itemHeights: List<Int>,
        firstExercise: Int,
        moreHeight: Int,
        available: Int,
    ): BlockLayout {
        val alone = itemHeights.size == 1 || itemHeights.size == firstExercise
        return when {
            itemHeights.sum() <= available -> {
                BlockLayout(viewport = null, more = false)
            }

            alone -> {
                BlockLayout(viewport = available, more = false)
            }

            else -> {
                BlockLayout(
                    viewport = leadingRoom(itemHeights, (available - moreHeight).coerceAtLeast(0)),
                    more = true,
                )
            }
        }
    }

    /** The height of the leading items that fit whole in [room] px, or all of [room] where not even the first does. */
    private fun leadingRoom(
        itemHeights: List<Int>,
        room: Int,
    ): Int {
        var used = 0
        for (height in itemHeights) {
            if (used + height > room) break
            used += height
        }
        return if (used > 0) used else room
    }

    /**
     * How many lines the workout comment may take, from 1 to [maxLines]: as many lines of [lineHeight] px as leave room,
     * in [available] px, for its [padding] and, on a day with exercises, the first exercise line of [firstExercise] px
     * and the "+N more" line of [moreHeight] px. So a long comment never pushes every exercise out of the panel; its
     * full text is on the day's screen.
     */
    fun commentLines(
        available: Int,
        padding: Int,
        lineHeight: Int,
        firstExercise: Int,
        moreHeight: Int,
        maxLines: Int,
    ): Int {
        val room = available - padding - if (firstExercise > 0) firstExercise + moreHeight else 0
        return (room / lineHeight.coerceAtLeast(1)).coerceIn(1, maxLines)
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
