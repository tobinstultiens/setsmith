package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CalculatorMaximumTest {
    private fun set(
        id: Long,
        weightKg: Double,
        reps: Int,
    ) = WorkoutSet(id = id, exerciseId = 1, date = LocalDate.of(2026, 1, 1), weightKg = weightKg, reps = reps)

    @Test
    fun `the best estimate of the fixture bench press is 98_19 from 90 times 4`() {
        val best = CalculatorMaximum.bestEstimatedOneRepMaxKg(FixtureDataset.benchSets, repCap = 15)!!
        assertEquals(98.19, UnitConverter.toDisplayWeight(best, UnitSystem.METRIC), 0.0)
    }

    @Test
    fun `the rep cap limits which sets count for the estimate`() {
        val best = CalculatorMaximum.bestEstimatedOneRepMaxKg(FixtureDataset.benchSets, repCap = 3)!!
        assertEquals(95.30, UnitConverter.toDisplayWeight(best, UnitSystem.METRIC), 0.0)
    }

    @Test
    fun `the heaviest weight of the fixture bench press is 90, the squat 255 lb`() {
        assertEquals(90.0, CalculatorMaximum.heaviestWeightKg(FixtureDataset.benchSets)!!, 0.0)
        val squat = CalculatorMaximum.heaviestWeightKg(FixtureDataset.squatSets)!!
        assertEquals(255.0, UnitConverter.toDisplayWeight(squat, UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `the heaviest weight counts sets above the rep cap, the estimate does not`() {
        val sets = listOf(set(1, 100.0, 20), set(2, 60.0, 5))
        assertEquals(100.0, CalculatorMaximum.heaviestWeightKg(sets)!!, 0.0)
        assertEquals(
            60.0 / (1.0278 - 0.0278 * 5),
            CalculatorMaximum.bestEstimatedOneRepMaxKg(sets, repCap = 15)!!,
            1e-9,
        )
    }

    @Test
    fun `no sets, only bodyweight sets or sets without reps give no maximum`() {
        for (sets in listOf(emptyList(), listOf(set(1, 0.0, 12)), listOf(set(1, 80.0, 0)))) {
            assertNull(CalculatorMaximum.heaviestWeightKg(sets))
            assertNull(CalculatorMaximum.bestEstimatedOneRepMaxKg(sets, repCap = 15))
        }
    }
}
