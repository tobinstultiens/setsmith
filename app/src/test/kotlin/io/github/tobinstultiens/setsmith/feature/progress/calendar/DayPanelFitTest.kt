package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the grid and the day panel share the height, and what "+N more" counts (#146). */
class DayPanelFitTest {
    private fun cell(
        rows: Int,
        available: Int,
        reserve: Int = 242,
        minCell: Int = 38,
    ) = DayPanelFit.cellHeight(
        rows,
        available.dp,
        DayPanelFit.PanelReserve(twoLines = reserve.dp, oneLine = (reserve - 49).dp),
        minCell.dp,
        natural = 50.dp,
        gap = 2.dp,
    )

    @Test
    fun `cells keep 50 dp while the grid and the panel's reserve fit`() {
        // 310 dp of six rows and 242 dp of panel in 552 dp.
        assertEquals(50.dp, cell(rows = 6, available = 552))
        assertEquals(50.dp, cell(rows = 5, available = 507))
        assertEquals(50.dp, cell(rows = 6, available = 900))
    }

    @Test
    fun `cells shrink only as far as the reserve needs`() {
        // 507 dp - 242 dp leaves 265 dp: five gaps of 2 dp and six cells of 42.5 dp.
        assertEquals(42.5.dp, cell(rows = 6, available = 507))
        // A five-row month 1 dp short of room: its cells lose 0.2 dp each.
        assertEquals(49.8.dp.value, cell(rows = 5, available = 499).value, 0.001f)
    }

    @Test
    fun `where two lines cannot fit, cells shrink only as far as one line needs`() {
        // Two lines would leave six cells of (480 - 242 - 10) / 6 = 38 dp, below 41: room for one line instead,
        // (480 - 193 - 10) / 6 = 46.2 dp.
        assertEquals(46.17f, cell(rows = 6, available = 480, minCell = 41).value, 0.01f)
        // Two lines fit at exactly the lowest cell: they win.
        assertEquals(38.dp, cell(rows = 6, available = 480, minCell = 38))
    }

    @Test
    fun `cells never shrink below the number and dots`() {
        assertEquals(38.dp, cell(rows = 6, available = 300))
        assertEquals(38.dp, cell(rows = 6, available = 0))
    }

    private fun layout(
        heights: List<Int>,
        available: Int,
        exercises: Int = heights.size,
    ) = DayPanelFit.blockLayout(heights, exercises, moreHeight = 25, available = available)

    @Test
    fun `all items show when they fit, without a more line`() {
        assertEquals(DayPanelFit.BlockLayout(null, more = false), layout(listOf(48, 49, 49), available = 146))
        assertEquals(DayPanelFit.BlockLayout(null, more = false), layout(emptyList(), available = 0))
    }

    @Test
    fun `when items do not fit, only whole items show above the more line`() {
        // Four lines in 145 px: two lines (97) and the more line (25) fit, a third line would not.
        assertEquals(DayPanelFit.BlockLayout(97, more = true), layout(listOf(48, 49, 49, 49), available = 145))
        // One px short of two lines and the more line: one line.
        assertEquals(DayPanelFit.BlockLayout(48, more = true), layout(listOf(48, 49, 49), available = 121))
        // A tall wrapped line stops the count even when a later short one would fit.
        assertEquals(DayPanelFit.BlockLayout(48, more = true), layout(listOf(48, 90, 49), available = 140))
        // A comment that fits, then exercises that do not.
        assertEquals(DayPanelFit.BlockLayout(60, more = true), layout(listOf(60, 49, 49), 120, exercises = 2))
    }

    @Test
    fun `a first item taller than the room gets all of it and scrolls, never an empty block`() {
        // A wrapped first exercise of 73 px over 60 px: 35 px above the more line for it, not 0.
        assertEquals(DayPanelFit.BlockLayout(35, more = true), layout(listOf(73, 49, 49), available = 60))
        // A long comment on a day with exercises: the comment gets the room, the more line counts the exercises.
        assertEquals(DayPanelFit.BlockLayout(75, more = true), layout(listOf(120, 49), 100, exercises = 1))
        // Even a room smaller than the more line leaves no negative viewport.
        assertEquals(DayPanelFit.BlockLayout(0, more = true), layout(listOf(73, 49), available = 20))
    }

    @Test
    fun `one item that does not fit has no more line and scrolls in all the room`() {
        // A comment alone: nothing to count, so no "+0 more".
        assertEquals(DayPanelFit.BlockLayout(100, more = false), layout(listOf(160), 100, exercises = 0))
        // A single exercise whose name wraps.
        assertEquals(DayPanelFit.BlockLayout(60, more = false), layout(listOf(73), available = 60))
    }

    @Test
    fun `the comment comes first where one line of it fits beside the first exercise, else under the exercises`() {
        // One comment line (36) above an exercise (49) and the more line (25): 110 px.
        assertTrue(DayPanelFit.commentFirst(available = 110, commentLine = 36, firstExercise = 49, moreHeight = 25))
        assertFalse(DayPanelFit.commentFirst(available = 109, commentLine = 36, firstExercise = 49, moreHeight = 25))
        // Without exercises the comment is all there is.
        assertTrue(DayPanelFit.commentFirst(available = 0, commentLine = 36, firstExercise = 0, moreHeight = 25))
    }

    private val metrics =
        DayPanelFit.BlockMetrics(
            singleLine = 48,
            divider = 1,
            commentLine = 20,
            commentPadding = 16,
            more = 25,
            commentMaxLines = 3,
        )

    @Test
    fun `the plan puts the comment first in the lines left beside the first exercise`() {
        // A comment measured at 76 px (three lines) and two exercises in 140 px: 140 - 25 - 49 - 16 = 50, two lines.
        val plan = DayPanelFit.plan(listOf(76, 48, 48), hasComment = true, available = 140, metrics = metrics)

        assertEquals(listOf(0, 1, 2), plan.order)
        assertEquals(0, plan.comment)
        assertEquals(2, plan.commentLines)
        assertEquals(listOf(76, 49, 49), plan.drawn)
    }

    @Test
    fun `the plan puts the comment under the exercises where one line of it would push them all out`() {
        // 109 px: one comment line (36), the first exercise (49) and the more line (25) need 110.
        val plan = DayPanelFit.plan(listOf(36, 48, 48), hasComment = true, available = 109, metrics = metrics)

        assertEquals(listOf(1, 2, 0), plan.order)
        assertEquals(2, plan.comment)
        assertEquals(3, plan.commentLines)
        assertEquals(DayPanelFit.BlockLayout(viewport = 48, more = true), plan.layout)
    }

    @Test
    fun `until every item is measured, the plan shows them all`() {
        val plan = DayPanelFit.plan(listOf(0, 48), hasComment = true, available = 60, metrics = metrics)

        assertEquals(DayPanelFit.BlockLayout(viewport = null, more = false), plan.layout)
    }

    @Test
    fun `a comment under the exercises is not counted`() {
        // Two exercises and a comment last, the viewport holding the first exercise.
        assertEquals(1, DayPanelFit.hiddenExercises(listOf(48, 49, 37), comment = 2, scroll = 0, viewport = 48))
        // Scrolled to the end, the comment in view: both exercises are out of view, the comment is not counted.
        assertEquals(2, DayPanelFit.hiddenExercises(listOf(48, 49, 37), comment = 2, scroll = 86, viewport = 48))
    }

    @Test
    fun `the comment takes up to its most lines, fewer where the first exercise would not fit beside it`() {
        fun lines(
            available: Int,
            firstExercise: Int = 49,
        ) = DayPanelFit.commentLines(available, padding = 16, lineHeight = 20, firstExercise, 25, maxLines = 3)
        // Room for three lines (76) beside one exercise (49) and the more line (25).
        assertEquals(3, lines(available = 150))
        // Two lines and the exercise.
        assertEquals(2, lines(available = 149))
        // Never fewer than one line, however little room.
        assertEquals(1, lines(available = 60))
        assertEquals(1, lines(available = 0))
        // A comment alone needs no room for an exercise.
        assertEquals(3, lines(available = 76, firstExercise = 0))
        assertEquals(2, lines(available = 75, firstExercise = 0))
        // Never more than the most, however much room.
        assertEquals(3, lines(available = Int.MAX_VALUE))
    }

    @Test
    fun `the more line counts the exercises less than half in view, never the comment`() {
        val heights = listOf(48, 48, 48, 48)
        assertEquals(2, DayPanelFit.hiddenExercises(heights, comment = -1, scroll = 0, viewport = 96))
        // Scrolled by a third of a line: the first is mostly in view, the third mostly not, the fourth below.
        assertEquals(2, DayPanelFit.hiddenExercises(heights, comment = -1, scroll = 16, viewport = 96))
        // Scrolled by more than half a line: the first is mostly out, the third mostly in.
        assertEquals(2, DayPanelFit.hiddenExercises(heights, comment = -1, scroll = 30, viewport = 96))
        // Exactly half of the first and of the third in view: both are shown.
        assertEquals(1, DayPanelFit.hiddenExercises(heights, comment = -1, scroll = 24, viewport = 96))
        // Scrolled to the end: the first two are above.
        assertEquals(2, DayPanelFit.hiddenExercises(heights, comment = -1, scroll = 96, viewport = 96))
        // With a comment first: the comment scrolled away is not an exercise.
        val withComment = listOf(40, 49, 49, 49)
        assertEquals(1, DayPanelFit.hiddenExercises(withComment, comment = 0, scroll = 0, viewport = 138))
        assertEquals(0, DayPanelFit.hiddenExercises(withComment, comment = 0, scroll = 40, viewport = 147))
        // A comment and one exercise, scrolled to the end: the exercise is in view, nothing to count.
        assertEquals(0, DayPanelFit.hiddenExercises(listOf(60, 49), comment = 0, scroll = 49, viewport = 60))
    }
}
