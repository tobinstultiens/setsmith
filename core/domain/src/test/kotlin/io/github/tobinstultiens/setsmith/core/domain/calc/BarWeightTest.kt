package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarWeightTest {
    @Test
    fun `the default bar is 20 kg in metric and 45 lb in imperial`() {
        assertEquals(20.0, BarWeight.default(UnitSystem.METRIC), 0.0)
        assertEquals(45.0, BarWeight.default(UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `an exercise's own bar wins over the default of its unit`() {
        assertEquals(15.0, BarWeight.resolve(15.0, UnitSystem.METRIC, defaultBar = 20.0), 0.0)
        assertEquals(20.0, BarWeight.resolve(null, UnitSystem.METRIC, defaultBar = 20.0), 0.0)
        assertEquals(45.0, BarWeight.resolve(null, UnitSystem.IMPERIAL, defaultBar = 45.0), 0.0)
        // The default of each unit system is its own setting: a changed metric default does not move the pound one.
        assertEquals(35.0, BarWeight.resolve(null, UnitSystem.IMPERIAL, defaultBar = 35.0), 0.0)
    }

    @Test
    fun `an exercise's bar is stored in kilograms and shown in the exercise's unit`() {
        // A 35 lb bar typed for a pound exercise comes back as 35 lb.
        val stored = BarWeight.toStored(35.0, UnitSystem.IMPERIAL)
        assertEquals(15.8757, stored, 0.0)
        assertEquals(35.0, BarWeight.resolve(stored, UnitSystem.IMPERIAL, defaultBar = 45.0), 0.0)
        // A 20 kg bar on an exercise now shown in pounds is that bar converted.
        assertEquals(44.09, BarWeight.resolve(20.0, UnitSystem.IMPERIAL, defaultBar = 45.0), 0.0)
        assertEquals(15.0, BarWeight.toStored(15.0, UnitSystem.METRIC), 0.0)
    }

    @Test
    fun `a stored bar that shows as zero falls back to the default`() {
        assertEquals(20.0, BarWeight.resolve(0.001, UnitSystem.METRIC, defaultBar = 20.0), 0.0)
    }

    @Test
    fun `a bar weight is above zero and at most the maximum`() {
        assertTrue(BarWeight.isValid(20.0))
        assertTrue(BarWeight.isValid(0.5))
        assertTrue(BarWeight.isValid(BarWeight.MAX_WEIGHT))
        for (invalid in listOf(null, 0.0, -20.0, 1000.01, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFalse("$invalid", BarWeight.isValid(invalid))
        }
    }
}
