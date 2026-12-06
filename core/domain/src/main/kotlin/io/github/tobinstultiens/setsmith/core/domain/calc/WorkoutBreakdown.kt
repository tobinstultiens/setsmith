package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** The four figures the analysis (PRG-06) breaks training down by. */
enum class BreakdownMetric {
    WORKOUTS,
    SETS,
    REPS,
    VOLUME,
}

/**
 * The four figures of a group of sets: [workouts] is the number of days with at least one set, [sets] the number of
 * sets, [reps] the sum of the reps of the exercises that record reps, [volumeKg] the sum of weight times reps of
 * the weight-and-reps exercises in kilograms.
 */
data class BreakdownFigures(
    val workouts: Int,
    val sets: Int,
    val reps: Int,
    val volumeKg: Double,
) {
    /** The figure of [metric]; the volume is in kilograms. */
    fun value(metric: BreakdownMetric): Double =
        when (metric) {
            BreakdownMetric.WORKOUTS -> workouts.toDouble()
            BreakdownMetric.SETS -> sets.toDouble()
            BreakdownMetric.REPS -> reps.toDouble()
            BreakdownMetric.VOLUME -> volumeKg
        }

    /** True when there is not a single set behind the figures. */
    val isEmpty: Boolean get() = sets == 0

    companion object {
        val Zero = BreakdownFigures(workouts = 0, sets = 0, reps = 0, volumeKg = 0.0)
    }
}

/** The share, in percent rounded to one decimal, of each of the four figures of one row in the total. */
data class BreakdownShares(
    val workouts: Double,
    val sets: Double,
    val reps: Double,
    val volume: Double,
) {
    fun of(metric: BreakdownMetric): Double =
        when (metric) {
            BreakdownMetric.WORKOUTS -> workouts
            BreakdownMetric.SETS -> sets
            BreakdownMetric.REPS -> reps
            BreakdownMetric.VOLUME -> volume
        }
}

/** One category (or one exercise) of a [Breakdown]: its [id], its [figures] and its [shares] of the total. */
data class BreakdownRow(
    val id: Long,
    val figures: BreakdownFigures,
    val shares: BreakdownShares,
)

/**
 * The breakdown of a period: the [total] and one [rows] entry per category (or per exercise of a category) that has
 * sets in it. Documented in `docs/calculations.md`, "Analysis".
 */
data class Breakdown(
    val total: BreakdownFigures,
    val rows: List<BreakdownRow>,
) {
    /** The rows with the highest figure of [metric] first; equal figures by id. */
    fun rowsBy(metric: BreakdownMetric): List<BreakdownRow> =
        rows.sortedWith(compareByDescending<BreakdownRow> { it.figures.value(metric) }.thenBy { it.id })
}

/** Which sets the analysis looks at: all, those of one category, or those of one exercise (it wins over the category). */
data class AnalysisFilter(
    val categoryId: Long? = null,
    val exerciseId: Long? = null,
) {
    fun matches(exercise: Exercise): Boolean =
        when {
            exerciseId != null -> exercise.id == exerciseId
            categoryId != null -> exercise.categoryId == categoryId
            else -> true
        }

    companion object {
        val None = AnalysisFilter()
    }
}

/** The rules behind the breakdown of workouts, sets, reps and volume (PRG-06). */
object WorkoutBreakdowns {
    private const val PERCENT = 100.0
    private const val SHARE_DECIMALS = 1

    /**
     * The figures of [sets] (of any dates, any exercises of [exercises]; a set of an unknown exercise adds nothing).
     * A workout is a day with at least one set, so a day with sets of two exercises is one workout. Planned sets
     * count nowhere and a set with its drops is one set; the drops' reps and volume count ([SetCounting]).
     */
    fun figuresOf(
        sets: List<WorkoutSet>,
        exercises: List<Exercise>,
    ): BreakdownFigures {
        val types = exercises.associate { it.id to it.type }
        val known = SetCounting.totals(sets).filter { it.exerciseId in types }
        if (known.isEmpty()) return BreakdownFigures.Zero
        val reps = known.filter { types.getValue(it.exerciseId).hasReps }.sumOf { it.reps }
        val volume =
            known
                .filter { types.getValue(it.exerciseId).let { type -> type.hasWeight && type.hasReps } }
                .sumOf { it.weightKg * it.reps }
        return BreakdownFigures(
            workouts = known.map { it.date }.distinct().size,
            sets = SetCounting.count(known),
            reps = reps,
            volumeKg = volume.roundedTo(UnitConverter.STORED_DECIMALS),
        )
    }

    /** The figures of the sets inside [span] of the exercises [filter] lets through; zero when there are none. */
    fun figuresOf(
        sets: List<WorkoutSet>,
        exercises: List<Exercise>,
        span: DateSpan,
        filter: AnalysisFilter,
    ): BreakdownFigures = figuresOf(span.filter(sets), exercises.filter { filter.matches(it) })

    /**
     * The breakdown of the sets dated inside [span] per category; null when there are none (an empty state, not
     * zeros). The total is over all sets, so the shares of the workouts need not add up to 100 percent: a day with
     * sets of two categories is a workout of each and one of the total.
     */
    fun byCategory(
        sets: List<WorkoutSet>,
        exercises: List<Exercise>,
        span: DateSpan,
    ): Breakdown? = breakdown(span.filter(sets), exercises) { it.categoryId }

    /**
     * The same breakdown for the exercises of the category [categoryId]: the total is that of the category, so the
     * shares are those of the category's training; null when the category has no sets in [span].
     */
    fun byExercise(
        sets: List<WorkoutSet>,
        exercises: List<Exercise>,
        categoryId: Long,
        span: DateSpan,
    ): Breakdown? = breakdown(span.filter(sets), exercises.filter { it.categoryId == categoryId }) { it.id }

    private fun breakdown(
        inSpan: List<WorkoutSet>,
        exercises: List<Exercise>,
        groupOf: (Exercise) -> Long,
    ): Breakdown? {
        val total = figuresOf(inSpan, exercises)
        if (total.isEmpty) return null
        val groups = exercises.associate { it.id to groupOf(it) }
        val rows =
            inSpan
                .filter { it.exerciseId in groups }
                .groupBy { groups.getValue(it.exerciseId) }
                .map { (id, groupSets) ->
                    val figures = figuresOf(groupSets, exercises)
                    BreakdownRow(id, figures, shares(figures, total))
                }.sortedBy { it.id }
        return Breakdown(total, rows)
    }

    private fun shares(
        figures: BreakdownFigures,
        total: BreakdownFigures,
    ) = BreakdownShares(
        workouts = percent(figures.workouts.toDouble(), total.workouts.toDouble()),
        sets = percent(figures.sets.toDouble(), total.sets.toDouble()),
        reps = percent(figures.reps.toDouble(), total.reps.toDouble()),
        volume = percent(figures.volumeKg, total.volumeKg),
    )

    private fun percent(
        part: Double,
        whole: Double,
    ): Double = if (whole <= 0.0) 0.0 else (part / whole * PERCENT).roundedTo(SHARE_DECIMALS)
}
