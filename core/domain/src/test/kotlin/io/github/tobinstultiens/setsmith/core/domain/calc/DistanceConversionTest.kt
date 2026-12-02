package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceConversionTest {
    @Test
    fun `a distance typed in any unit comes back as the same number`() {
        for (unit in DistanceUnit.entries) {
            for (hundredths in 0..100_000) {
                val typed = hundredths / 100.0
                val stored = DistanceConversion.toStoredMetres(typed, unit)
                assertEquals("$typed ${unit.name}", typed, DistanceConversion.toDisplay(stored, unit), 0.0)
            }
        }
    }

    @Test
    fun `awkward distances round trip and metres are stored with four decimals`() {
        assertEquals(5000.0, DistanceConversion.toStoredMetres(5.0, DistanceUnit.KILOMETRES), 0.0)
        assertEquals(1609.344, DistanceConversion.toStoredMetres(1.0, DistanceUnit.MILES), 0.0)
        assertEquals(8046.72, DistanceConversion.toStoredMetres(5.0, DistanceUnit.MILES), 0.0)
        assertEquals(3.048, DistanceConversion.toStoredMetres(10.0, DistanceUnit.FEET), 0.0)
        assertEquals(42195.0, DistanceConversion.toStoredMetres(42195.0, DistanceUnit.METRES), 0.0)
        assertEquals(
            26.22,
            DistanceConversion.toDisplay(
                DistanceConversion.toStoredMetres(26.22, DistanceUnit.MILES),
                DistanceUnit.MILES,
            ),
            0.0,
        )
        assertEquals(0.0, DistanceConversion.toStoredMetres(0.0, DistanceUnit.MILES), 0.0)
    }

    @Test
    fun `an edit that leaves the displayed distance alone keeps the stored metres bit for bit`() {
        for (unit in DistanceUnit.entries) {
            val stored = 8046.7213 // more decimals than the display shows, for example imported data
            val shown = DistanceConversion.toDisplay(stored, unit)

            assertEquals(stored, DistanceConversion.storedAfterEdit(stored, shown, unit), 0.0)
            assertEquals(
                DistanceConversion.toStoredMetres(shown + 0.01, unit),
                DistanceConversion.storedAfterEdit(stored, shown + 0.01, unit),
                0.0,
            )
        }
    }
}
