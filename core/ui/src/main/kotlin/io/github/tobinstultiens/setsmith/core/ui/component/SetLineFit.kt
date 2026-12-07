package io.github.tobinstultiens.setsmith.core.ui.component

import kotlin.math.max

/**
 * Where the value line of a set row breaks when it does not fit beside the row's controls (issue 173). The line
 * breaks between columns, never inside one, and the controls stay on the first line.
 */
internal enum class LineBreak {
    /** Number, value 1, value 2 and the mark on one line: the row as it always was. */
    None,

    /** Value 2 and the mark go to a second line, right-aligned under value 1 (the number and value 1 stay). */
    SecondValueBelow,

    /** The number alone on the first line, value 1 on the second, value 2 and the mark on the third. */
    EachValueBelow,
}

/**
 * The gaps of a value line in px: the least the set number's place takes ([startMin], the number included), after the
 * number ([afterStart]), before value 2 ([beforeSecond]), between a number and its unit ([beforeUnit]) and before the
 * mark ([beforeMark]).
 */
internal class LineGaps(
    val startMin: Int,
    val afterStart: Int,
    val beforeSecond: Int,
    val beforeUnit: Int,
    val beforeMark: Int,
)

/**
 * The widths in px of the pieces of a value line that decide how it breaks: the set number's place ([start]: the
 * widest number or drop arrow of a list), value 1's number ([first], null for an exercise type with one value) and
 * unit column ([firstUnit], 0 without a unit), value 2's number and unit columns and the marks' column ([mark], 0
 * when the list has none). For one list they are the same in every row, so every row breaks the same way.
 */
internal class LinePieces(
    val start: Int,
    val first: Int?,
    val firstUnit: Int,
    val secondNumber: Int,
    val secondUnit: Int,
    val mark: Int,
)

/** How a value line is laid out: where it breaks and with which gaps. */
internal class LineFit(
    val breaks: LineBreak,
    val gaps: LineGaps,
)

/**
 * The first way of laying out [pieces] that fits [available] px, in this order: one line with the [normal] gaps
 * (the row as it always was), one line with the [tight] gaps, value 2 below with the normal and then the tight gaps,
 * and each value on its own line. When nothing fits, the last of them.
 */
internal fun fitLine(
    available: Int,
    pieces: LinePieces,
    normal: LineGaps,
    tight: LineGaps,
): LineFit {
    val candidates =
        buildList {
            add(LineFit(LineBreak.None, normal))
            add(LineFit(LineBreak.None, tight))
            add(LineFit(LineBreak.SecondValueBelow, normal))
            add(LineFit(LineBreak.SecondValueBelow, tight))
            if (pieces.first != null) add(LineFit(LineBreak.EachValueBelow, tight))
        }
    return candidates.firstOrNull { pieces.width(it) <= available } ?: candidates.last()
}

/** The width in px that [pieces] take laid out as [fit]: the widest of its lines. */
internal fun LinePieces.width(fit: LineFit): Int {
    val gaps = fit.gaps
    val startPlace = max(gaps.startMin, start + gaps.afterStart)
    val firstGroup = first?.let { it + unitPart(firstUnit, gaps) }
    val secondGroup = secondNumber + unitPart(secondUnit, gaps) + if (mark > 0) gaps.beforeMark + mark else 0
    return when (fit.breaks) {
        LineBreak.None -> startPlace + (firstGroup ?: 0) + gaps.beforeSecond + secondGroup
        LineBreak.SecondValueBelow -> max(if (firstGroup == null) start else startPlace + firstGroup, secondGroup)
        LineBreak.EachValueBelow -> max(max(start, firstGroup ?: 0), secondGroup)
    }
}

private fun unitPart(
    unit: Int,
    gaps: LineGaps,
): Int = if (unit > 0) gaps.beforeUnit + unit else 0
