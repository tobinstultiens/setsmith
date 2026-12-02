package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Test

class MeasurementConversionTest {
    @Test
    fun `system units follow the unit system and fixed units do not`() {
        assertEquals(MeasurementUnit.KILOGRAMS, MeasurementConversion.shownUnit(MeasurementUnit.SYSTEM_WEIGHT, METRIC))
        assertEquals(MeasurementUnit.POUNDS, MeasurementConversion.shownUnit(MeasurementUnit.SYSTEM_WEIGHT, IMPERIAL))
        assertEquals(
            MeasurementUnit.CENTIMETRES,
            MeasurementConversion.shownUnit(MeasurementUnit.SYSTEM_LENGTH, METRIC),
        )
        assertEquals(MeasurementUnit.INCHES, MeasurementConversion.shownUnit(MeasurementUnit.SYSTEM_LENGTH, IMPERIAL))
        for (fixed in MeasurementUnit.customChoices) {
            assertEquals(fixed, MeasurementConversion.shownUnit(fixed, METRIC))
            assertEquals(fixed, MeasurementConversion.shownUnit(fixed, IMPERIAL))
        }
    }

    @Test
    fun `weights are stored in kilograms`() {
        assertEquals(80.0, MeasurementConversion.toStored(80.0, MeasurementUnit.SYSTEM_WEIGHT, METRIC), 0.0)
        assertEquals(81.6466266, MeasurementConversion.toStored(180.0, MeasurementUnit.SYSTEM_WEIGHT, IMPERIAL), 1e-7)
        assertEquals(45.359237, MeasurementConversion.toStored(100.0, MeasurementUnit.POUNDS, METRIC), 1e-9)
        assertEquals(100.0, MeasurementConversion.toStored(100.0, MeasurementUnit.KILOGRAMS, IMPERIAL), 0.0)
    }

    @Test
    fun `stored kilograms are shown in pounds when imperial`() {
        assertEquals(220.462262, MeasurementConversion.toShown(100.0, MeasurementUnit.SYSTEM_WEIGHT, IMPERIAL), 1e-6)
        assertEquals(100.0, MeasurementConversion.toShown(100.0, MeasurementUnit.SYSTEM_WEIGHT, METRIC), 0.0)
        assertEquals(220.462262, MeasurementConversion.toShown(100.0, MeasurementUnit.POUNDS, METRIC), 1e-6)
    }

    @Test
    fun `lengths are stored in centimetres`() {
        assertEquals(38.1, MeasurementConversion.toStored(15.0, MeasurementUnit.SYSTEM_LENGTH, IMPERIAL), 1e-9)
        assertEquals(38.1, MeasurementConversion.toStored(15.0, MeasurementUnit.INCHES, METRIC), 1e-9)
        assertEquals(15.0, MeasurementConversion.toShown(38.1, MeasurementUnit.SYSTEM_LENGTH, IMPERIAL), 1e-9)
        assertEquals(38.1, MeasurementConversion.toShown(38.1, MeasurementUnit.CENTIMETRES, IMPERIAL), 0.0)
    }

    @Test
    fun `percent and custom units are stored as entered`() {
        for (unit in listOf(MeasurementUnit.PERCENT, MeasurementUnit.CUSTOM)) {
            for (system in listOf(METRIC, IMPERIAL)) {
                assertEquals(18.5, MeasurementConversion.toStored(18.5, unit, system), 0.0)
                assertEquals(18.5, MeasurementConversion.toShown(18.5, unit, system), 0.0)
            }
        }
    }

    @Test
    fun `a value converted to storage and back shows the same number to two decimals`() {
        for (shown in listOf(0.01, 1.0, 150.5, 180.0, 199.99, 333.33)) {
            for (unit in listOf(MeasurementUnit.SYSTEM_WEIGHT, MeasurementUnit.SYSTEM_LENGTH)) {
                val stored = MeasurementConversion.toStored(shown, unit, IMPERIAL)
                assertEquals("$shown $unit", shown, MeasurementConversion.toShown(stored, unit, IMPERIAL), 0.005)
            }
        }
    }
}
