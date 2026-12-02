package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
