package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** The unit the values of a graph are in, named on the axis. */
enum class GraphUnit(
    val isDuration: Boolean = false,
) {
    KILOGRAMS,
    POUNDS,
    REPS,
    METRES,
    KILOMETRES,
    MILES,
    FEET,
    SECONDS(isDuration = true),
    KILOMETRES_PER_HOUR,
    MILES_PER_HOUR,

    /** Seconds per kilometre, shown as m:ss. */
    PACE_PER_KILOMETRE(isDuration = true),

    /** Seconds per mile, shown as m:ss. */
    PACE_PER_MILE(isDuration = true),
}

/**
 * One point of a graph: [x] is the day number (`LocalDate.toEpochDay`) of [date], or the rep count for Rep Maxes
 * (where [date] is the day the record was lifted); [value] is in the series' [GraphUnit] and already rounded for
 * display, so what is plotted is what is shown. [source] is what the value came from (one set, or the day's number
 * of sets); null for points not computed from sets (the body tracker's).
 */
data class GraphPoint(
    val x: Double,
    val value: Double,
    val date: LocalDate,
    val source: GraphPointSource? = null,
)

/**
 * The points of one metric of one exercise. [byReps] is true for Rep Maxes, whose x is a rep count instead of a
 * date. [lowerIsBetter] is true for Max Pace, whose axis is turned so that faster is higher.
 */
data class GraphSeries(
    val metric: GraphMetric,
    val unit: GraphUnit,
    val points: List<GraphPoint>,
    val byReps: Boolean = metric == GraphMetric.REP_MAXES,
    val lowerIsBetter: Boolean = metric == GraphMetric.MAX_PACE,
) {
    /** The least-squares line through [points], or null (see [TrendLine.of]). */
    val trend: TrendLine? get() = TrendLine.of(points)

    companion object {
        /**
         * The series of [metric] for the sets of one exercise of [type] dated inside [span] (PRG-03); the rules are
         * in `docs/calculations.md`, "Exercise graphs". Pure: [sets] may be of any dates and in any order,
         * [repCount] is only used by Weight for reps. [weightSystem] is the unit weights are shown in
         * ([WeightUnitRules.resolve]), [appSystem] decides speed and pace of distances entered in m or ft.
         * A metric that does not apply to [type] gives no points.
         */
        fun of(
            type: ExerciseType,
            sets: List<WorkoutSet>,
            metric: GraphMetric,
            span: DateSpan,
            repCount: Int,
            weightSystem: UnitSystem,
            appSystem: UnitSystem,
        ): GraphSeries {
            val inRange = if (metric.appliesTo(type)) span.filter(SetCounting.totals(sets)) else emptyList()
            val context = Context(type, inRange, repCount, weightSystem, appSystem)
            val points =
                if (metric == GraphMetric.REP_MAXES) {
                    repMaxes(inRange, weightSystem)
                } else {
                    inRange
                        .groupBy { it.date }
                        .toSortedMap()
                        .mapNotNull { (date, day) -> context.point(metric, date, day) }
                }
            return GraphSeries(metric, context.unit(metric), points)
        }

        private fun repMaxes(
            sets: List<WorkoutSet>,
            weightSystem: UnitSystem,
        ): List<GraphPoint> =
            PersonalRecords
                .actualRecords(sets)
                .filter { it.reps in GraphRepCounts.MIN..GraphRepCounts.MAX }
                .map {
                    GraphPoint(
                        it.reps.toDouble(),
                        UnitConverter.toDisplayWeight(it.set.weightKg, weightSystem),
                        it.set.date,
                        GraphPointSource.SingleSet(it.set),
                    )
                }
    }

    private class Context(
        val type: ExerciseType,
        val sets: List<WorkoutSet>,
        val repCount: Int,
        val weightSystem: UnitSystem,
        val appSystem: UnitSystem,
    ) {
        // The unit of the most recent set in the range, as the statistics do (docs: "Exercise statistics").
        private val mostRecent = sets.maxWithOrNull(PersonalRecords.earliestFirst)
        private val distanceUnit = mostRecent?.distanceUnit ?: DistanceUnit.defaultFor(appSystem)
        private val paceUnit = SetDetails.paceUnitFor(distanceUnit, appSystem)

        fun unit(metric: GraphMetric): GraphUnit =
            when (metric) {
                GraphMetric.ESTIMATED_ONE_REP_MAX,
                GraphMetric.MAX_WEIGHT,
                GraphMetric.WORKOUT_VOLUME,
                GraphMetric.WEIGHT_FOR_REPS,
                GraphMetric.REP_MAXES,
                -> {
                    if (weightSystem == UnitSystem.METRIC) GraphUnit.KILOGRAMS else GraphUnit.POUNDS
                }

                GraphMetric.WORKOUT_REPS, GraphMetric.MAX_REPS -> {
                    GraphUnit.REPS
                }

                GraphMetric.MAX_DISTANCE, GraphMetric.TOTAL_DISTANCE -> {
                    when (distanceUnit) {
                        DistanceUnit.METRES -> GraphUnit.METRES
                        DistanceUnit.KILOMETRES -> GraphUnit.KILOMETRES
                        DistanceUnit.MILES -> GraphUnit.MILES
                        DistanceUnit.FEET -> GraphUnit.FEET
                    }
                }

                GraphMetric.MAX_TIME, GraphMetric.TOTAL_TIME -> {
                    GraphUnit.SECONDS
                }

                GraphMetric.MAX_SPEED -> {
                    if (paceUnit == PaceUnit.KILOMETRE) GraphUnit.KILOMETRES_PER_HOUR else GraphUnit.MILES_PER_HOUR
                }

                GraphMetric.MAX_PACE -> {
                    if (paceUnit == PaceUnit.KILOMETRE) GraphUnit.PACE_PER_KILOMETRE else GraphUnit.PACE_PER_MILE
                }
            }

        /** The point of the day [date] with the sets [day], or null when no set of the day qualifies. */
        fun point(
            metric: GraphMetric,
            date: LocalDate,
            day: List<WorkoutSet>,
        ): GraphPoint? {
            val sourced = value(metric, day)?.takeIf { it.value > 0.0 } ?: return null
            return GraphPoint(date.toEpochDay().toDouble(), shown(metric, sourced.value), date, sourced.source)
        }

        // The day's value in stored units (kg, reps, metres, seconds, speed per hour, pace seconds) and its source.
        private fun value(
            metric: GraphMetric,
            day: List<WorkoutSet>,
        ): SourcedValue? =
            when (metric) {
                GraphMetric.WORKOUT_VOLUME,
                GraphMetric.WORKOUT_REPS,
                GraphMetric.TOTAL_DISTANCE,
                GraphMetric.TOTAL_TIME,
                -> {
                    total(metric, day)
                }

                GraphMetric.REP_MAXES -> {
                    null
                }

                else -> {
                    best(metric, day)
                }
            }

        // A total over the day: its source is the day's number of sets.
        private fun total(
            metric: GraphMetric,
            day: List<WorkoutSet>,
        ): SourcedValue? {
            val totals = WorkoutTotals.of(type, day)
            val value =
                when (metric) {
                    GraphMetric.WORKOUT_VOLUME -> totals.volumeKg
                    GraphMetric.WORKOUT_REPS -> totals.reps?.toDouble()
                    GraphMetric.TOTAL_DISTANCE -> totals.distanceMetres
                    else -> totals.durationSeconds?.toDouble()
                }
            return value?.let { SourcedValue(it, GraphPointSource.DaySets(SetCounting.count(day))) }
        }

        // The best set of the day: its source is that set (the earliest of equal ones).
        private fun best(
            metric: GraphMetric,
            day: List<WorkoutSet>,
        ): SourcedValue? =
            when (metric) {
                GraphMetric.ESTIMATED_ONE_REP_MAX -> bestOfDay(day) { OneRepMax.estimate(it.weightKg, it.reps) }
                GraphMetric.MAX_WEIGHT -> bestOfDay(day) { it.weightKg }
                GraphMetric.MAX_REPS -> bestOfDay(day) { it.reps }
                GraphMetric.WEIGHT_FOR_REPS -> bestOfDay(day) { set -> set.weightKg.takeIf { set.reps == repCount } }
                GraphMetric.MAX_DISTANCE -> bestOfDay(day) { it.distanceMetres }
                GraphMetric.MAX_TIME -> bestOfDay(day) { it.durationSeconds }
                GraphMetric.MAX_SPEED -> bestOfDay(day) { SetDetails.speedAndPaceIn(it, paceUnit)?.speed }
                else -> bestOfDay(day, lowest = true) { SetDetails.speedAndPaceIn(it, paceUnit)?.paceSeconds }
            }

        private fun shown(
            metric: GraphMetric,
            value: Double,
        ): Double =
            when (metric) {
                GraphMetric.ESTIMATED_ONE_REP_MAX,
                GraphMetric.MAX_WEIGHT,
                GraphMetric.WORKOUT_VOLUME,
                GraphMetric.WEIGHT_FOR_REPS,
                -> {
                    UnitConverter.toDisplayWeight(value, weightSystem)
                }

                GraphMetric.MAX_DISTANCE, GraphMetric.TOTAL_DISTANCE -> {
                    DistanceConversion.toDisplay(
                        value,
                        distanceUnit,
                    )
                }

                else -> {
                    value
                }
            }
    }
}

/** The rep counts of the "Weight for reps" metric and of Rep Maxes. */
object GraphRepCounts {
    const val MIN = 1
    const val MAX = 15
    const val FALLBACK = 5

    /**
     * The rep count the Graph tab starts with: the most frequent rep count (from [MIN] to [MAX]) among the sets with a
     * weight, the lower one of equally frequent counts; [FALLBACK] when there is none.
     */
    fun default(sets: List<WorkoutSet>): Int =
        SetCounting
            .bests(sets)
            .filter { it.weightKg > 0.0 && it.reps in MIN..MAX }
            .groupingBy { it.reps }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()
            ?.key ?: FALLBACK
}
