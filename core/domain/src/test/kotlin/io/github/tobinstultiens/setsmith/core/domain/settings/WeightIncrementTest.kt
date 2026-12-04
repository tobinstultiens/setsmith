package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightIncrementTest {
    @Test
    fun `defaults are 2_5 kg and 5 lb`() {
        assertEquals(2.5, WeightIncrement.default(UnitSystem.METRIC), 0.0)
        assertEquals(5.0, WeightIncrement.default(UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `the fake settings keep an increment per unit system`() =
        runTest {
            val settings = FakeSettingsRepository()
            assertEquals(2.5, settings.weightIncrement(UnitSystem.METRIC).first(), 0.0)

            settings.setWeightIncrement(UnitSystem.METRIC, 1.25)

            assertEquals(1.25, settings.weightIncrement(UnitSystem.METRIC).first(), 0.0)
            assertEquals(5.0, settings.weightIncrement(UnitSystem.IMPERIAL).first(), 0.0)
        }

    @Test
    fun `a typed increment is valid above zero up to the maximum`() {
        assertTrue(WeightIncrement.isValid(0.25))
        assertTrue(WeightIncrement.isValid(2.5))
        assertTrue(WeightIncrement.isValid(WeightIncrement.MAX_INCREMENT))
    }

    @Test
    fun `an empty, zero, negative, too large or non-finite increment is refused`() {
        assertFalse(WeightIncrement.isValid(null))
        assertFalse(WeightIncrement.isValid(0.0))
        assertFalse(WeightIncrement.isValid(-1.0))
        assertFalse(WeightIncrement.isValid(WeightIncrement.MAX_INCREMENT + 0.01))
        assertFalse(WeightIncrement.isValid(Double.NaN))
        assertFalse(WeightIncrement.isValid(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `the rep cap is valid from 1 to 15`() {
        assertFalse(RecordRepCap.isValid(0))
        assertTrue(RecordRepCap.isValid(1))
        assertTrue(RecordRepCap.isValid(15))
        assertFalse(RecordRepCap.isValid(16))
        assertEquals(15, RecordRepCap.MAX)
    }

    @Test
    fun `the fake keeps the two behaviour options, both off by default`() =
        runTest {
            val settings = FakeSettingsRepository()
            assertFalse(settings.keepScreenOn.first())
            assertFalse(settings.confirmBeforeExit.first())

            settings.setKeepScreenOn(true)
            settings.setConfirmBeforeExit(true)

            assertTrue(settings.keepScreenOn.first())
            assertTrue(settings.confirmBeforeExit.first())
        }
}
