package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.YearMonth

/** The figures of the twelve months of one [year], January first. */
data class YearMonths(
    val year: Int,
    val months: List<BreakdownFigures>,
) {
    /**
     * The figures of the whole year: the sum of the months. A day lies in one month, so the workouts of the months
     * add up to the year's.
     */
    val total: BreakdownFigures
        get() =
            BreakdownFigures(
                workouts = months.sumOf { it.workouts },
                sets = months.sumOf { it.sets },
                reps = months.sumOf { it.reps },
                volumeKg = months.sumOf { it.volumeKg }.roundedTo(UnitConverter.STORED_DECIMALS),
            )
}

/** The yearly comparison (PRG-06): the monthly figures of each chosen year, oldest year first. */
data class YearlyComparison(
    val years: List<YearMonths>,
) {
    /** True when no chosen year has a set (an empty state, not a chart of zeros). */
    val isEmpty: Boolean get() = years.all { year -> year.months.all { it.isEmpty } }
}

/** The rules behind the yearly comparison; documented in `docs/calculations.md`, "Analysis". */
object YearlyComparisons {
    private const val MONTHS_PER_YEAR = 12

    /**
     * The twelve monthly figures of every year in [years] (each once, oldest first) over the sets of the exercises
     * [filter] lets through. A month without sets has zero figures; [sets] may be of any dates and in any order.
     */
    fun of(
        sets: List<WorkoutSet>,
        exercises: List<Exercise>,
        years: Collection<Int>,
        filter: AnalysisFilter,
    ): YearlyComparison {
        val allowed = exercises.filter { filter.matches(it) }
        val byMonth = sets.groupBy { YearMonth.from(it.date) }
        return YearlyComparison(
            years.distinct().sorted().map { year ->
                YearMonths(
                    year,
                    (1..MONTHS_PER_YEAR).map { month ->
                        WorkoutBreakdowns.figuresOf(byMonth[YearMonth.of(year, month)].orEmpty(), allowed)
                    },
                )
            },
        )
    }
}

val   brokenForCiProof =   1
