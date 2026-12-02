package io.github.tobinstultiens.setsmith.core.domain.calc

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
