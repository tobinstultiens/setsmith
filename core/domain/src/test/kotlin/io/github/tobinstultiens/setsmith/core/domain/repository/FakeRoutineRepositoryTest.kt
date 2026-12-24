package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fake keeps the contracts of the Room implementation that tests of other layers rely on. */
class FakeRoutineRepositoryTest {
    private val repository = FakeRoutineRepository(exerciseExists = { it != 404L })

    private suspend fun exercisesOf(day: Long) = repository.observeDayExercises(day).first().map { it.exerciseId }

    private suspend fun dayNames(routine: Long) = repository.observeDays(routine).first().map { it.day.name }

    @Test
    fun `names are unique ignoring case and routines are listed by name with their day count`() =
        runTest {
            val legs = repository.addRoutine(Routine(name = "legs"))
            repository.addRoutine(Routine(name = "Arms"))
            repository.addDay(legs, "A")

            val taken = runCatching { repository.addRoutine(Routine(name = "LEGS")) }.exceptionOrNull()
            assertTrue(taken is RoutineNameTakenException)
            assertEquals(
                listOf("Arms" to 0, "legs" to 1),
                repository.observeRoutines().first().map { it.routine.name to it.dayCount },
            )
            assertTrue(repository.updateRoutine(Routine(legs, "Legs", "notes")))
            assertFalse(repository.updateRoutine(Routine(999, "Other")))
        }

    @Test
    fun `days and exercises go at the end, reorders are reconciled and recorded`() =
        runTest {
            val routine = repository.addRoutine(Routine(name = "R"))
            val a = repository.addDay(routine, "A")!!
            val b = repository.addDay(routine, "B")!!
            val c = repository.addDay(routine, "C")!!
            assertNull(repository.addDay(999, "X"))

            repository.reorderDays(routine, listOf(c, a))
            assertEquals(listOf("C", "A", "B"), dayNames(routine))

            assertTrue(repository.addExercisesToDay(a, listOf(1, 404, 2, 1)))
            assertFalse(repository.addExercisesToDay(999, listOf(1)))
            assertEquals(listOf(1L, 2L, 1L), exercisesOf(a))
            val entries = repository.observeDayExercises(a).first()
            repository.reorderDayExercises(a, listOf(entries[2].id, entries[0].id, entries[1].id))
            assertEquals(listOf(1L, 1L, 2L), exercisesOf(a))
            assertEquals(2, repository.reorders.size)
            assertEquals(listOf(c, a), repository.reorders.first())
            assertEquals(0, repository.getDayExerciseCount(b))
        }

    @Test
    fun `an exercise moves to the end of another day of the same routine only`() =
        runTest {
            val routine = repository.addRoutine(Routine(name = "R"))
            val other = repository.addRoutine(Routine(name = "Other"))
            val a = repository.addDay(routine, "A")!!
            val b = repository.addDay(routine, "B")!!
            val elsewhere = repository.addDay(other, "X")!!
            repository.addExercisesToDay(a, listOf(1, 2))
            repository.addExercisesToDay(b, listOf(3))
            val first = repository.observeDayExercises(a).first().first()

            assertFalse(repository.moveExerciseToDay(first.id, elsewhere))
            assertTrue(repository.moveExerciseToDay(first.id, b))

            assertEquals(listOf(2L), exercisesOf(a))
            assertEquals(listOf(3L, 1L), exercisesOf(b))
            assertEquals(emptyList<Long>(), exercisesOf(elsewhere))
            repository.removeExerciseFromDay(first.id)
            assertEquals(listOf(3L), exercisesOf(b))
        }

    @Test
    fun `a day is copied in full to the end of another routine`() =
        runTest {
            val routine = repository.addRoutine(Routine(name = "R"))
            val other = repository.addRoutine(Routine(name = "Other"))
            val a = repository.addDay(routine, "A")!!
            repository.addDay(other, "X")
            repository.addExercisesToDay(a, listOf(1, 2))
            val entries = repository.observeDayExercises(a).first().map { it.id }
            repository.addPredefinedSet(entries[1], PredefinedSetValues(reps = 5))
            repository.createRoutineSuperset(a, entries, SupersetSettings("Pair", CategoryRules.palette[0]))

            val copy = repository.copyDay(a, other)!!

            assertEquals(listOf("X", "A"), dayNames(other))
            assertEquals(listOf("A"), dayNames(routine))
            assertEquals(listOf(1L, 2L), exercisesOf(copy))
            val copied = repository.observeDayExercises(copy).first().map { it.id }
            val copiedSet = repository.observeDayPredefinedSets(copy).first().single()
            assertEquals(copied[1] to 5, copiedSet.routineExerciseId to copiedSet.values.reps)
            val superset = repository.observeDaySupersets(copy).first().single()
            assertEquals(copied to "Pair", superset.routineExerciseIds to superset.name)
            assertEquals(1, repository.observeDaySupersets(a).first().size)

            assertNull(repository.copyDay(999, other))
            assertNull(repository.copyDay(a, 999))
        }

    @Test
    fun `a copy is complete and counted deletes cascade`() =
        runTest {
            val routine = repository.addRoutine(Routine(name = "R", notes = "n"))
            val a = repository.addDay(routine, "A")!!
            val b = repository.addDay(routine, "B")!!
            repository.addExercisesToDay(a, listOf(1, 2))
            repository.addExercisesToDay(b, listOf(2))

            val copy = repository.copyRoutine(routine, "R (copy)")!!
            assertEquals(listOf("A", "B"), dayNames(copy))
            assertEquals(RoutineContents(2, 3), repository.getRoutineContents(copy))
            assertNull(repository.copyRoutine(999, "Nothing"))

            assertEquals(RoutineDayDeletion.Changed(2), repository.deleteDay(a, confirmedExerciseCount = 1))
            assertEquals(RoutineDayDeletion.Deleted(2), repository.deleteDay(a, confirmedExerciseCount = 2))
            val left = RoutineContents(1, 1)
            assertEquals(RoutineDeletion.Changed(left), repository.deleteRoutine(routine, RoutineContents(2, 3)))
            assertEquals(RoutineDeletion.Deleted(left), repository.deleteRoutine(routine, left))
            assertEquals(RoutineDeletion.NotFound, repository.deleteRoutine(routine, RoutineContents(1, 1)))
            assertEquals(emptyList<Long>(), exercisesOf(b))
            assertEquals(RoutineContents(2, 3), repository.getRoutineContents(copy))

            repository.removeExerciseEverywhere(2)
            assertEquals(RoutineContents(2, 1), repository.getRoutineContents(copy))
        }
}
