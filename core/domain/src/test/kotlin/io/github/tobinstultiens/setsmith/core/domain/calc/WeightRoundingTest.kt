package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightRoundingTest {
    private fun round(
        value: Double,
        rounding: RoundingStep,
    ) = WeightRounding.round(value, rounding)

    @Test
    fun `no rounding shows two decimals, half up`() {
        assertEquals(73.26, round(73.2555, RoundingStep.NONE), 0.0)
        assertEquals(44.8, round(44.800000000000004, RoundingStep.NONE), 0.0)
        assertEquals(1.01, round(1.005, RoundingStep.NONE), 0.0)
        assertEquals(60.0, round(60.0, RoundingStep.NONE), 0.0)
    }

    @Test
    fun `steps of 2_5 go to the nearest multiple and halves go up`() {
        assertEquals(50.0, round(50.9, RoundingStep.TWO_AND_A_HALF), 0.0)
        assertEquals(52.5, round(51.3, RoundingStep.TWO_AND_A_HALF), 0.0)
        // 51.25 is exactly half way between 50 and 52.5 (kg), and so is 51.25 lb.
        assertEquals(52.5, round(51.25, RoundingStep.TWO_AND_A_HALF), 0.0)
        assertEquals(52.5, round(53.74, RoundingStep.TWO_AND_A_HALF), 0.0)
        assertEquals(55.0, round(53.75, RoundingStep.TWO_AND_A_HALF), 0.0)
        assertEquals(0.0, round(1.2, RoundingStep.TWO_AND_A_HALF), 0.0)
        assertEquals(2.5, round(1.25, RoundingStep.TWO_AND_A_HALF), 0.0)
    }

    @Test
    fun `steps of 5 go to the nearest multiple and halves go up`() {
        assertEquals(70.0, round(72.4, RoundingStep.FIVE), 0.0)
        assertEquals(75.0, round(72.5, RoundingStep.FIVE), 0.0)
        assertEquals(5.0, round(2.5, RoundingStep.FIVE), 0.0)
        // In pounds the same numbers apply: 227.5 lb is half way between 225 and 230.
        assertEquals(230.0, round(227.5, RoundingStep.FIVE), 0.0)
        assertEquals(225.0, round(227.49, RoundingStep.FIVE), 0.0)
    }

    @Test
    fun `steps of 10 go to the nearest multiple and halves go up`() {
        assertEquals(70.0, round(74.99, RoundingStep.TEN), 0.0)
        assertEquals(80.0, round(75.0, RoundingStep.TEN), 0.0)
        assertEquals(10.0, round(5.0, RoundingStep.TEN), 0.0)
        // 135 lb is half way between 130 and 140.
        assertEquals(140.0, round(135.0, RoundingStep.TEN), 0.0)
        assertEquals(130.0, round(134.99, RoundingStep.TEN), 0.0)
    }

    @Test
    fun `a result that is already a multiple stays and zero stays zero`() {
        for (step in RoundingStep.entries) assertEquals(0.0, round(0.0, step), 0.0)
        assertEquals(100.0, round(100.0, RoundingStep.TEN), 0.0)
        assertEquals(102.5, round(102.5, RoundingStep.TWO_AND_A_HALF), 0.0)
    }
}
