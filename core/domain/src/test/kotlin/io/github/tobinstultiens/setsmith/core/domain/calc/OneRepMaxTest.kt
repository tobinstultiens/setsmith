package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class OneRepMaxTest {
    private fun shown(
        weightKg: Double,
        reps: Int,
        system: UnitSystem = UnitSystem.METRIC,
    ) = UnitConverter.toDisplayWeight(OneRepMax.estimate(weightKg, reps)!!, system)

    @Test
    fun `59 kg times 8 gives 73_26 as confirmed in the reference app`() {
        assertEquals(73.26, shown(59.0, 8), 0.0)
    }

    @Test
    fun `32 kg times 12 gives 44_8 as confirmed in the reference app`() {
        assertEquals(44.8, shown(32.0, 12), 0.0)
    }

    @Test
    fun `one rep returns the weight itself`() {
        assertEquals(100.0, OneRepMax.estimate(100.0, 1)!!, 0.0)
        assertEquals(37.5, OneRepMax.estimate(37.5, 1)!!, 0.0)
    }

    @Test
    fun `every rep count from 1 to 30 uses Brzycki below 10 and Epley from 10`() {
        for (reps in 1..30) {
            val expected =
                when {
                    reps == 1 -> 80.0
                    reps < 10 -> 80.0 / (1.0278 - 0.0278 * reps)
                    else -> 80.0 * (1 + reps / 30.0)
                }
            assertEquals("reps $reps", expected, OneRepMax.estimate(80.0, reps)!!, 1e-9)
        }
    }

    @Test
    fun `the estimate never goes down when more reps are done with the same weight`() {
        var previous = 0.0
        for (reps in 1..30) {
            val value = OneRepMax.estimate(80.0, reps)!!
            assertEquals("reps $reps", true, value > previous)
            previous = value
        }
    }

    @Test
    fun `zero reps or zero weight give no estimate`() {
        assertNull(OneRepMax.estimate(100.0, 0))
        assertNull(OneRepMax.estimate(0.0, 8))
        assertNull(OneRepMax.estimate(0.0, 0))
        assertNull(OneRepMax.estimate(-5.0, 3))
        assertNull(OneRepMax.estimate(50.0, -1))
    }

    @Test
    fun `the inverse is consistent with the forward formula for 1 to 30 reps`() {
        for (oneRepMax in listOf(20.0, 98.189, 100.0, 272.5)) {
            for (reps in 1..30) {
                val weight = OneRepMax.weightForReps(oneRepMax, reps)
                assertEquals("1RM $oneRepMax at $reps reps", oneRepMax, OneRepMax.estimate(weight, reps)!!, 1e-9)
            }
        }
    }

    @Test
    fun `the inverse gives the known values of a 100 kg one rep max`() {
        // Brzycki: 100 x (1.0278 - 0.0278 x reps); Epley: 100 / (1 + reps / 30).
        assertEquals(100.0, OneRepMax.weightForReps(100.0, 1), 0.0)
        assertEquals(97.22, OneRepMax.weightForReps(100.0, 2), 1e-9)
        assertEquals(80.54, OneRepMax.weightForReps(100.0, 8), 1e-9)
        assertEquals(77.76, UnitConverter.toDisplayWeight(OneRepMax.weightForReps(100.0, 9), UnitSystem.METRIC), 0.0)
        assertEquals(75.0, OneRepMax.weightForReps(100.0, 10), 1e-9)
        assertEquals(66.67, UnitConverter.toDisplayWeight(OneRepMax.weightForReps(100.0, 15), UnitSystem.METRIC), 0.0)
    }

    @Test
    fun `the inverse refuses fewer than one rep`() {
        assertThrows(IllegalArgumentException::class.java) { OneRepMax.weightForReps(100.0, 0) }
    }

    @Test
    fun `an estimate in pounds is calculated on the kilograms and then converted`() {
        // 225 lb is stored as 102.0583 kg; 5 reps: 102.0583 / 0.8888 = 114.8278 kg = 253.15 lb.
        val kg = UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL)
        assertEquals(253.15, shown(kg, 5, UnitSystem.IMPERIAL), 0.0)
        assertEquals(114.83, shown(kg, 5, UnitSystem.METRIC), 0.0)
    }
}
