package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class SteppingTest {
    @Test
    fun `steps up and down by the increment`() {
        assertEquals(82.5, Stepping.step(80.0, 2.5), 0.0)
        assertEquals(77.5, Stepping.step(80.0, -2.5), 0.0)
        assertEquals(9.0, Stepping.step(8.0, 1.0), 0.0)
    }

    @Test
    fun `distance steps depend on the unit and never go below zero`() {
        assertEquals(1.0, Stepping.step(0.5, Stepping.distanceIncrement(DistanceUnit.KILOMETRES)), 0.0)
        assertEquals(0.0, Stepping.step(0.25, -Stepping.distanceIncrement(DistanceUnit.MILES)), 0.0)
        assertEquals(60.0, Stepping.step(50.0, Stepping.distanceIncrement(DistanceUnit.METRES)), 0.0)
        assertEquals(0.0, Stepping.step(5.0, -Stepping.distanceIncrement(DistanceUnit.FEET)), 0.0)
        assertEquals(1.0, Stepping.REPS_INCREMENT, 0.0)
    }

    @Test
    fun `never goes below zero`() {
        assertEquals(0.0, Stepping.step(1.0, -2.5), 0.0)
        assertEquals(0.0, Stepping.step(0.0, -5.0), 0.0)
    }

    @Test
    fun `repeated steps do not accumulate floating point error`() {
        var value = 0.0
        repeat(40) { value = Stepping.step(value, 0.1) }
        assertEquals(4.0, value, 0.0)
    }
}
