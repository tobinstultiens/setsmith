package io.github.tobinstultiens.setsmith.core.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/**
 * Where the label of a reference line goes (pure geometry, so that it can be tested without drawing).
 *
 * The label sits beside the line, never on it. The first choice is the right end of the line, above it; then the right
 * end below it; then both sides again, moved left in steps of a quarter of the label's width. The first place inside
 * the plot whose box, widened by the clearance on every side, touches none of the obstacles (the data line, its
 * points, the trend line) is taken. Where the data leaves no such place (a line that zigzags across the whole plot),
 * the label goes above the plot area at its right end, which is outside the data; a chart without room there keeps the
 * first choice.
 */
object ReferenceLabelPlacement {
    private const val STEPS_PER_WIDTH = 4

    /** The top left corner of a label of [width] by [height] for a line at [lineY], [gap] away from it. */
    fun topLeft(
        plot: Rect,
        lineY: Float,
        width: Float,
        height: Float,
        gap: Float,
        obstacles: List<Segment>,
        clearance: Float,
    ): Offset {
        val rightX = maxOf(plot.left, plot.right - width)
        val step = maxOf(1f, width / STEPS_PER_WIDTH)
        val xs =
            generateSequence(rightX) { (it - step).takeIf { next -> next > plot.left - step } }
                .map { maxOf(it, plot.left) }
                .distinct()
                .toList()
        val above = lineY - gap - height
        val below = lineY + gap
        val candidates =
            xs
                .flatMap { x -> listOf(Offset(x, above), Offset(x, below)) }
                .filter { it.y >= plot.top && it.y + height <= plot.bottom }
        val free =
            candidates.firstOrNull { at ->
                val box = Rect(at.x, at.y, at.x + width, at.y + height).inflate(clearance)
                obstacles.none { it.touches(box) }
            }
        val outside = Offset(rightX, plot.top - gap - height).takeIf { it.y >= 0f }
        return free ?: outside ?: candidates.firstOrNull() ?: Offset(rightX, if (above >= plot.top) above else below)
    }

    /** The place for the label of [spec]'s reference line on [layout]: the data and the trend line are the obstacles. */
    fun forChart(
        spec: LineChartSpec,
        layout: LineChartLayout,
        width: Float,
        height: Float,
        gap: Float,
        clearance: Float,
    ): Offset {
        val trend = spec.trend?.let { (from, to) -> listOf(Segment(layout.position(from), layout.position(to))) }
        return topLeft(
            plot = layout.plot,
            lineY = layout.yPx(spec.referenceY ?: 0.0),
            width = width,
            height = height,
            gap = gap,
            obstacles = obstacles(spec.points.map { layout.position(it) }, trend.orEmpty()),
            clearance = clearance,
        )
    }

    /** The segments of a line through [points] (a single point is a segment of length zero) and of [extra] lines. */
    fun obstacles(
        points: List<Offset>,
        extra: List<Segment> = emptyList(),
    ): List<Segment> = points.zipWithNext { a, b -> Segment(a, b) }.ifEmpty { points.map { Segment(it, it) } } + extra
}

/** A straight piece of a drawn line, from [from] to [to] (equal for a single point). */
data class Segment(
    val from: Offset,
    val to: Offset,
) {
    /** Whether the segment touches [box] (Liang-Barsky clipping of the segment's parameter range 0 to 1). */
    fun touches(box: Rect): Boolean {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val range =
            (0f to 1f)
                .clip(-dx, from.x - box.left)
                ?.clip(dx, box.right - from.x)
                ?.clip(-dy, from.y - box.top)
                ?.clip(dy, box.bottom - from.y)
        return range != null
    }

    // Narrows the range to what satisfies p * t <= q; null when nothing is left.
    private fun Pair<Float, Float>.clip(
        p: Float,
        q: Float,
    ): Pair<Float, Float>? {
        val t = if (p == 0f) 0f else q / p
        val narrowed =
            when {
                p == 0f -> this.takeIf { q >= 0f }
                p < 0f -> maxOf(first, t) to second
                else -> first to minOf(second, t)
            }
        return narrowed?.takeIf { it.first <= it.second }
    }
}
