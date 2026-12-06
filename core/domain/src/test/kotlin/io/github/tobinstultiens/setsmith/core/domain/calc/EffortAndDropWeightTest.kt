package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Effort, rep ranges, drop percentages and the drop weight rule (EFF-01); `docs/calculations.md`. */
class EffortAndDropWeightTest {
    @Test
    fun `effort is 6 to 10 and a stored value outside reads as none`() {
        assertEquals(listOf(6, 7, 8, 9, 10), Effort.all.map { it.value })
        assertNull(Effort.of(5))
        assertNull(Effort.of(11))
        assertEquals(6, Effort.of(6)?.value)
        assertNull(Effort.ofStored(null))
        assertNull(Effort.ofStored(0))
        assertEquals(Effort.of(9), Effort.ofStored(9))
    }

    @Test
    fun `a rep range needs two different numbers in order`() {
        assertEquals(8, RepRange.of(8, 12)?.min)
        assertEquals(12, RepRange.of(8, 12)?.max)
        assertNull(RepRange.of(8, 8))
        assertNull(RepRange.of(12, 8))
        assertNull(RepRange.of(null, 12))
        assertNull(RepRange.of(8, null))
    }

    @Test
    fun `drop steps are one to five values from 5 to 95 in steps of 5, kept largest first`() {
        assertEquals(listOf(70, 50, 30), DropSteps.Default.percents)
        assertEquals(listOf(80, 60, 5), DropSteps.of(listOf(5, 80, 60))?.percents)
        assertEquals(listOf(95, 90, 85, 80, 75), DropSteps.of(listOf(95, 90, 85, 80, 75))?.percents)
        assertNull(DropSteps.of(emptyList()))
        assertNull(DropSteps.of(listOf(95, 90, 85, 80, 75, 70)))
        assertNull(DropSteps.of(listOf(0)))
        assertNull(DropSteps.of(listOf(100)))
        assertNull(DropSteps.of(listOf(72)))
        assertNull(DropSteps.of(listOf(70, 70)))
        assertEquals("80,60", DropSteps.of(listOf(60, 80))?.code)
        assertEquals(listOf(80, 60), DropSteps.ofStored("80,60").percents)
        assertEquals(DropSteps.Default, DropSteps.ofStored("nonsense"))
        assertEquals(DropSteps.Default, DropSteps.ofStored(null))
    }

    @Test
    fun `planned drops are any percentages from 5 to 95, largest first, stored as text`() {
        val drops = PlannedDrops.of(listOf(50, 72))!!
        assertEquals(listOf(72, 50), drops.percents)
        assertEquals("72,50", drops.code)
        assertNull(PlannedDrops.None.code)
        assertEquals(drops, PlannedDrops.ofStored("72,50"))
        assertEquals(PlannedDrops.None, PlannedDrops.ofStored(null))
        assertEquals(PlannedDrops.None, PlannedDrops.ofStored("72,x"))
        assertEquals(PlannedDrops.None, PlannedDrops.ofStored("96"))
        assertNull(PlannedDrops.of(listOf(50, 50)))
    }

    private fun metric(
        parentKg: Double,
        percent: Int,
        step: Double = 2.5,
    ) = DropWeight.kilograms(parentKg, percent, step, UnitSystem.METRIC)

    @Test
    fun `a drop is the percentage of the set rounded to the nearest step`() {
        // 70% of 60 is 42, nearest 2.5 is 42.5; 50% of 45 is 22.5 exactly; 45% of 61 is 27.45, nearest 27.5.
        assertEquals(42.5, metric(60.0, 70), 0.0)
        assertEquals(22.5, metric(45.0, 50), 0.0)
        assertEquals(27.5, metric(61.0, 45), 0.0)
        // A fractional step: 33% of 100 is 33, nearest 1.25 is 32.5.
        assertEquals(32.5, metric(100.0, 33, step = 1.25), 0.0)
        // A whole step: 70% of 87 is 60.9, nearest 1 is 61.
        assertEquals(61.0, metric(87.0, 70, step = 1.0), 0.0)
    }

    @Test
    fun `a tie rounds down`() {
        // 50% of 55 is 27.5, exactly between 25 and 30 with steps of 5.
        assertEquals(25.0, metric(55.0, 50, step = 5.0), 0.0)
        // 50% of 25 is 12.5, between 10 and 15.
        assertEquals(10.0, metric(25.0, 50, step = 5.0), 0.0)
    }

    @Test
    fun `a drop that would reach its set is one step below it, and never below zero`() {
        // 95% of 20 is 19, nearest 2.5 is 20: the set's own weight, so 17.5.
        assertEquals(17.5, metric(20.0, 95), 0.0)
        // 95% of 2.5 is 2.375, nearest is 2.5, one step below is 0.
        assertEquals(0.0, metric(2.5, 95), 0.0)
        // A set without weight gives a drop without weight.
        assertEquals(0.0, metric(0.0, 50), 0.0)
    }

    @Test
    fun `in pounds the rule works on the pounds shown and stores what they enter as`() {
        val parentKg = UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL)
        // 70% of 225 lb is 157.5: a tie between 155 and 160 with steps of 5, so 155 lb.
        val drop = DropWeight.kilograms(parentKg, 70, 5.0, UnitSystem.IMPERIAL)
        assertEquals(UnitConverter.toStoredKilograms(155.0, UnitSystem.IMPERIAL), drop, 0.0)
        assertEquals(155.0, UnitConverter.toDisplayWeight(drop, UnitSystem.IMPERIAL), 0.0)
    }

    @Test
    fun `a percentage outside 5 to 95 or a step that is not above zero is refused`() {
        assertThrows(IllegalArgumentException::class.java) { metric(100.0, 4) }
        assertThrows(IllegalArgumentException::class.java) { metric(100.0, 96) }
        assertThrows(IllegalArgumentException::class.java) { metric(100.0, 50, step = 0.0) }
    }

    @Test
    fun `the rule of an exercise uses its own unit and step, else the app's`() {
        val pounds =
            Exercise(
                id = 1,
                name = "Bench",
                categoryId = 1,
                type = ExerciseType.WEIGHT_AND_REPS,
                weightUnit = ExerciseWeightUnit.POUNDS,
            )
        val parentKg = UnitConverter.toStoredKilograms(225.0, UnitSystem.IMPERIAL)
        assertEquals(
            DropWeight.kilograms(parentKg, 70, 5.0, UnitSystem.IMPERIAL),
            DropWeight.ruleFor(pounds, UnitSystem.METRIC, 5.0).kilograms(parentKg, 70),
            0.0,
        )
        val ownStep = pounds.copy(weightUnit = ExerciseWeightUnit.KILOGRAMS, weightIncrementKg = 1.0)
        assertEquals(61.0, DropWeight.ruleFor(ownStep, UnitSystem.METRIC, 2.5).kilograms(87.0, 70), 0.0)
        val appStep = ownStep.copy(weightIncrementKg = null)
        assertEquals(60.0, DropWeight.ruleFor(appStep, UnitSystem.METRIC, 2.5).kilograms(87.0, 70), 0.0)
    }
}
