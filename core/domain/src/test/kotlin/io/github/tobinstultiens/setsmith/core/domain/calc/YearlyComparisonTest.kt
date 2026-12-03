package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureAnalysis
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The yearly comparison (PRG-06) against the hand-worked months of [FixtureAnalysis]. */
class YearlyComparisonTest {
    private val sets = FixtureDataset.sets
    private val exercises = FixtureDataset.exercises

    private fun assertMonths(
        expected: List<BreakdownFigures>,
        actual: List<BreakdownFigures>,
    ) {
        assertEquals(12, actual.size)
        expected.forEachIndexed { index, month ->
            assertEquals("month ${index + 1}: workouts", month.workouts, actual[index].workouts)
            assertEquals("month ${index + 1}: sets", month.sets, actual[index].sets)
            assertEquals("month ${index + 1}: reps", month.reps, actual[index].reps)
            assertEquals("month ${index + 1}: volume", month.volumeKg, actual[index].volumeKg, 1e-9)
        }
    }

    @Test
    fun `every month of the year over all training matches the fixture`() {
        val comparison = YearlyComparisons.of(sets, exercises, listOf(2026), AnalysisFilter.None)
        assertEquals(listOf(2026), comparison.years.map { it.year })
        assertMonths(FixtureAnalysis.months2026, comparison.years.single().months)
        assertFalse(comparison.isEmpty)
    }

    @Test
    fun `the figures of a year are the sum of its months`() {
        val total =
            YearlyComparisons
                .of(sets, exercises, listOf(2026), AnalysisFilter.None)
                .years
                .single()
                .total
        assertEquals(BreakdownFigures(workouts = 51, sets = 76, reps = 778, volumeKg = 14485.1764), total)
    }

    @Test
    fun `limited to a category only its sets are counted`() {
        val filter = AnalysisFilter(categoryId = FixtureAnalysis.cardio.id)
        val comparison = YearlyComparisons.of(sets, exercises, listOf(2026), filter)
        assertMonths(FixtureAnalysis.cardioMonths2026, comparison.years.single().months)
    }

    @Test
    fun `limited to an exercise only its sets are counted`() {
        val filter = AnalysisFilter(exerciseId = FixtureDataset.benchPress.id)
        val comparison = YearlyComparisons.of(sets, exercises, listOf(2026), filter)
        assertMonths(FixtureAnalysis.benchMonths2026, comparison.years.single().months)
    }

    @Test
    fun `an exercise wins over a category when both are given`() {
        val filter = AnalysisFilter(categoryId = FixtureAnalysis.cardio.id, exerciseId = FixtureDataset.benchPress.id)
        val comparison = YearlyComparisons.of(sets, exercises, listOf(2026), filter)
        assertMonths(FixtureAnalysis.benchMonths2026, comparison.years.single().months)
    }

    @Test
    fun `several years are listed oldest first, each once, and a year without sets is all zeros`() {
        val lastYear = sets.map { it.copy(date = it.date.minusYears(1)) }
        val comparison =
            YearlyComparisons.of(
                sets + lastYear,
                exercises,
                listOf(2027, 2026, 2025, 2026),
                AnalysisFilter.None,
            )
        assertEquals(listOf(2025, 2026, 2027), comparison.years.map { it.year })
        assertMonths(FixtureAnalysis.months2026, comparison.years[0].months)
        assertMonths(FixtureAnalysis.months2026, comparison.years[1].months)
        assertMonths(List(12) { BreakdownFigures.Zero }, comparison.years[2].months)
        assertFalse(comparison.isEmpty)
    }

    @Test
    fun `years or filters without a set are empty`() {
        assertTrue(YearlyComparisons.of(sets, exercises, listOf(2024, 2025), AnalysisFilter.None).isEmpty)
        assertTrue(YearlyComparisons.of(emptyList<WorkoutSet>(), exercises, listOf(2026), AnalysisFilter.None).isEmpty)
        val missing = AnalysisFilter(exerciseId = 999)
        assertTrue(YearlyComparisons.of(sets, exercises, listOf(2026), missing).isEmpty)
    }
}
