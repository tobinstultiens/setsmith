package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** How the grid and the day panel share the height, and what "+N more" counts (#146). */
class DayPanelFitTest {
    private fun cell(
        rows: Int,
        available: Int,
        reserve: Int = 242,
        minCell: Int = 38,
    ) = DayPanelFit.cellHeight(rows, available.dp, reserve.dp, minCell.dp, natural = 50.dp, gap = 2.dp)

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
    fun `cells never shrink below the number and dots`() {
        assertEquals(38.dp, cell(rows = 6, available = 400))
        assertEquals(38.dp, cell(rows = 6, available = 0))
    }

    @Test
    fun `all items show when they fit, without a more line`() {
        assertEquals(3, DayPanelFit.visibleItems(listOf(48, 49, 49), moreHeight = 25, available = 146))
        assertEquals(0, DayPanelFit.visibleItems(emptyList(), moreHeight = 25, available = 0))
    }

    @Test
    fun `when items do not fit, only whole items show above the more line`() {
        // Four lines in 145 px: two lines (97) and the more line (25) fit, a third line would not.
        assertEquals(2, DayPanelFit.visibleItems(listOf(48, 49, 49, 49), moreHeight = 25, available = 145))
        // One px short of two lines and the more line: one line.
        assertEquals(1, DayPanelFit.visibleItems(listOf(48, 49, 49), moreHeight = 25, available = 121))
        // Not even one line above the more line.
        assertEquals(0, DayPanelFit.visibleItems(listOf(48, 49), moreHeight = 25, available = 60))
        // A tall wrapped line stops the count even when a later short one would fit.
        assertEquals(1, DayPanelFit.visibleItems(listOf(48, 90, 49), moreHeight = 25, available = 140))
    }

    @Test
    fun `the more line counts the exercises not whole in view, never the comment`() {
        val heights = listOf(48, 48, 48, 48)
        assertEquals(2, DayPanelFit.hiddenExercises(heights, firstExercise = 0, scroll = 0, viewport = 96))
        // Scrolled by half a line: the first is cut at the top, the third at the bottom, the fourth below.
        assertEquals(3, DayPanelFit.hiddenExercises(heights, firstExercise = 0, scroll = 24, viewport = 96))
        // Scrolled to the end: the first two are above.
        assertEquals(2, DayPanelFit.hiddenExercises(heights, firstExercise = 0, scroll = 96, viewport = 96))
        // With a comment first: the comment scrolled away is not an exercise.
        val withComment = listOf(40, 49, 49, 49)
        assertEquals(1, DayPanelFit.hiddenExercises(withComment, firstExercise = 1, scroll = 0, viewport = 138))
        assertEquals(0, DayPanelFit.hiddenExercises(withComment, firstExercise = 1, scroll = 40, viewport = 147))
    }
}
