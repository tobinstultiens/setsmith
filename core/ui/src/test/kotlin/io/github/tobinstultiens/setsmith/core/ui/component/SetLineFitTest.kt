package io.github.tobinstultiens.setsmith.core.ui.component

import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnText
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The order in which a set row's value line gives way when it does not fit (issue 173). */
class SetLineFitTest {
    private val normal = LineGaps(startMin = 24, afterStart = 8, beforeSecond = 12, beforeUnit = 4, beforeMark = 4)
    private val tight = LineGaps(startMin = 0, afterStart = 4, beforeSecond = 8, beforeUnit = 4, beforeMark = 4)

    // start 16 -> 24; value 1: 40 + 4 + 14 = 58; value 2: 28 + 4 + 24 = 56, mark 4 + 26 = 30.
    private val pieces =
        LinePieces(start = 16, first = 40, firstUnit = 14, secondNumber = 28, secondUnit = 24, mark = 26)

    private fun fit(available: Int) = fitLine(available, pieces, normal, tight)

    @Test
    fun `one line with the usual gaps while it fits`() {
        assertEquals(180, pieces.width(LineFit(LineBreak.None, normal)))
        val fit = fit(180)
        assertEquals(LineBreak.None, fit.breaks)
        assertEquals(normal, fit.gaps)
    }

    @Test
    fun `then one line with the gaps closed`() {
        // The number takes only its own width and 4 dp, value 2 is 8 dp away: 20 + 58 + 8 + 86.
        assertEquals(172, pieces.width(LineFit(LineBreak.None, tight)))
        val fit = fit(179)
        assertEquals(LineBreak.None, fit.breaks)
        assertEquals(tight, fit.gaps)
    }

    @Test
    fun `then value 2 and the mark on a second line`() {
        assertEquals(LineBreak.SecondValueBelow, fit(171).breaks)
        assertEquals(normal, fit(171).gaps)
        // The first line is the number and value 1: 24 + 58.
        assertEquals(LineBreak.SecondValueBelow, fit(86).breaks)
    }

    @Test
    fun `then each value on a line of its own, and that is the last resort`() {
        assertEquals(LineBreak.EachValueBelow, fit(85).breaks)
        assertEquals(86, pieces.width(LineFit(LineBreak.EachValueBelow, tight)))
        assertEquals(LineBreak.EachValueBelow, fit(10).breaks)
    }

    @Test
    fun `a type with one value has no line for value 1`() {
        val time = LinePieces(start = 16, first = null, firstUnit = 0, secondNumber = 64, secondUnit = 0, mark = 0)
        // 24 + 12 + 64.
        assertEquals(LineBreak.None, fitLine(100, time, normal, tight).breaks)
        assertEquals(LineBreak.SecondValueBelow, fitLine(80, time, normal, tight).breaks)
        assertEquals(LineBreak.SecondValueBelow, fitLine(10, time, normal, tight).breaks)
    }

    @Test
    fun `withTexts keeps the widest number and unit of each column of the list`() {
        val widths =
            SetColumnWidths.of(SetColumns.kindsOf(ExerciseType.WEIGHT_AND_REPS)).withTexts(
                listOf(
                    SetColumnTexts(SetColumnText("99.75", "lb"), SetColumnText("8", "reps")),
                    SetColumnTexts(SetColumnText("1000", "lb"), SetColumnText("8–12", "reps")),
                    SetColumnTexts(SetColumnText("132.28", "lb"), SetColumnText("100", "reps")),
                ),
            )
        val longest = widths.longest!!
        assertEquals("132.28", longest.first?.number)
        assertEquals("lb", longest.first?.unit)
        assertEquals("8–12", longest.second.number)
    }

    @Test
    fun `without texts a list knows no widest texts, and a type with one value has no first column`() {
        assertNull(SetColumnWidths.of(SetColumns.kindsOf(ExerciseType.TIME)).longest)
        val time =
            SetColumnWidths
                .of(SetColumns.kindsOf(ExerciseType.TIME))
                .withTexts(listOf(SetColumnTexts(null, SetColumnText("25:00"))))
        assertNull(time.longest?.first)
        assertEquals("25:00", time.longest?.second?.number)
    }

    @Test
    fun `the other widths keep the texts`() {
        val texts = listOf(SetColumnTexts(SetColumnText("62.5", "kg"), SetColumnText("8", "reps")))
        val widths =
            SetColumnWidths
                .of(SetColumns.kindsOf(ExerciseType.WEIGHT_AND_REPS))
                .withTexts(texts)
                .withMarks(effort = true, drops = true)
                .withRange(true)
        assertEquals("62.5", widths.longest?.first?.number)
        assertEquals(true, widths.hasDrops)
    }
}
