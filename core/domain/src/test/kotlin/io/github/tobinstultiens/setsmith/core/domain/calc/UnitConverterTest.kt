package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterTest {
    @Test
    fun `kilograms convert to pounds`() {
        assertEquals(0.0, UnitConverter.kilogramsToPounds(0.0), 1e-9)
        assertEquals(220.462262185, UnitConverter.kilogramsToPounds(100.0), 1e-6)
        assertEquals(176.3698, UnitConverter.kilogramsToPounds(80.0), 1e-4)
    }

    @Test
    fun `pounds convert back to kilograms`() {
        assertEquals(100.0, UnitConverter.poundsToKilograms(220.462262185), 1e-6)
        assertEquals(82.5, UnitConverter.poundsToKilograms(UnitConverter.kilogramsToPounds(82.5)), 1e-9)
    }

    @Test
    fun `centimetres convert to inches and back`() {
        assertEquals(15.0, UnitConverter.centimetresToInches(38.1), 1e-9)
        assertEquals(38.1, UnitConverter.inchesToCentimetres(15.0), 1e-9)
        assertEquals(42.3, UnitConverter.inchesToCentimetres(UnitConverter.centimetresToInches(42.3)), 1e-9)
    }

    @Test
    fun `metres convert to each distance unit`() {
        assertEquals(1500.0, UnitConverter.metresTo(1500.0, DistanceUnit.METRES), 1e-9)
        assertEquals(1.5, UnitConverter.metresTo(1500.0, DistanceUnit.KILOMETRES), 1e-9)
        assertEquals(1.0, UnitConverter.metresTo(1609.344, DistanceUnit.MILES), 1e-9)
        assertEquals(10.0, UnitConverter.metresTo(3.048, DistanceUnit.FEET), 1e-9)
    }

    @Test
    fun `distances convert back to metres`() {
        for (unit in DistanceUnit.entries) {
            assertEquals(1234.5, UnitConverter.toMetres(UnitConverter.metresTo(1234.5, unit), unit), 1e-9)
        }
        assertEquals(5000.0, UnitConverter.toMetres(5.0, DistanceUnit.KILOMETRES), 1e-9)
    }
}
