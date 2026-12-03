package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import java.time.LocalDate

/** One point of the duration graph: the [date] of a workout that has a finished time and how long it took. */
data class DurationPoint(
    val date: LocalDate,
    val seconds: Long,
)

/** The workout durations of a range and their [averageSeconds] (whole seconds). */
data class DurationSeries(
    val points: List<DurationPoint>,
    val averageSeconds: Long,
)

/** The rules behind the workout duration graph (PRG-06); documented in `docs/calculations.md`, "Analysis". */
object WorkoutDurationSeries {
    /**
     * One point per entry of [durations] (the finished workout times, one per day) dated inside [span], by date;
     * null when there is none (an empty state). The average is the sum divided by the number of points, rounded
     * half up to a whole second. A duration of zero seconds is a point like any other.
     */
    fun of(
        durations: List<WorkoutDuration>,
        span: DateSpan,
    ): DurationSeries? {
        val points =
            durations
                .filter { it.date in span }
                .sortedBy { it.date }
                .map { DurationPoint(it.date, it.duration.seconds.coerceAtLeast(0)) }
        if (points.isEmpty()) return null
        val count = points.size.toLong()
        return DurationSeries(points, (points.sumOf { it.seconds } * 2 + count) / (2 * count))
    }
}
