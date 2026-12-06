package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ExerciseMeasuresTest {
    private val weight = SetField.WEIGHT
    private val reps = SetField.REPS
    private val distance = SetField.DISTANCE
    private val time = SetField.TIME

    @Test
    fun `every type maps to its measures and back`() {
        for (type in ExerciseType.entries) {
            val measures = ExerciseMeasures.measuresOf(type)
            assertEquals(type.name, type, ExerciseMeasures.typeOf(measures))
            assertEquals(type.name, type, ExerciseMeasures.typeOf(measures.reversed()))
        }
    }

    @Test
    fun `measures come in the order weight, reps, distance, time`() {
        assertEquals(listOf(weight, reps), ExerciseMeasures.measuresOf(ExerciseType.WEIGHT_AND_REPS))
        assertEquals(listOf(weight, time), ExerciseMeasures.measuresOf(ExerciseType.WEIGHT_AND_TIME))
        assertEquals(listOf(reps, distance), ExerciseMeasures.measuresOf(ExerciseType.REPS_AND_DISTANCE))
        assertEquals(listOf(distance, time), ExerciseMeasures.measuresOf(ExerciseType.DISTANCE_AND_TIME))
        assertEquals(listOf(time), ExerciseMeasures.measuresOf(ExerciseType.TIME))
    }

    @Test
    fun `the ten types are the ten ways to pick one or two of four and nothing else is reachable`() {
        val fields = SetField.entries
        val choices = fields.map { setOf(it) } + fields.flatMap { a -> fields.filter { it > a }.map { setOf(a, it) } }
        assertEquals(10, choices.size)
        assertEquals(ExerciseType.entries.toSet(), choices.map { ExerciseMeasures.typeOf(it) }.toSet())
        assertThrows(IllegalArgumentException::class.java) { ExerciseMeasures.typeOf(emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { ExerciseMeasures.typeOf(listOf(weight, reps, time)) }
    }

    @Test
    fun `tapping a measure that is off turns it on`() {
        assertEquals(listOf(weight, reps), ExerciseMeasures.toggle(listOf(weight), reps))
        assertEquals(listOf(time, weight), ExerciseMeasures.toggle(listOf(time), weight))
    }

    @Test
    fun `with two on, a third replaces the one chosen earlier`() {
        assertEquals(listOf(reps, distance), ExerciseMeasures.toggle(listOf(weight, reps), distance))
        assertEquals(listOf(weight, distance), ExerciseMeasures.toggle(listOf(reps, weight), distance))
        assertEquals(listOf(time, weight), ExerciseMeasures.toggle(listOf(distance, time), weight))
    }

    @Test
    fun `tapping a measure that is on turns it off, unless it is the only one`() {
        assertEquals(listOf(reps), ExerciseMeasures.toggle(listOf(weight, reps), weight))
        assertEquals(listOf(weight), ExerciseMeasures.toggle(listOf(weight, reps), reps))
        assertEquals(listOf(weight), ExerciseMeasures.toggle(listOf(weight), weight))
    }

    @Test
    fun `one or two measures are on after any sequence of taps`() {
        var chosen = listOf(weight)
        for (tapped in List(40) { SetField.entries[(it * 7 + it / 3) % 4] }) {
            chosen = ExerciseMeasures.toggle(chosen, tapped)
            assertEquals(chosen.toSet().size, chosen.size)
            assertEquals(true, chosen.size in 1..2)
            ExerciseMeasures.typeOf(chosen)
        }
    }

    @Test
    fun `the order of choice is kept only while it describes the type`() {
        assertEquals(
            listOf(reps, weight),
            ExerciseMeasures.orderFor(ExerciseType.WEIGHT_AND_REPS, listOf(reps, weight)),
        )
        assertEquals(listOf(weight, reps), ExerciseMeasures.orderFor(ExerciseType.WEIGHT_AND_REPS, null))
        assertEquals(listOf(weight, reps), ExerciseMeasures.orderFor(ExerciseType.WEIGHT_AND_REPS, listOf(time)))
    }

    @Test
    fun `the sample set holds fixed examples in the unit of the weights`() {
        val metric = ExerciseMeasures.sampleSet(UnitSystem.METRIC)
        assertEquals(60.0, UnitConverter.toDisplayWeight(metric.weightKg, UnitSystem.METRIC), 0.0)
        val imperial = ExerciseMeasures.sampleSet(UnitSystem.IMPERIAL)
        assertEquals(135.0, UnitConverter.toDisplayWeight(imperial.weightKg, UnitSystem.IMPERIAL), 0.0)
        assertEquals(8, metric.reps)
        assertEquals(5000.0, metric.distanceMetres, 0.0)
        assertEquals(1500L, metric.durationSeconds)
    }
}
