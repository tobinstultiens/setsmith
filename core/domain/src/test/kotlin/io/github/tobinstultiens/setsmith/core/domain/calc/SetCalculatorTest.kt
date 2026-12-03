package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetCalculatorTest {
    @Test
    fun `the table lists 50 to 100 percent in steps of 5`() {
        val rows = SetCalculator.rows(100.0, RoundingStep.NONE)
        assertEquals((50..100 step 5).map { it.toDouble() }, rows.map { it.percent })
        assertEquals(11, rows.size)
        assertEquals(listOf(50.0, 55.0, 60.0, 65.0, 70.0, 75.0, 80.0, 85.0, 90.0, 95.0, 100.0), rows.map { it.weight })
    }

    @Test
    fun `100 at 75 percent is 75 whatever the unit, the calculation never converts`() {
        assertEquals(75.0, SetCalculator.weightAt(100.0, 75.0, RoundingStep.NONE), 0.0)
        assertEquals(75.0, SetCalculator.rows(100.0, RoundingStep.NONE).first { it.percent == 75.0 }.weight, 0.0)
    }

    @Test
    fun `rows of an awkward maximum are shown with two decimals`() {
        // 73.26 x 0.65 = 47.619, x 0.85 = 62.271
        assertEquals(47.62, SetCalculator.weightAt(73.26, 65.0, RoundingStep.NONE), 0.0)
        assertEquals(62.27, SetCalculator.weightAt(73.26, 85.0, RoundingStep.NONE), 0.0)
    }

    @Test
    fun `rows follow the rounding choice`() {
        val rows = SetCalculator.rows(73.26, RoundingStep.FIVE).associate { it.percent to it.weight }
        assertEquals(35.0, rows.getValue(50.0), 0.0) // 36.63
        assertEquals(50.0, rows.getValue(70.0), 0.0) // 51.282
        assertEquals(75.0, rows.getValue(100.0), 0.0) // 73.26
        val tens = SetCalculator.rows(73.26, RoundingStep.TEN).associate { it.percent to it.weight }
        assertEquals(40.0, tens.getValue(55.0), 0.0) // 40.293
        val halves = SetCalculator.rows(73.26, RoundingStep.TWO_AND_A_HALF).associate { it.percent to it.weight }
        assertEquals(37.5, halves.getValue(50.0), 0.0) // 36.63
    }

    @Test
    fun `a half result is rounded up`() {
        // 85 x 0.75 = 63.75, which is half way between 62.5 and 65 for steps of 2.5.
        assertEquals(65.0, SetCalculator.weightAt(85.0, 75.0, RoundingStep.TWO_AND_A_HALF), 0.0)
        // 25 x 0.9 = 22.5, half way between 20 and 25 for steps of 5.
        assertEquals(25.0, SetCalculator.weightAt(25.0, 90.0, RoundingStep.FIVE), 0.0)
    }

    @Test
    fun `no maximum gives no rows`() {
        assertTrue(SetCalculator.rows(0.0, RoundingStep.NONE).isEmpty())
        assertTrue(SetCalculator.rows(-5.0, RoundingStep.FIVE).isEmpty())
    }

    @Test
    fun `the custom percentage may be 1 to 200 with decimals`() {
        assertTrue(SetCalculator.isValidCustomPercent(1.0))
        assertTrue(SetCalculator.isValidCustomPercent(200.0))
        assertTrue(SetCalculator.isValidCustomPercent(87.5))
        assertFalse(SetCalculator.isValidCustomPercent(0.99))
        assertFalse(SetCalculator.isValidCustomPercent(200.01))
        assertFalse(SetCalculator.isValidCustomPercent(0.0))
        assertFalse(SetCalculator.isValidCustomPercent(-10.0))
        assertEquals(150.0, SetCalculator.weightAt(100.0, 150.0, RoundingStep.NONE), 0.0)
        assertEquals(87.5, SetCalculator.weightAt(100.0, 87.5, RoundingStep.NONE), 0.0)
        assertEquals(1.0, SetCalculator.weightAt(100.0, 1.0, RoundingStep.NONE), 0.0)
    }
}
