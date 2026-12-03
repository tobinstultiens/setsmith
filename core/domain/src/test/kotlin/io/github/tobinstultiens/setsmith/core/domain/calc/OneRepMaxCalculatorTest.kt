package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OneRepMaxCalculatorTest {
    private fun result(
        weight: Double,
        reps: Int,
        rounding: RoundingStep = RoundingStep.NONE,
    ) = OneRepMaxCalculator.result(weight, reps, rounding)!!

    @Test
    fun `59 times 8 gives 73_26 and 32 times 12 gives 44_8 as confirmed in the reference app`() {
        assertEquals(73.26, result(59.0, 8).oneRepMax, 0.0)
        assertEquals(44.8, result(32.0, 12).oneRepMax, 0.0)
    }

    @Test
    fun `one rep gives the weight itself`() {
        assertEquals(100.0, result(100.0, 1).oneRepMax, 0.0)
    }

    @Test
    fun `the table is 2RM to 15RM and matches the estimated records of the fixture dataset`() {
        val result = result(90.0, 4)
        assertEquals(98.19, result.oneRepMax, 0.0)
        assertEquals((2..15).toList(), result.table.map { it.reps })
        assertEquals(FixtureDataset.benchEstimatedKg.drop(1), result.table.map { it.weightKg })
    }

    @Test
    fun `reps above 15 still give an estimate by Epley, and the table stops at 15RM`() {
        val result = result(70.0, 16)
        assertEquals(107.33, result.oneRepMax, 0.0)
        assertEquals(15, result.table.last().reps)
    }

    @Test
    fun `reps are capped where the input stops`() {
        assertEquals(result(10.0, OneRepMaxCalculator.MAX_REPS).oneRepMax, result(10.0, 5_000).oneRepMax, 0.0)
    }

    @Test
    fun `no weight or no reps gives no result`() {
        assertNull(OneRepMaxCalculator.result(0.0, 8, RoundingStep.NONE))
        assertNull(OneRepMaxCalculator.result(60.0, 0, RoundingStep.NONE))
        assertNull(OneRepMaxCalculator.result(-1.0, 8, RoundingStep.NONE))
    }

    @Test
    fun `rounding applies to the estimate and to every table row`() {
        val result = result(59.0, 8, RoundingStep.TWO_AND_A_HALF)
        assertEquals(72.5, result.oneRepMax, 0.0) // 73.2555
        assertEquals(70.0, result.table.first { it.reps == 2 }.weightKg, 0.0) // 70.9
        assertEquals(65.0, result.table.first { it.reps == 5 }.weightKg, 0.0) // 65.11
        assertEquals(true, result.table.all { it.weightKg % 2.5 == 0.0 })
    }
}
