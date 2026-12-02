package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarFilterTest {
    private val chest = Category(1, "Chest", 1)
    private val legs = Category(2, "Legs", 2)
    private val cardio = Category(3, "Cardio", 3)
    private val bench = Exercise(10, "Bench", 1, ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(20, "Squat", 2, ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(30, "Run", 3, ExerciseType.DISTANCE_AND_TIME)
    private val plank = Exercise(40, "Plank", 2, ExerciseType.TIME)
    private val exercises = listOf(bench, squat, run, plank).associateBy { it.id }
    private val categories = listOf(chest, legs, cardio)
    private val date = LocalDate.of(2026, 12, 2)

    private var nextId = 1L

    private fun day(vararg sets: WorkoutSet) = WorkoutDays.build(sets.toList(), exercises, categories).single()

    private fun set(
        exercise: Exercise,
        weightKg: Double = 0.0,
        reps: Int = 0,
    ) = WorkoutSet(id = nextId++, exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps)

    private fun CalendarFilter.on(
        day: WorkoutDay,
        system: UnitSystem = UnitSystem.METRIC,
    ) = matches(day) { system }

    @Test
    fun `an empty filter is not active and matches every day`() {
        val filter = CalendarFilter()
        assertFalse(filter.isActive)
        assertTrue(filter.on(day(set(bench))))
    }

    @Test
    fun `match all needs every chosen category on the day`() {
        val filter = CalendarFilter(categoryIds = setOf(1, 2), categoryMatch = CategoryMatch.ALL)
        assertTrue(filter.isActive)
        assertTrue(filter.on(day(set(bench), set(squat))))
        assertFalse(filter.on(day(set(bench))))
        assertFalse(filter.on(day(set(bench), set(run))))
    }

    @Test
    fun `match any needs one of the chosen categories`() {
        val filter = CalendarFilter(categoryIds = setOf(1, 2), categoryMatch = CategoryMatch.ANY)
        assertTrue(filter.on(day(set(bench))))
        assertTrue(filter.on(day(set(squat), set(run))))
        assertFalse(filter.on(day(set(run))))
    }

    @Test
    fun `an exercise alone matches the days it was trained`() {
        val filter = CalendarFilter(exerciseId = bench.id)
        assertTrue(filter.isActive)
        assertTrue(filter.on(day(set(bench), set(run))))
        assertFalse(filter.on(day(set(squat))))
    }

    @Test
    fun `the weight criterion needs a set at least that heavy`() {
        val filter = CalendarFilter(exerciseId = bench.id, minWeightKg = 100.0)
        assertTrue(filter.on(day(set(bench, 60.0, 5), set(bench, 100.0, 5))))
        assertTrue(filter.on(day(set(bench, 102.5, 1))))
        assertFalse(filter.on(day(set(bench, 99.9, 5))))
        assertFalse(filter.on(day(set(squat, 140.0, 5))))
    }

    @Test
    fun `the reps criterion needs a set with at least that many reps`() {
        val filter = CalendarFilter(exerciseId = bench.id, minReps = 8)
        assertTrue(filter.on(day(set(bench, 50.0, 8))))
        assertFalse(filter.on(day(set(bench, 50.0, 7), set(bench, 50.0, 3))))
    }

    @Test
    fun `weight and reps must both be met by the same set`() {
        val filter = CalendarFilter(exerciseId = bench.id, minWeightKg = 100.0, minReps = 5)
        assertTrue(filter.on(day(set(bench, 100.0, 5))))
        // One set is heavy enough and another has the reps, but no set has both.
        assertFalse(filter.on(day(set(bench, 110.0, 2), set(bench, 60.0, 10))))
    }

    @Test
    fun `in pounds the criterion is compared as shown, so a set shown as 100 lb reaches 100 lb`() {
        val hundredPounds = UnitConverter.toStoredKilograms(100.0, UnitSystem.IMPERIAL)
        val filter = CalendarFilter(exerciseId = bench.id, minWeightKg = hundredPounds)

        assertTrue(filter.on(day(set(bench, hundredPounds, 5)), UnitSystem.IMPERIAL))
        // A value stored with fewer decimals that is still shown as 100 lb.
        assertTrue(filter.on(day(set(bench, 45.36, 5)), UnitSystem.IMPERIAL))
        assertFalse(filter.on(day(set(bench, 45.0, 5)), UnitSystem.IMPERIAL))
    }

    @Test
    fun `in kilograms 100 kg matches a set shown as 100 kg`() {
        val filter =
            CalendarFilter(
                exerciseId = bench.id,
                minWeightKg = UnitConverter.toStoredKilograms(100.0, UnitSystem.METRIC),
            )
        assertTrue(filter.on(day(set(bench, 100.0, 1))))
        assertTrue(filter.on(day(set(bench, 100.004, 1))))
        assertFalse(filter.on(day(set(bench, 99.99, 1))))
    }

    @Test
    fun `categories and exercise combine with and`() {
        val filter = CalendarFilter(categoryIds = setOf(2), exerciseId = bench.id)
        // Bench was trained but not the Legs category.
        assertFalse(filter.on(day(set(bench))))
        // Legs trained but not the bench.
        assertFalse(filter.on(day(set(squat))))
        assertTrue(filter.on(day(set(bench), set(squat))))
    }

    @Test
    fun `a criterion the exercise type does not record is ignored`() {
        // Run records distance and time: weight and reps criteria cannot apply.
        val filter = CalendarFilter(exerciseId = run.id, minWeightKg = 500.0, minReps = 50)
        assertTrue(filter.on(day(set(run))))
    }

    @Test
    fun `choosing an exercise drops the criteria it does not record`() {
        val full = CalendarFilter(minWeightKg = 80.0, minReps = 5)

        assertEquals(CalendarFilter(exerciseId = 10, minWeightKg = 80.0, minReps = 5), full.forExercise(bench))
        assertEquals(CalendarFilter(exerciseId = 30), full.forExercise(run))
        assertEquals(CalendarFilter(exerciseId = 40), full.forExercise(plank))
        assertEquals(CalendarFilter(), full.forExercise(null))
    }

    @Test
    fun `nothing matching leaves no day`() {
        val days = WorkoutDays.build(listOf(set(bench, 60.0, 5), set(squat, 80.0, 5)), exercises, categories)
        val filter = CalendarFilter(categoryIds = setOf(3), categoryMatch = CategoryMatch.ANY)

        assertEquals(emptyList<WorkoutDay>(), days.filter { filter.matches(it) { UnitSystem.METRIC } })
    }
}
