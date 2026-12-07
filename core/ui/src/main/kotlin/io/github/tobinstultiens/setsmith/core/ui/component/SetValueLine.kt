package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutIdParentData
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnText
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlin.math.max

/**
 * The line of a set row with its number and values (issue 173): the set number (or a drop's arrow) at the start, then
 * value 1 end-aligned in the space that is left, value 2 and the marks' column at the end, each number end-aligned and
 * each unit in small type after it. Start and end follow the layout direction: in a right-to-left layout the line
 * mirrors, like the rest of the row. The first line is at least [lineHeight] high, the height of the row's
 * controls, and its texts are centred on it.
 *
 * When the line does not fit its width it breaks by [fitLine], decided from the widest texts of the whole list
 * ([SetColumnWidths.withTexts]) so all rows of a list break alike and their columns line up: first the gaps close, then
 * value 2 and the mark go to a second line, then value 1 to a line of its own. A line after the first is as high as
 * its texts.
 */
@Composable
internal fun SetValueLine(
    values: RowValues,
    lineHeight: Dp,
) {
    val sizes = rememberListSizes(values.widths)
    val planned = values.planned
    val fontStyle = if (planned != null) FontStyle.Italic else FontStyle.Normal
    val density = LocalDensity.current
    val unitDensity = unitDensity(density)
    val styles = LineStyles.of(MaterialTheme.typography)
    val lineHeightPx = with(density) { lineHeight.roundToPx() }
    val policy = remember(sizes, lineHeightPx) { ValueLinePolicy(sizes, lineHeightPx) }
    Layout(
        content = {
            values.start?.let { start ->
                // The arrow glyph is drawn small in the body font: a larger size makes it about as tall as a number.
                Text(
                    text = start,
                    style = if (values.isDrop) styles.arrow else styles.start,
                    color = planned ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = fontStyle,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.layoutId(Piece.Start),
                )
            }
            values.texts.first?.let {
                ValueTexts(it, values.widths.firstUnit.value > 0f, Piece.FirstNumber, Piece.FirstUnit, planned)
            }
            ValueTexts(
                values.texts.second,
                values.widths.secondUnit.value > 0f,
                Piece.SecondNumber,
                Piece.SecondUnit,
                planned,
            )
            if (values.widths.effort.value > 0f) {
                CompositionLocalProvider(LocalDensity provides unitDensity) {
                    EffortMark(values.effortMark, Modifier.layoutId(Piece.Mark))
                }
            }
        },
        measurePolicy = policy,
    )
}

/**
 * The number of a value and, in small type after it, its unit (also when it is empty, if the list's column has room
 * for one, so the rows line up), as the pieces [numberPiece] and [unitPiece]. A value of a planned set is in its colour
 * [planned] (null for a done set) and in italics. Only the first value's number can be shortened (with an ellipsis),
 * and only when even its own line is too narrow for it.
 */
@Composable
private fun ValueTexts(
    text: SetColumnText,
    hasUnitColumn: Boolean,
    numberPiece: Piece,
    unitPiece: Piece,
    planned: Color?,
) {
    val fontStyle = if (planned != null) FontStyle.Italic else FontStyle.Normal
    Text(
        text = text.number,
        style = LineStyles.of(MaterialTheme.typography).number,
        color = planned ?: Color.Unspecified,
        fontStyle = fontStyle,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.layoutId(numberPiece),
    )
    if (text.unit.isNotEmpty() || hasUnitColumn) {
        CompositionLocalProvider(LocalDensity provides unitDensity(LocalDensity.current)) {
            Text(
                text = text.unit,
                style = MaterialTheme.typography.bodySmall,
                color = planned ?: MaterialTheme.colorScheme.onSurfaceVariant,
                fontStyle = fontStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.layoutId(unitPiece),
            )
        }
    }
}

/** The pieces of a value line, by their place in it. */
private enum class Piece { Start, FirstNumber, FirstUnit, SecondNumber, SecondUnit, Mark }

/** The text styles of a value line. */
private class LineStyles(
    val start: TextStyle,
    val arrow: TextStyle,
    val number: TextStyle,
    val unit: TextStyle,
    val mark: TextStyle,
) {
    companion object {
        fun of(typography: Typography) =
            LineStyles(
                start = typography.bodyMedium,
                arrow = typography.titleLarge,
                number = typography.bodyLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
                unit = typography.bodySmall,
                mark = effortMarkStyle(typography),
            )
    }
}

/**
 * What the widest texts of a list take in px at the current font size ([pieces]), and the gaps: the same for every
 * row of the list. The set number's place is the widest set number (two digits) or a drop's arrow; value 1's number
 * the widest of the list (0 when not known); the others are columns, at least their [SetColumnWidths] minimum, the
 * marks' column at least as wide as "@10" and, in a list with drops, "drop".
 */
private class ListSizes(
    val pieces: LinePieces,
    val normal: LineGaps,
    val tight: LineGaps,
)

@Composable
private fun rememberListSizes(widths: SetColumnWidths): ListSizes {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val styles = LineStyles.of(MaterialTheme.typography)
    val arrow = stringResource(R.string.set_row_drop_arrow)
    val drop = stringResource(R.string.set_row_drop)
    val highestEffort = stringResource(R.string.set_row_effort_mark, Effort.MAX)
    return remember(widths, density, styles.number, styles.start, measurer, arrow, drop, highestEffort) {
        val unitDensity = unitDensity(density)

        fun measure(
            text: String,
            style: TextStyle,
            at: Density = density,
        ): Int =
            if (text.isEmpty()) {
                0
            } else {
                measurer
                    .measure(
                        text,
                        style,
                        softWrap = false,
                        maxLines = 1,
                        density = at,
                    ).size.width
            }
        val longest = widths.longest
        with(density) {
            ListSizes(
                pieces =
                    LinePieces(
                        start = max(measure(WIDEST_SET_NUMBER, styles.start), measure(arrow, styles.arrow)),
                        first = measure(longest?.first?.number.orEmpty(), styles.number),
                        firstUnit =
                            max(
                                with(unitDensity) { widths.firstUnit.roundToPx() },
                                measure(longest?.first?.unit.orEmpty(), styles.unit, unitDensity),
                            ),
                        secondNumber =
                            max(
                                widths.secondNumber.roundToPx(),
                                measure(longest?.second?.number.orEmpty(), styles.number),
                            ),
                        secondUnit =
                            max(
                                with(unitDensity) { widths.secondUnit.roundToPx() },
                                measure(longest?.second?.unit.orEmpty(), styles.unit, unitDensity),
                            ),
                        mark =
                            if (widths.effort.value > 0f) {
                                maxOf(
                                    with(unitDensity) { widths.effort.roundToPx() },
                                    measure(highestEffort, styles.mark, unitDensity),
                                    if (widths.hasDrops) measure(drop, styles.mark, unitDensity) else 0,
                                )
                            } else {
                                0
                            },
                    ),
                normal = normalGaps(),
                tight = tightGaps(),
            )
        }
    }
}

/** The gaps of a value line as it always was. */
private fun Density.normalGaps() =
    LineGaps(
        startMin = Spacing.Xl.roundToPx(),
        afterStart = Spacing.Sm.roundToPx(),
        beforeSecond = Spacing.Md.roundToPx(),
        beforeUnit = Spacing.Xs.roundToPx(),
        beforeMark = Spacing.Xs.roundToPx(),
    )

/** The closed gaps: the set number only as wide as itself and 4 dp after it, 8 dp before value 2. */
private fun Density.tightGaps() =
    LineGaps(
        startMin = 0,
        afterStart = Spacing.Xs.roundToPx(),
        beforeSecond = Spacing.Sm.roundToPx(),
        beforeUnit = Spacing.Xs.roundToPx(),
        beforeMark = Spacing.Xs.roundToPx(),
    )

/** Lays out the pieces of a value line by [fitLine]; see [SetValueLine]. */
private class ValueLinePolicy(
    private val sizes: ListSizes,
    private val lineHeight: Int,
) : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val plan = plan(measurables, constraints.maxWidth.takeIf { constraints.hasBoundedWidth })
        val placeables =
            measurables.associate {
                it.piece to
                    it.measure(
                        Constraints(maxWidth = plan.allowed(it.piece)),
                    )
            }
        val lineHeights = plan.lineHeights { piece -> placeables[piece]?.height ?: 0 }
        val height = max(constraints.minHeight, lineHeights.sum())
        return layout(plan.width, height) {
            for ((piece, placeable) in placeables) {
                val line = plan.lineOf(piece)
                val top = lineHeights.take(line).sum()
                // Relative: x is from the start, so in a right-to-left layout the line mirrors like the rest of the row.
                placeable.placeRelative(plan.x(piece, placeable), top + (lineHeights[line] - placeable.height) / 2)
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = plan(measurables, 0).needed

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = plan(measurables, null).width

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = intrinsicHeight(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = intrinsicHeight(measurables, width)

    private fun intrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int {
        val plan = plan(measurables, width.takeIf { it != Constraints.Infinity })
        val byPiece = measurables.associateBy { it.piece }
        return plan.lineHeights { piece -> byPiece[piece]?.maxIntrinsicHeight(plan.allowed(piece)) ?: 0 }.sum()
    }

    /** How the pieces present are laid out in [available] px (null: as wide as they want). */
    private fun plan(
        measurables: List<IntrinsicMeasurable>,
        available: Int?,
    ): LinePlan {
        val own = measurables.associate { it.piece to it.maxIntrinsicWidth(Constraints.Infinity) }
        val present = own.keys
        val list = sizes.pieces

        // A piece of this row in a list's column: as wide as the column, or as itself if that is wider.
        fun column(
            piece: Piece,
            width: Int,
        ): Int? = own[piece]?.let { max(width, it) }
        val pieces =
            LinePieces(
                start = column(Piece.Start, list.start) ?: list.start,
                first = column(Piece.FirstNumber, list.first ?: 0),
                firstUnit = column(Piece.FirstUnit, list.firstUnit) ?: 0,
                secondNumber = column(Piece.SecondNumber, list.secondNumber) ?: list.secondNumber,
                secondUnit = column(Piece.SecondUnit, list.secondUnit) ?: 0,
                mark = column(Piece.Mark, list.mark) ?: 0,
            )
        val oneLine = LineFit(LineBreak.None, sizes.normal)
        val fit = if (available == null) oneLine else fitLine(available, pieces, sizes.normal, sizes.tight)
        return LinePlan(pieces, fit, available ?: pieces.width(oneLine), present, lineHeight)
    }
}

/**
 * Where each piece of a value line goes: [fit] for [pieces] in [width] px, with the pieces [present] in this row. The
 * columns are placed from the end, so the rows of a list line up: the mark, value 2's unit and number, value 1's unit,
 * and value 1's number end-aligned before it; the set number at the start of the first line. Every x is counted from
 * the start and placed relative to the layout direction.
 */
private class LinePlan(
    private val pieces: LinePieces,
    private val fit: LineFit,
    val width: Int,
    private val present: Set<Piece>,
    private val firstLineHeight: Int,
) {
    private val gaps = fit.gaps

    /** The width the pieces need laid out so. */
    val needed: Int = pieces.width(fit)
    private val markLeft = width - pieces.mark
    private val secondEnd = if (pieces.mark > 0) markLeft - gaps.beforeMark else width
    private val secondUnitLeft = secondEnd - pieces.secondUnit
    private val secondNumberRight = if (pieces.secondUnit > 0) secondUnitLeft - gaps.beforeUnit else secondEnd
    private val firstEnd =
        if (fit.breaks == LineBreak.None) secondNumberRight - pieces.secondNumber - gaps.beforeSecond else width
    private val firstUnitLeft = firstEnd - pieces.firstUnit
    private val firstNumberRight = if (pieces.firstUnit > 0) firstUnitLeft - gaps.beforeUnit else firstEnd

    /** The line of [piece]: lines without a piece of this row are left out, the first line excepted. */
    fun lineOf(piece: Piece): Int {
        val line = rawLine(piece)
        val emptyBefore = (1 until line).count { earlier -> present.none { rawLine(it) == earlier } }
        val firstEmpty = line > 0 && present.none { rawLine(it) == 0 }
        return line - emptyBefore - if (firstEmpty) 1 else 0
    }

    private fun rawLine(piece: Piece): Int =
        when (fit.breaks) {
            LineBreak.None -> {
                0
            }

            LineBreak.SecondValueBelow -> {
                if (piece.isSecond) 1 else 0
            }

            LineBreak.EachValueBelow -> {
                when {
                    piece == Piece.Start -> 0
                    piece.isSecond -> 2
                    else -> 1
                }
            }
        }

    /** The heights of the lines, each as high as its tallest piece ([height]), the first at least the row's line. */
    fun lineHeights(height: (Piece) -> Int): List<Int> {
        val count = present.maxOfOrNull { lineOf(it) }?.plus(1) ?: 1
        return List(count) { line ->
            val tallest = present.filter { lineOf(it) == line }.maxOfOrNull(height) ?: 0
            if (line == 0) max(firstLineHeight, tallest) else tallest
        }
    }

    /** The widest [piece] may be drawn: value 1's number only up to the space before its unit, the others freely. */
    fun allowed(piece: Piece): Int =
        if (piece == Piece.FirstNumber) {
            val lineStart =
                if (lineOf(Piece.FirstNumber) == lineOf(Piece.Start) &&
                    Piece.Start in present
                ) {
                    startPlace
                } else {
                    0
                }
            max(0, firstNumberRight - lineStart)
        } else {
            Constraints.Infinity
        }

    private val startPlace: Int get() = max(gaps.startMin, pieces.start + gaps.afterStart)

    fun x(
        piece: Piece,
        placeable: Placeable,
    ): Int =
        when (piece) {
            Piece.Start -> 0
            Piece.FirstNumber -> firstNumberRight - placeable.width
            Piece.FirstUnit -> firstUnitLeft
            Piece.SecondNumber -> secondNumberRight - placeable.width
            Piece.SecondUnit -> secondUnitLeft
            Piece.Mark -> width - placeable.width
        }

    private val Piece.isSecond: Boolean
        get() = this == Piece.SecondNumber || this == Piece.SecondUnit || this == Piece.Mark
}

private val IntrinsicMeasurable.piece: Piece
    get() = (parentData as LayoutIdParentData).layoutId as Piece

/** Units and marks are small type already: they follow the font size only up to this factor. */
internal const val MAX_UNIT_FONT_SCALE = 1.3f

/** [density] with the font size capped at [MAX_UNIT_FONT_SCALE], for units and marks. */
internal fun unitDensity(density: Density): Density =
    Density(density.density, density.fontScale.coerceAtMost(MAX_UNIT_FONT_SCALE))

private const val TABULAR_FIGURES = "tnum"

/** The widest set number a list is laid out for: two digits. */
private const val WIDEST_SET_NUMBER = "00"
