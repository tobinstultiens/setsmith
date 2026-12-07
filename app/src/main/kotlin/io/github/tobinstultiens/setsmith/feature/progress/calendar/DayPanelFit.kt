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
     * does not shrink for a second line that would not fit anyway. Where the selected day's first exercise name wraps,
     * its line being [wrapExtra] taller than one line, the cells shrink further if cells of at least [minCell] then
     * leave it room to show whole; else the name is shortened in the panel ([shortNames]). Never below [minCell].
     */
    fun cellHeight(
        rows: Int,
        available: Dp,
        reserve: PanelReserve,
        minCell: Dp,
        natural: Dp,
        gap: Dp,
        wrapExtra: Dp = 0.dp,
    ): Dp {
        val gaps = gap * (rows - 1)
        val forTwoLines = (available - reserve.twoLines - gaps) / rows
        val cell = if (forTwoLines >= minCell) forTwoLines else (available - reserve.oneLine - gaps) / rows
        val usual = cell.coerceIn(min(minCell, natural), natural)
        // Room for the selected day's first name wrapped, where cells of at least [minCell] can give it.
        val forWrap = (available - reserve.oneLine - wrapExtra - gaps) / rows
        return if (wrapExtra > 0.dp && forWrap >= minCell) min(usual, forWrap) else usual
    }

    /**
     * How the block of the day's items (one per exercise and the workout comment, if any; each [itemHeights] in px)
     * fits in [available] px: [viewport] is the height of its scrolling part (null: as tall as its items, which all
     * fit), and [more] says whether the "+N more" line of [moreHeight] px sits under it.
     */
    data class BlockLayout(
        val viewport: Int?,
        val more: Boolean,
    )

    /**
     * All items when they fit. Otherwise, where the block holds more than one item and at least one exercise, the
     * leading items that fit whole above the "+N more" line. The first always fits once [shortNames] has shortened a
     * name that would not fit wrapped and the grid has left its room; should it not, it gets all the room above that
     * line, so the block is never empty. A block of one item (a comment alone or a
     * single exercise) that does not fit has no "+N more" line, since there is nothing else to count: it scrolls in all
     * of [available].
     */
    fun blockLayout(
        itemHeights: List<Int>,
        exercises: Int,
        moreHeight: Int,
        available: Int,
    ): BlockLayout {
        val alone = itemHeights.size == 1 || exercises == 0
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

    /** The height of the leading items that fit whole in [room] px; all of [room] as a last resort where none does. */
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

    /** The height in px of an exercise line with its name wrapped to two lines at most, and on one line. */
    data class NameLines(
        val wrapped: Int,
        val single: Int,
    )

    /**
     * Which exercise names (each line [wrapped] px high with the name wrapped) go on one line with an ellipsis: none
     * where the block fits all items, [leading] px of comment above them included; else every name whose wrapped line,
     * with the divider above it, does not fit whole above the "+N more" line of [moreHeight] px in [available] px (the
     * first exercise also under the comment, where that comes first). So no name is ever cut through a line at rest.
     */
    fun shortNames(
        wrapped: List<Int>,
        leading: Int,
        divider: Int,
        moreHeight: Int,
        available: Int,
    ): List<Boolean> {
        val above = if (leading > 0) leading + divider else 0
        val total = above + wrapped.sum() + divider * (wrapped.size - 1).coerceAtLeast(0)
        val room = available - moreHeight
        return wrapped.mapIndexed { index, height ->
            total > available && height + (if (index == 0) above else divider) > room
        }
    }

    /** Sizes in px the block is laid out with: see [plan]. */
    data class BlockMetrics(
        val singleLine: Int,
        val divider: Int,
        val commentLine: Int,
        val commentPadding: Int,
        val more: Int,
        val commentMaxLines: Int,
    )

    /**
     * How the block is drawn: [order] lists the items top to bottom (indices into the measured heights: 0 the comment,
     * if any, then the exercises), [comment] is the comment's place in it (-1 for none), [commentLines] its most lines,
     * [shortNames] which exercise names go on one line, [drawn] the items' heights in that order with the dividers
     * between them, and [layout] the viewport and the "+N more" line.
     */
    data class BlockPlan(
        val order: List<Int>,
        val comment: Int,
        val commentLines: Int,
        val shortNames: List<Boolean>,
        val drawn: List<Int>,
        val layout: BlockLayout,
    )

    /**
     * Plans the block from the drawn [heights] (the comment, if [hasComment], then one per exercise, without dividers;
     * 0 while not yet drawn) and the exercise lines' [names], measured apart, in [available] px: the comment first
     * where [commentFirst] says so beside the first exercise on one line, in as many lines as [commentLines] gives, else
     * under the exercises in up to its most lines; the names [shortNames] shortens; then [blockLayout]. Until every item
     * is drawn, all items show. Every choice comes from [names] and [available], never from the drawn heights it
     * changes, so the layout cannot flip back and forth.
     */
    fun plan(
        heights: List<Int>,
        names: List<NameLines>,
        hasComment: Boolean,
        available: Int,
        metrics: BlockMetrics,
    ): BlockPlan {
        val exercises = names.size
        val firstExercise = names.firstOrNull()?.let { it.single + metrics.divider } ?: 0
        val commentLine = metrics.commentPadding + metrics.commentLine
        val first = commentFirst(available, commentLine, firstExercise, metrics.more)
        val lines =
            if (first) {
                commentLines(
                    available,
                    metrics.commentPadding,
                    metrics.commentLine,
                    firstExercise,
                    metrics.more,
                    metrics.commentMaxLines,
                )
            } else {
                metrics.commentMaxLines
            }
        val leading = if (hasComment && first) metrics.commentPadding + lines * metrics.commentLine else 0
        val short = shortNames(names.map { it.wrapped }, leading, metrics.divider, metrics.more, available)
        val exerciseItems = List(exercises) { heights.size - exercises + it }
        val order =
            when {
                !hasComment -> exerciseItems
                first -> listOf(0) + exerciseItems
                else -> exerciseItems + 0
            }
        val drawn = order.mapIndexed { position, item -> heights[item] + if (position > 0) metrics.divider else 0 }
        val layout =
            if (heights.none { it == 0 }) {
                blockLayout(drawn, exercises, metrics.more, available)
            } else {
                BlockLayout(viewport = null, more = false)
            }
        return BlockPlan(order, if (hasComment) order.indexOf(0) else -1, lines, short, drawn, layout)
    }

    /**
     * Whether the workout comment comes first in the block: on a day without exercises, or where one line of it
     * ([commentLine] px with its padding) fits in [available] px above the first exercise line of [firstExercise] px
     * and the "+N more" line of [moreHeight] px. Otherwise it goes under the exercises, still in the block, so it never
     * pushes every exercise out of the panel.
     */
    fun commentFirst(
        available: Int,
        commentLine: Int,
        firstExercise: Int,
        moreHeight: Int,
    ): Boolean = firstExercise == 0 || available - moreHeight - firstExercise >= commentLine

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
     * The number of exercises the "+N more" line counts: the exercise items (all items but the comment at [comment], or
     * -1 for none) of which
     * less than half is inside the viewport of [viewport] px scrolled by [scroll] px. Lines scrolled out at the top
     * count too, so the number does not drop to 0 while lines are out of view. At rest the viewport holds only whole
     * lines, so this is the number of lines under it.
     */
    fun hiddenExercises(
        itemHeights: List<Int>,
        comment: Int,
        scroll: Int,
        viewport: Int,
    ): Int {
        var top = 0
        var hidden = 0
        itemHeights.forEachIndexed { index, height ->
            val bottom = top + height
            val inView = minOf(bottom, scroll + viewport) - maxOf(top, scroll)
            if (index != comment && inView * 2 < height) hidden++
            top = bottom
        }
        return hidden
    }

    /**
     * Whether the workout comment at [comment] (-1 for none) is hidden under the viewport of [viewport] px scrolled by
     * [scroll] px: less than half of it in view, and not above the viewport. The "+N more" line then says so.
     */
    fun commentBelow(
        itemHeights: List<Int>,
        comment: Int,
        scroll: Int,
        viewport: Int,
    ): Boolean {
        if (comment !in itemHeights.indices) return false
        val top = itemHeights.take(comment).sum()
        val height = itemHeights[comment]
        val inView = minOf(top + height, scroll + viewport) - maxOf(top, scroll)
        return top >= scroll && inView * 2 < height
    }
}
