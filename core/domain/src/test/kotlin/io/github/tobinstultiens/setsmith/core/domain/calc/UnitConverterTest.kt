package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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

    @Test
    fun `a weight entered in pounds shows the same number after storing and reading`() {
        // The awkward values from the docs, then every pounds value with two decimals from 0 to 1000.
        for (pounds in listOf(225.0, 132.5, 2.5, 5.0, 45.0, 0.01, 99.99, 1000.0)) {
            assertEquals(pounds, roundTripPounds(pounds), 0.0)
        }
        for (hundredths in 0..100_000) {
            val pounds = hundredths / 100.0
            assertEquals("$pounds lb", pounds, roundTripPounds(pounds), 0.0)
        }
    }

    @Test
    fun `a weight entered in kilograms is stored as entered`() {
        for (kilograms in listOf(100.0, 82.5, 2.5, 0.25, 0.01, 317.75)) {
            val stored = UnitConverter.toStoredKilograms(kilograms, UnitSystem.METRIC)
            assertEquals(kilograms, stored, 0.0)
            assertEquals(kilograms, UnitConverter.toDisplayWeight(stored, UnitSystem.METRIC), 0.0)
        }
    }

    @Test
    fun `pounds are stored as kilograms with four decimals`() {
        assertEquals(102.0583, UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL), 0.0)
        assertEquals(1.1340, UnitConverter.toStoredKilograms(2.5, UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `stored kilograms are shown in pounds rounded to two decimals`() {
        assertEquals(220.46, UnitConverter.toDisplayWeight(100.0, UnitSystem.IMPERIAL), 0.0)
        assertEquals(0.0, UnitConverter.toDisplayWeight(0.0, UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `an edit that leaves the displayed weight alone keeps the stored kilograms bit for bit`() {
        val stored = 102.058331 // more decimals than the display shows, for example imported data
        val shown = UnitConverter.toDisplayWeight(stored, UnitSystem.IMPERIAL)

        assertEquals(stored, UnitConverter.storedAfterEdit(stored, shown, UnitSystem.IMPERIAL), 0.0)
        assertEquals(
            UnitConverter.toStoredKilograms(230.0, UnitSystem.IMPERIAL),
            UnitConverter.storedAfterEdit(stored, 230.0, UnitSystem.IMPERIAL),
            0.0,
        )
    }

    private fun roundTripPounds(pounds: Double): Double =
        UnitConverter.toDisplayWeight(
            UnitConverter.toStoredKilograms(pounds, UnitSystem.IMPERIAL),
            UnitSystem.IMPERIAL,
        )
}
