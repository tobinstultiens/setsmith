package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.BreakdownCase
import io.github.tobinstultiens.setsmith.core.domain.fixture.ExpectedRow
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The breakdown of the analysis (PRG-06) against the hand-worked figures of [FixtureAnalysis]. */
class WorkoutBreakdownTest {
    private val sets = FixtureDataset.sets
    private val exercises = FixtureDataset.exercises

    private fun spanOf(case: BreakdownCase) = StatisticsPeriods.span(case.kind, case.day, case.weekStart, case.custom)

    private fun date(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    private fun assertFigures(
        message: String,
        expected: BreakdownFigures,
        actual: BreakdownFigures,
    ) {
        assertEquals("$message: workouts", expected.workouts, actual.workouts)
        assertEquals("$message: sets", expected.sets, actual.sets)
        assertEquals("$message: reps", expected.reps, actual.reps)
        assertEquals("$message: volume", expected.volumeKg, actual.volumeKg, DELTA)
    }

    private fun assertRow(
        message: String,
        expected: ExpectedRow,
        actual: BreakdownRow,
    ) {
        assertFigures(message, expected.figures, actual.figures)
        expected.shares?.let { shares ->
            assertEquals("$message: share of workouts", shares.workouts, actual.shares.workouts, DELTA)
            assertEquals("$message: share of sets", shares.sets, actual.shares.sets, DELTA)
            assertEquals("$message: share of reps", shares.reps, actual.shares.reps, DELTA)
            assertEquals("$message: share of volume", shares.volume, actual.shares.volume, DELTA)
        }
    }

    @Test
    fun `every case of the fixture gives its category rows and its total`() {
        FixtureAnalysis.cases.forEach { case ->
            val breakdown = WorkoutBreakdowns.byCategory(sets, exercises, spanOf(case))
            val total = case.total
            if (total == null || breakdown == null) {
                assertNull(case.name, breakdown)
                assertNull(case.name, total)
            } else {
                assertFigures("${case.name}, total", total, breakdown.total)
                assertEquals(case.name, case.categories.keys.sorted(), breakdown.rows.map { it.id })
                breakdown.rows.forEach {
                    assertRow(
                        "${case.name}, category ${it.id}",
                        case.categories.getValue(it.id),
                        it,
                    )
                }
            }
        }
    }

    @Test
    fun `every category of every case opens into its exercises, with the category as the total`() {
        FixtureAnalysis.cases.forEach { case ->
            case.exercises.forEach { (categoryId, expectedRows) ->
                val breakdown = WorkoutBreakdowns.byExercise(sets, exercises, categoryId, spanOf(case))
                assertNotNull("${case.name}, category $categoryId", breakdown)
                val category = case.categories.getValue(categoryId)
                assertFigures("${case.name}, category $categoryId total", category.figures, breakdown!!.total)
                assertEquals(expectedRows.keys.sorted(), breakdown.rows.map { it.id })
                breakdown.rows.forEach {
                    assertRow(
                        "${case.name}, exercise ${it.id}",
                        expectedRows.getValue(it.id),
                        it,
                    )
                }
            }
        }
    }

    @Test
    fun `a period without sets and a range that is back to front have no breakdown`() {
        assertNull(WorkoutBreakdowns.byCategory(sets, exercises, spanOf(FixtureAnalysis.monthJuly)))
        val inverted = DateSpan(date(9, 6), date(9, 1))
        assertNull(WorkoutBreakdowns.byCategory(sets, exercises, inverted))
        assertNull(WorkoutBreakdowns.byExercise(sets, exercises, FixtureAnalysis.strength.id, inverted))
    }

    @Test
    fun `a category without sets in the period has no exercise breakdown`() {
        val cardioOnly = DateSpan(date(11, 4), date(11, 4))
        assertNull(WorkoutBreakdowns.byExercise(sets, exercises, FixtureAnalysis.strength.id, cardioOnly))
        assertNotNull(WorkoutBreakdowns.byExercise(sets, exercises, FixtureAnalysis.cardio.id, cardioOnly))
    }

    @Test
    fun `the workouts of the categories add up to more than the total when a day has both`() {
        val breakdown = WorkoutBreakdowns.byCategory(sets, exercises, spanOf(FixtureAnalysis.year2026))!!
        assertEquals(51, breakdown.total.workouts)
        assertEquals(57, breakdown.rows.sumOf { it.figures.workouts })
        assertEquals(76, breakdown.rows.sumOf { it.figures.sets })
        assertEquals(778, breakdown.rows.sumOf { it.figures.reps })
    }

    @Test
    fun `rows are listed by the chosen figure, highest first, and equal figures by id`() {
        val year = spanOf(FixtureAnalysis.year2026)
        val categories = WorkoutBreakdowns.byCategory(sets, exercises, year)!!
        assertEquals(listOf(1L, 2L), categories.rowsBy(BreakdownMetric.WORKOUTS).map { it.id })
        assertEquals(listOf(2L, 1L), categories.rowsBy(BreakdownMetric.REPS).map { it.id })
        val strength = WorkoutBreakdowns.byExercise(sets, exercises, FixtureAnalysis.strength.id, year)!!
        // Sets: bench 24, squat 8, farmer walk 7, then weighted plank, push-ups and plank 4 each, shrugs 3.
        assertEquals(listOf(1L, 2L, 4L, 5L, 9L, 11L, 8L), strength.rowsBy(BreakdownMetric.SETS).map { it.id })
    }

    @Test
    fun `a week that spans two months is the same seven days from either month`() {
        val week = spanOf(FixtureAnalysis.weekSaturdayStart)
        assertEquals(DateSpan(date(8, 29), date(9, 4)), week)
        val whole = WorkoutBreakdowns.figuresOf(sets, exercises, week, AnalysisFilter.None)
        val inAugust =
            WorkoutBreakdowns.figuresOf(
                sets,
                exercises,
                DateSpan(date(8, 29), date(8, 31)),
                AnalysisFilter.None,
            )
        val inSeptember =
            WorkoutBreakdowns.figuresOf(
                sets,
                exercises,
                DateSpan(date(9, 1), date(9, 4)),
                AnalysisFilter.None,
            )
        assertEquals(3, inAugust.workouts)
        assertEquals(4, inSeptember.workouts)
        assertEquals(whole.workouts, inAugust.workouts + inSeptember.workouts)
        assertEquals(whole.sets, inAugust.sets + inSeptember.sets)
        assertEquals(whole.reps, inAugust.reps + inSeptember.reps)
        assertEquals(whole.volumeKg, inAugust.volumeKg + inSeptember.volumeKg, DELTA)
    }

    @Test
    fun `a week that spans two years is one week`() {
        val bench = Exercise(1, "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
        val run = Exercise(2, "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
        val days =
            listOf(
                WorkoutSet(exerciseId = 1, date = LocalDate.of(2026, 12, 31), weightKg = 100.0, reps = 5),
                WorkoutSet(exerciseId = 2, date = LocalDate.of(2027, 1, 1), distanceMetres = 5000.0),
                WorkoutSet(exerciseId = 1, date = LocalDate.of(2027, 1, 2), weightKg = 105.0, reps = 3),
                WorkoutSet(exerciseId = 1, date = LocalDate.of(2027, 1, 4), weightKg = 105.0, reps = 3),
            )
        val week = StatisticsPeriods.span(StatisticsPeriodKind.WEEK, LocalDate.of(2027, 1, 1), WeekStart.MONDAY)
        assertEquals(DateSpan(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3)), week)
        val breakdown = WorkoutBreakdowns.byCategory(days, listOf(bench, run), week)!!
        // Bench: 100 x 5 and 105 x 3 = 500 + 315 kg; the set of 4 January is in the next week.
        assertFigures("week over New Year", BreakdownFigures(3, 3, 8, 815.0), breakdown.total)
        assertEquals(listOf(1L, 2L), breakdown.rows.map { it.id })
    }

    @Test
    fun `volume counts weight and reps exercises only and reps count every exercise that has reps`() {
        val jumps = Exercise(1, "Jumps", categoryId = 1, type = ExerciseType.REPS_AND_DISTANCE)
        val shrugs = Exercise(2, "Shrugs", categoryId = 1, type = ExerciseType.WEIGHT)
        val walk = Exercise(3, "Walk", categoryId = 1, type = ExerciseType.WEIGHT_AND_DISTANCE)
        val day = LocalDate.of(2026, 3, 1)
        val figures =
            WorkoutBreakdowns.figuresOf(
                listOf(
                    WorkoutSet(exerciseId = 1, date = day, reps = 12, distanceMetres = 100.0),
                    WorkoutSet(exerciseId = 2, date = day, weightKg = 120.0),
                    WorkoutSet(exerciseId = 3, date = day, weightKg = 40.0, distanceMetres = 50.0),
                ),
                listOf(jumps, shrugs, walk),
            )
        assertEquals(BreakdownFigures(workouts = 1, sets = 3, reps = 12, volumeKg = 0.0), figures)
    }

    @Test
    fun `a share is zero when the total of the figure is zero`() {
        val breakdown = WorkoutBreakdowns.byCategory(sets, exercises, spanOf(FixtureAnalysis.customOctober))!!
        val cardio = breakdown.rows.first { it.id == FixtureAnalysis.cardio.id }
        assertEquals(0.0, cardio.shares.of(BreakdownMetric.VOLUME), 0.0)
        assertTrue(cardio.shares.of(BreakdownMetric.REPS) > 0.0)
    }

    private companion object {
        const val DELTA = 1e-9
    }
}
