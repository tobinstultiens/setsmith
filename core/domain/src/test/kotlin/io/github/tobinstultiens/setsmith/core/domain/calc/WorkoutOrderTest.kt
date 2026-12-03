package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WorkoutOrderTest {
    private val day = LocalDate.of(2026, 12, 2)

    private fun set(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int = 0,
        date: LocalDate = day,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = date, order = order, exercisePosition = position)

    @Test
    fun `without positions a day is in the order its exercises were first logged, which is the order before LOG-07`() {
        // Squat (3) was logged first, then bench (7), then squat again: positions all 0, as after the migration
        // of a day whose positions were never written.
        val sets = listOf(set(5, 7, 1), set(4, 3, 2), set(2, 3, 1), set(9, 7, 2))

        assertEquals(listOf(2L, 4L, 5L, 9L), WorkoutOrder.sort(sets).map { it.id })
        assertEquals(listOf(3L, 7L), WorkoutOrder.exerciseIds(sets))
    }

    @Test
    fun `positions order the exercises and set order orders the sets within each`() {
        val sets = listOf(set(1, 3, 1, position = 1), set(2, 3, 2, position = 1), set(3, 7, 2, 0), set(4, 7, 1, 0))

        assertEquals(listOf(4L, 3L, 1L, 2L), WorkoutOrder.sort(sets).map { it.id })
        assertEquals(listOf(7L, 3L), WorkoutOrder.exerciseIds(sets))
    }

    @Test
    fun `sorting several days keeps the days apart and in date order`() {
        val sets = listOf(set(1, 3, 1, 1, day.plusDays(1)), set(2, 7, 1, 0, day.plusDays(1)), set(3, 3, 1, 0))

        assertEquals(listOf(3L, 2L, 1L), WorkoutOrder.sort(sets).map { it.id })
    }

    @Test
    fun `a new exercise goes to the end of the day and an exercise already there keeps its place`() {
        val daySets = listOf(set(1, 3, 1, position = 2), set(2, 7, 1, position = 0), set(3, 7, 2, position = 0))

        assertEquals(0, WorkoutOrder.positionForNewSet(daySets, 7))
        assertEquals(2, WorkoutOrder.positionForNewSet(daySets, 3))
        assertEquals(3, WorkoutOrder.positionForNewSet(daySets, 11))
        assertEquals(0, WorkoutOrder.positionForNewSet(emptyList(), 11))
    }

    @Test
    fun `reordering sets renumbers them from 1 in the new order`() {
        assertEquals(
            mapOf(30L to 1, 10L to 2, 20L to 3),
            WorkoutOrder.renumbered(listOf(30, 10, 20), listOf(10, 20, 30)),
        )
    }

    @Test
    fun `reordering sets reconciles with sets added or deleted since the list was shown`() {
        // On screen: 10 20 30. Meanwhile 20 was deleted and 40 added; the drop asked for 30 20 10.
        assertEquals(
            mapOf(30L to 1, 10L to 2, 40L to 3),
            WorkoutOrder.renumbered(listOf(30, 20, 10), listOf(10, 30, 40)),
        )
    }

    @Test
    fun `reordering exercises gives positions from 0 and keeps an exercise logged meanwhile at the end`() {
        assertEquals(mapOf(7L to 0, 3L to 1), WorkoutOrder.positions(listOf(7, 3), listOf(3, 7)))
        assertEquals(
            mapOf(7L to 0, 3L to 1, 11L to 2),
            WorkoutOrder.positions(requested = listOf(7, 99, 3), stored = listOf(3, 7, 11)),
        )
    }

    @Test
    fun `add, reorder, remove and re-add follow the rules on the fake, which keeps the repository's contract`() =
        runTest {
            val workouts = FakeWorkoutRepository()

            suspend fun order() = WorkoutOrder.exerciseIds(workouts.observeSetsOn(day).first())

            workouts.addSet(WorkoutSet(exerciseId = 1, date = day))
            workouts.addSet(WorkoutSet(exerciseId = 2, date = day))
            val third = workouts.addSet(WorkoutSet(exerciseId = 3, date = day))
            assertEquals("added at the end", listOf(1L, 2L, 3L), order())

            workouts.reorderExercises(day, listOf(3, 1, 2))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = day))
            assertEquals("reordered; a further set keeps its exercise's place", listOf(3L, 1L, 2L), order())

            workouts.deleteSet(third.id)
            assertEquals("its last set deleted, the exercise leaves the order", listOf(1L, 2L), order())

            workouts.addSet(WorkoutSet(exerciseId = 3, date = day))
            assertEquals("logged again, it comes back at the end", listOf(1L, 2L, 3L), order())
            workouts.addSet(WorkoutSet(exerciseId = 4, date = day))
            assertEquals(listOf(1L, 2L, 3L, 4L), order())
        }
}
