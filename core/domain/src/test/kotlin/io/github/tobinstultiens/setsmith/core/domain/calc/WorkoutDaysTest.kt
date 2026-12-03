package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class WorkoutDaysTest {
    // The user's order is Legs, Chest, Back, Arms, Core, Cardio (not alphabetical).
    private val categories =
        listOf("Legs", "Chest", "Back", "Arms", "Core", "Cardio").mapIndexed { index, name ->
            Category(id = index + 1L, name = name, color = index)
        }

    // The exercise of category n has id n * 10.
    private val exercises =
        categories.associate { c ->
            val exercise = Exercise(c.id * 10, "${c.name} lift", c.id, ExerciseType.WEIGHT_AND_REPS)
            exercise.id to exercise
        }
    private val day = LocalDate.of(2026, 12, 2)

    private fun set(
        exerciseId: Long,
        date: LocalDate = day,
        id: Long = 0,
        order: Int = 1,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = date, order = order)

    @Test
    fun `a day lists the trained categories once, in the users category order`() {
        val sets = listOf(set(20, id = 1), set(10, id = 2), set(20, id = 3, order = 2), set(30, id = 4))

        val days = WorkoutDays.build(sets, exercises, categories)

        assertEquals(1, days.size)
        assertEquals(listOf("Legs", "Chest", "Back"), days.single().categories.map { it.name })
        // Exercises are in the order they were first logged, sets by their order.
        assertEquals(listOf(20L, 10L, 30L), days.single().exercises.map { it.exercise.id })
        assertEquals(
            listOf(1L, 3L),
            days
                .single()
                .exercises
                .first()
                .sets
                .map { it.id },
        )
    }

    @Test
    fun `a day whose exercises were reordered lists them in the stored order, sets by their order`() {
        // Logged as 20, 10, 30; then reordered to 30, 20, 10 and the sets of 20 renumbered.
        val sets =
            listOf(
                set(20, id = 1, order = 2).copy(exercisePosition = 1),
                set(10, id = 2).copy(exercisePosition = 2),
                set(20, id = 3, order = 1).copy(exercisePosition = 1),
                set(30, id = 4).copy(exercisePosition = 0),
            )

        val day = WorkoutDays.build(sets, exercises, categories).single()

        assertEquals(listOf(30L, 20L, 10L), day.exercises.map { it.exercise.id })
        assertEquals(listOf(3L, 1L), day.exercises[1].sets.map { it.id })
        assertEquals(WorkoutOrder.exerciseIds(sets), day.exercises.map { it.exercise.id })
    }

    @Test
    fun `days are oldest first and a day exists for every date with a set`() {
        val sets = listOf(set(10, day.plusDays(5), 1), set(10, day, 2), set(20, day.plusDays(2), 3))

        val dates = WorkoutDays.build(sets, exercises, categories).map { it.date }

        assertEquals(listOf(day, day.plusDays(2), day.plusDays(5)), dates)
        assertEquals(emptyList<WorkoutDay>(), WorkoutDays.build(emptyList(), exercises, categories))
    }

    @Test
    fun `dots are one per category and a single one with the option on`() {
        val sets = listOf(set(10, id = 1), set(20, id = 2), set(30, id = 3))
        val day = WorkoutDays.build(sets, exercises, categories).single()

        val dots = WorkoutDays.dots(day, oneDot = false)
        assertEquals(listOf("Legs", "Chest", "Back"), dots.categories.map { it.name })
        assertEquals(0, dots.hidden)

        val single = WorkoutDays.dots(day, oneDot = true)
        assertEquals(listOf("Legs"), single.categories.map { it.name })
        assertEquals(0, single.hidden)
    }

    @Test
    fun `a day with more categories than fit shows the cap and counts the rest`() {
        val sets = categories.mapIndexed { index, c -> set(c.id * 10, id = index + 1L) }
        val day = WorkoutDays.build(sets, exercises, categories).single()

        assertEquals(6, day.categories.size)
        val dots = WorkoutDays.dots(day, oneDot = false)
        assertEquals(WorkoutDays.MAX_DOTS, dots.categories.size)
        assertEquals(listOf("Legs", "Chest", "Back", "Arms"), dots.categories.map { it.name })
        assertEquals(2, dots.hidden)
        // Exactly the cap has nothing hidden.
        val four = WorkoutDays.build(sets.take(4), exercises, categories).single()
        assertEquals(0, WorkoutDays.dots(four, oneDot = false).hidden)
    }

    @Test
    fun `the workout count is the number of days with a set in the month`() {
        val sets =
            listOf(
                set(10, LocalDate.of(2026, 11, 30), 1),
                set(10, LocalDate.of(2026, 12, 1), 2),
                set(20, LocalDate.of(2026, 12, 1), 3),
                set(10, LocalDate.of(2026, 12, 31), 4),
                set(10, LocalDate.of(2027, 1, 1), 5),
            )
        val days = WorkoutDays.build(sets, exercises, categories)

        assertEquals(2, WorkoutDays.workoutCount(days, YearMonth.of(2026, 12)))
        assertEquals(1, WorkoutDays.workoutCount(days, YearMonth.of(2027, 1)))
        assertEquals(0, WorkoutDays.workoutCount(days, YearMonth.of(2026, 10)))
        assertEquals(0, WorkoutDays.workoutCount(emptyList(), YearMonth.of(2026, 12)))
    }

    @Test
    fun `a set of an unknown exercise keeps the day but adds no exercise or category`() {
        val days = WorkoutDays.build(listOf(set(999, id = 1)), exercises, categories)

        assertEquals(1, days.size)
        assertEquals(emptyList<WorkoutDayExercise>(), days.single().exercises)
        assertEquals(emptyList<Category>(), days.single().categories)
    }
}
