package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The ordinary least-squares straight line through points (PRG-03): `y = intercept + slope * x`. [x] is the day
 * number (`LocalDate.toEpochDay`) for a graph over time and the rep count for Rep Maxes.
 */
data class TrendLine(
    val slope: Double,
    val intercept: Double,
) {
    fun valueAt(x: Double): Double = intercept + slope * x

    companion object {
        /**
         * The line through [points], or null when there is none: fewer than two points, or all points at the same x
         * (a vertical line is no function of x). Works on x relative to the mean, so epoch-day numbers do not lose
         * precision.
         */
        fun of(points: List<GraphPoint>): TrendLine? {
            if (points.size < 2) return null
            val meanX = points.sumOf { it.x } / points.size
            val meanY = points.sumOf { it.value } / points.size
            val sxx = points.sumOf { (it.x - meanX) * (it.x - meanX) }
            if (sxx == 0.0) return null
            val sxy = points.sumOf { (it.x - meanX) * (it.value - meanY) }
            val slope = sxy / sxx
            return TrendLine(slope, meanY - slope * meanX)
        }
    }
}
