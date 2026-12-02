package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import org.junit.Assert.assertEquals
import org.junit.Test

class WeightUnitRulesTest {
    @Test
    fun `app default follows the app's unit system and an explicit unit overrides it`() {
        assertEquals(METRIC, WeightUnitRules.resolve(ExerciseWeightUnit.APP_DEFAULT, METRIC))
        assertEquals(IMPERIAL, WeightUnitRules.resolve(ExerciseWeightUnit.APP_DEFAULT, IMPERIAL))
        for (app in UnitSystem.entries) {
            assertEquals(METRIC, WeightUnitRules.resolve(ExerciseWeightUnit.KILOGRAMS, app))
            assertEquals(IMPERIAL, WeightUnitRules.resolve(ExerciseWeightUnit.POUNDS, app))
        }
    }

    @Test
    fun `the weight increment follows the resolved unit`() {
        assertEquals(
            WeightIncrement.DEFAULT_POUNDS,
            WeightIncrement.default(WeightUnitRules.resolve(ExerciseWeightUnit.POUNDS, METRIC)),
            0.0,
        )
        assertEquals(
            WeightIncrement.DEFAULT_KILOGRAMS,
            WeightIncrement.default(WeightUnitRules.resolve(ExerciseWeightUnit.KILOGRAMS, IMPERIAL)),
            0.0,
        )
    }

    @Test
    fun `the worked example of the question is the one from the issue`() {
        assertEquals(220.46, WeightUnitRules.convertedExample(METRIC, IMPERIAL), 0.0)
        assertEquals(45.36, WeightUnitRules.convertedExample(IMPERIAL, METRIC), 0.0)
        assertEquals(100.0, WeightUnitRules.convertedExample(METRIC, METRIC), 0.0)
    }

    @Test
    fun `converting keeps the stored kilograms, so 100 kg is then shown as 220_46 lb`() {
        // CONVERT rewrites nothing: the shown number is the same stored value read in the new unit.
        val stored = UnitConverter.toStoredKilograms(100.0, METRIC)

        assertEquals(100.0, UnitConverter.toDisplayWeight(stored, METRIC), 0.0)
        assertEquals(220.46, UnitConverter.toDisplayWeight(stored, IMPERIAL), 0.0)
    }

    @Test
    fun `keeping the numbers turns 100 kg into 100 lb and back`() {
        val kept = WeightUnitRules.keptNumberKilograms(100.0, METRIC, IMPERIAL)

        assertEquals(45.3592, kept, 0.0)
        assertEquals(100.0, UnitConverter.toDisplayWeight(kept, IMPERIAL), 0.0)
        assertEquals(100.0, WeightUnitRules.keptNumberKilograms(kept, IMPERIAL, METRIC), 0.0)
    }

    @Test
    fun `keeping the numbers between the same unit changes nothing, not even unrounded values`() {
        for (system in UnitSystem.entries) {
            assertEquals(81.234567, WeightUnitRules.keptNumberKilograms(81.234567, system, system), 0.0)
        }
    }

    @Test
    fun `keeping the numbers from kilograms to pounds shows every number from 0_00 to 1000_00 unchanged`() {
        for (hundredths in 0..100_000) {
            val shown = hundredths / 100.0
            val storedBefore = UnitConverter.toStoredKilograms(shown, METRIC)
            assertEquals("$shown kg", shown, UnitConverter.toDisplayWeight(storedBefore, METRIC), 0.0)

            val storedAfter = WeightUnitRules.keptNumberKilograms(storedBefore, METRIC, IMPERIAL)
            assertEquals("$shown kg -> lb", shown, UnitConverter.toDisplayWeight(storedAfter, IMPERIAL), 0.0)
            assertEquals("$shown stored with 4 decimals", storedAfter, storedAfter.roundedTo(4), 0.0)
        }
    }

    @Test
    fun `keeping the numbers from pounds to kilograms shows every number from 0_00 to 1000_00 unchanged`() {
        for (hundredths in 0..100_000) {
            val shown = hundredths / 100.0
            val storedBefore = UnitConverter.toStoredKilograms(shown, IMPERIAL)
            assertEquals("$shown lb", shown, UnitConverter.toDisplayWeight(storedBefore, IMPERIAL), 0.0)

            val storedAfter = WeightUnitRules.keptNumberKilograms(storedBefore, IMPERIAL, METRIC)
            assertEquals("$shown lb -> kg", shown, UnitConverter.toDisplayWeight(storedAfter, METRIC), 0.0)
            assertEquals("$shown kg is stored as shown", shown, storedAfter, 0.0)
        }
    }

    @Test
    fun `keeping the numbers of weights that were converted before shows the converted number unchanged`() {
        // A set logged as 100 kg, shown as 220.46 lb after CONVERT, then KEEP_NUMBERS back to kg: 220.46 kg.
        for (hundredths in 0..100_000 step 7) {
            val kilograms = hundredths / 100.0
            val shownInPounds = UnitConverter.toDisplayWeight(kilograms, IMPERIAL)

            val storedAfter = WeightUnitRules.keptNumberKilograms(kilograms, IMPERIAL, METRIC)
            assertEquals("$kilograms kg", shownInPounds, UnitConverter.toDisplayWeight(storedAfter, METRIC), 0.0)
        }
    }
}
