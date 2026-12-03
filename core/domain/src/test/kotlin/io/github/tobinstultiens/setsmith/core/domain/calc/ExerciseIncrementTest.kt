package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseIncrementTest {
    @Test
    fun `without an own increment the app's increment of the shown unit is used`() {
        assertEquals(2.5, ExerciseIncrement.resolve(null, METRIC, 2.5), 0.0)
        assertEquals(5.0, ExerciseIncrement.resolve(null, IMPERIAL, 5.0), 0.0)
        assertEquals(1.0, ExerciseIncrement.resolve(null, METRIC, 1.0), 0.0)
    }

    @Test
    fun `an own increment in kilograms overrides the setting and is shown in kilograms`() {
        val stored = UnitConverter.toStoredKilograms(1.25, METRIC)

        assertEquals(1.25, stored, 0.0)
        assertEquals(1.25, ExerciseIncrement.resolve(stored, METRIC, WeightIncrement.DEFAULT_KILOGRAMS), 0.0)
    }

    @Test
    fun `an own increment typed in pounds is stored in kilograms and reads back as typed`() {
        val stored = UnitConverter.toStoredKilograms(2.5, IMPERIAL)

        assertEquals(1.134, stored, 0.0)
        assertEquals(2.5, ExerciseIncrement.resolve(stored, IMPERIAL, WeightIncrement.DEFAULT_POUNDS), 0.0)
    }

    @Test
    fun `an lb exercise in a metric app steps by its own increment in pounds`() {
        val unit = WeightUnitRules.resolve(ExerciseWeightUnit.POUNDS, METRIC)
        val stored = UnitConverter.toStoredKilograms(2.5, unit)

        assertEquals(IMPERIAL, unit)
        assertEquals(2.5, ExerciseIncrement.resolve(stored, unit, WeightIncrement.DEFAULT_POUNDS), 0.0)
        // Without its own increment it steps by the imperial setting, not by the metric one.
        assertEquals(5.0, ExerciseIncrement.resolve(null, unit, WeightIncrement.DEFAULT_POUNDS), 0.0)
    }

    @Test
    fun `every two-decimal increment typed in pounds or kilograms reads back as typed`() {
        for (hundredths in 1..5000) {
            val typed = hundredths / 100.0
            for (unit in listOf(METRIC, IMPERIAL)) {
                val stored = UnitConverter.toStoredKilograms(typed, unit)
                assertEquals("$typed in $unit", typed, ExerciseIncrement.resolve(stored, unit, 99.0), 0.0)
            }
        }
    }

    @Test
    fun `converting keeps the kilograms and keeping the numbers keeps the number`() {
        val kg = 2.5

        // Convert: the same physical step, shown converted.
        val converted = ExerciseIncrement.afterUnitChange(kg, METRIC, IMPERIAL, WeightUnitChangeMode.CONVERT)
        assertEquals(2.5, converted, 0.0)
        assertEquals(5.51, ExerciseIncrement.resolve(converted, IMPERIAL, 5.0), 0.0)

        // Keep the numbers: 2.5 kg becomes 2.5 lb.
        val kept = ExerciseIncrement.afterUnitChange(kg, METRIC, IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)
        assertEquals(1.134, kept, 0.0)
        assertEquals(2.5, ExerciseIncrement.resolve(kept, IMPERIAL, 5.0), 0.0)

        // And back from pounds to kilograms.
        val pounds = UnitConverter.toStoredKilograms(5.0, IMPERIAL)
        val back = ExerciseIncrement.afterUnitChange(pounds, IMPERIAL, METRIC, WeightUnitChangeMode.KEEP_NUMBERS)
        assertEquals(5.0, ExerciseIncrement.resolve(back, METRIC, 2.5), 0.0)
        assertEquals(2.27, ExerciseIncrement.resolve(pounds, METRIC, 2.5), 0.0)
    }

    @Test
    fun `saving keeps an untouched increment through a unit change and reads a typed one in the new unit`() {
        val stored = 2.5
        assertEquals(
            stored,
            ExerciseIncrement.toStored(stored, 9.0, false, METRIC, IMPERIAL, WeightUnitChangeMode.CONVERT)!!,
            0.0,
        )
        assertEquals(
            1.134,
            ExerciseIncrement.toStored(stored, 9.0, false, METRIC, IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)!!,
            0.0,
        )
        // Typed after the change: read in the new unit whatever the mode.
        for (mode in WeightUnitChangeMode.entries) {
            assertEquals(1.134, ExerciseIncrement.toStored(stored, 2.5, true, METRIC, IMPERIAL, mode)!!, 0.0)
            assertEquals(null, ExerciseIncrement.toStored(stored, null, true, METRIC, IMPERIAL, mode))
        }
        assertEquals(null, ExerciseIncrement.toStored(null, null, false, METRIC, METRIC, WeightUnitChangeMode.CONVERT))
    }

    @Test
    fun `an increment must be above zero, an empty field means none`() {
        assertEquals(null, ExerciseIncrement.error(null))
        assertEquals(null, ExerciseIncrement.error(0.01))
        assertEquals(null, ExerciseIncrement.error(2.5))
        assertEquals(IncrementError.NOT_ABOVE_ZERO, ExerciseIncrement.error(0.0))
        assertEquals(IncrementError.NOT_ABOVE_ZERO, ExerciseIncrement.error(-1.0))
        assertEquals(IncrementError.NOT_ABOVE_ZERO, ExerciseIncrement.error(Double.NaN))
        assertEquals(IncrementError.NOT_ABOVE_ZERO, ExerciseIncrement.error(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `a tiny increment that rounds away in the other unit still steps by the setting`() {
        // 0.01 lb is 0.0045 kg, which is shown as 0.00 kg.
        val tiny = UnitConverter.toStoredKilograms(0.01, IMPERIAL)
        assertEquals(2.5, ExerciseIncrement.resolve(tiny, METRIC, 2.5), 0.0)
    }
}
