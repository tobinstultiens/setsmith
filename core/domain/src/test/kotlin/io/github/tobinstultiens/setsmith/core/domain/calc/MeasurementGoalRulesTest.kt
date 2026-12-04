package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.IMPERIAL
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem.METRIC
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementGoalRulesTest {
    private val weight = MeasurementUnit.SYSTEM_WEIGHT

    @Test
    fun `the directions and none need no value and ignore the one typed`() {
        assertEquals(
            MeasurementGoal.None,
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.NONE, -1.0, weight, METRIC),
        )
        assertEquals(
            MeasurementGoal.Increase,
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.INCREASE, 0.0, weight, METRIC),
        )
        assertEquals(
            MeasurementGoal.Decrease,
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.DECREASE, Double.NaN, weight, IMPERIAL),
        )
    }

    @Test
    fun `a specific value must be a finite number above zero`() {
        for (invalid in listOf(0.0, -0.01, -75.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFalse("$invalid", MeasurementGoalRules.isValidShownValue(invalid))
            assertNull(MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, invalid, weight, METRIC))
            assertFalse(MeasurementGoalRules.isValid(MeasurementGoal.SpecificValue(invalid)))
        }
        assertTrue(MeasurementGoalRules.isValidShownValue(0.01))
        assertTrue(MeasurementGoalRules.isValid(MeasurementGoal.SpecificValue(75.0)))
        assertTrue(MeasurementGoalRules.isValid(MeasurementGoal.None))
        assertTrue(MeasurementGoalRules.isValid(MeasurementGoal.Increase))
        assertTrue(MeasurementGoalRules.isValid(MeasurementGoal.Decrease))
    }

    @Test
    fun `a body weight goal typed in kilograms is stored as typed`() {
        val goal = MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 75.5, weight, METRIC)
        assertEquals(MeasurementGoal.SpecificValue(75.5), goal)
        assertEquals(75.5, MeasurementGoalRules.shownValue(goal as MeasurementGoal.SpecificValue, weight, METRIC), 0.0)
        // The same goal in an imperial app: 166.45 lb.
        assertEquals(166.45, MeasurementGoalRules.shownValue(goal, weight, IMPERIAL), 0.0)
    }

    @Test
    fun `a body weight goal typed in pounds is stored in kilograms like an entry and shows the typed pounds`() {
        val goal = MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 165.0, weight, IMPERIAL)
        val stored = (goal as MeasurementGoal.SpecificValue).value
        assertEquals(MeasurementConversion.toStored(165.0, weight, IMPERIAL), stored, 0.0)
        assertEquals(74.84274, stored, 1e-5)
        assertEquals(165.0, MeasurementGoalRules.shownValue(goal, weight, IMPERIAL), 0.0)
        assertEquals(74.84, MeasurementGoalRules.shownValue(goal, weight, METRIC), 0.0)
    }

    @Test
    fun `every pound value with two decimals comes back exactly`() {
        for (hundredths in 1..50_000 step 7) {
            val typed = hundredths / 100.0
            val goal =
                MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, typed, weight, IMPERIAL)
                    as MeasurementGoal.SpecificValue
            assertEquals("$typed lb", typed, MeasurementGoalRules.shownValue(goal, weight, IMPERIAL), 0.0)
        }
    }

    @Test
    fun `an unchanged value keeps the stored number and a changed one is converted`() {
        val current = MeasurementGoal.SpecificValue(82.4)
        // 82.4 kg opens as 181.66 lb; saving it unchanged must not store 82.40027 kg.
        val shown = MeasurementGoalRules.shownValue(current, weight, IMPERIAL)
        assertEquals(181.66, shown, 0.0)
        assertEquals(
            current,
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, shown, weight, IMPERIAL, current),
        )
        val changed =
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 180.0, weight, IMPERIAL, current)
        assertEquals(MeasurementGoal.SpecificValue(MeasurementConversion.toStored(180.0, weight, IMPERIAL)), changed)
    }

    @Test
    fun `lengths are stored in centimetres and other units as typed`() {
        val waist =
            MeasurementGoalRules.goalFrom(
                MeasurementGoalKind.SPECIFIC_VALUE,
                32.0,
                MeasurementUnit.SYSTEM_LENGTH,
                IMPERIAL,
            ) as MeasurementGoal.SpecificValue
        assertEquals(81.28, waist.value, 1e-9)
        assertEquals(
            MeasurementGoal.SpecificValue(15.5),
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 15.5, MeasurementUnit.PERCENT, IMPERIAL),
        )
        assertEquals(
            MeasurementGoal.SpecificValue(55.0),
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 55.0, MeasurementUnit.CUSTOM, IMPERIAL),
        )
        // A measurement in its own pounds stores kilograms whatever the app's unit is.
        val ownPounds =
            MeasurementGoalRules.goalFrom(MeasurementGoalKind.SPECIFIC_VALUE, 100.0, MeasurementUnit.POUNDS, METRIC)
                as MeasurementGoal.SpecificValue
        assertEquals(45.359237, ownPounds.value, 1e-9)
    }
}
