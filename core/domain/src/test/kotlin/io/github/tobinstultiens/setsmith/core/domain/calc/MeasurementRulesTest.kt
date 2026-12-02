package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementRulesTest {
    @Test
    fun `an entry value must be finite and above zero`() {
        assertTrue(MeasurementRules.isValidEntryValue(0.01))
        assertTrue(MeasurementRules.isValidEntryValue(82.5))
        assertFalse(MeasurementRules.isValidEntryValue(0.0))
        assertFalse(MeasurementRules.isValidEntryValue(-1.0))
        assertFalse(MeasurementRules.isValidEntryValue(Double.NaN))
        assertFalse(MeasurementRules.isValidEntryValue(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `a new measurement needs a name and one of the offered units`() {
        for (unit in listOf(MeasurementUnit.KILOGRAMS, MeasurementUnit.POUNDS, MeasurementUnit.CENTIMETRES)) {
            assertTrue(MeasurementRules.isValidNewMeasurement("Lean mass", unit, ""))
        }
        assertTrue(MeasurementRules.isValidNewMeasurement("Arm", MeasurementUnit.INCHES, ""))
        assertTrue(MeasurementRules.isValidNewMeasurement("Water", MeasurementUnit.PERCENT, ""))
        assertFalse(MeasurementRules.isValidNewMeasurement("  ", MeasurementUnit.KILOGRAMS, ""))
        assertFalse(
            "system units are for built-in measurements",
            MeasurementRules.isValidNewMeasurement("Weight", MeasurementUnit.SYSTEM_WEIGHT, ""),
        )
        assertFalse(MeasurementRules.isValidNewMeasurement("Length", MeasurementUnit.SYSTEM_LENGTH, ""))
    }

    @Test
    fun `a custom unit needs its text`() {
        assertTrue(MeasurementRules.isValidNewMeasurement("Resting pulse", MeasurementUnit.CUSTOM, "bpm"))
        assertFalse(MeasurementRules.isValidNewMeasurement("Resting pulse", MeasurementUnit.CUSTOM, " "))
    }

    @Test
    fun `move shifts one id and stops at either end`() {
        val order = listOf(1L, 2L, 3L, 4L)

        assertEquals(listOf(1L, 3L, 2L, 4L), MeasurementRules.move(order, 3, -1))
        assertEquals(listOf(1L, 3L, 4L, 2L), MeasurementRules.move(order, 2, 2))
        assertEquals(listOf(1L, 2L, 3L, 4L), MeasurementRules.move(order, 1, -1))
        assertEquals(listOf(1L, 2L, 3L, 4L), MeasurementRules.move(order, 4, 1))
        assertEquals(listOf(4L, 1L, 2L, 3L), MeasurementRules.move(order, 4, -10))
        assertEquals(order, MeasurementRules.move(order, 99, 1))
        assertEquals(emptyList<Long>(), MeasurementRules.move(emptyList(), 1, 1))
    }
}
