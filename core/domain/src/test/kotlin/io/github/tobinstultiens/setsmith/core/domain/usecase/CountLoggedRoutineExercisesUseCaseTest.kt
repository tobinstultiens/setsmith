package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CountLoggedRoutineExercisesUseCaseTest {
    private val monday = LocalDate.of(2026, 11, 30)
    private val routines = FakeRoutineRepository()
    private val workouts = FakeWorkoutRepository()
    private val dayId =
        runBlocking {
            val routine = routines.addRoutine(Routine(name = "Upper Lower"))
            routines.addDay(routine, "Upper")!!.also { routines.addExercisesToDay(it, listOf(10, 11, 12)) }
        }
    private val countLogged = CountLoggedRoutineExercisesUseCase(routines, workouts)

    @Test
    fun `a date without any of the day's exercises has none logged`() =
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 99, date = monday))

            assertEquals(0, countLogged(dayId, monday))
        }

    @Test
    fun `each exercise of the day that the date has counts once, however many sets`() =
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 10, date = monday))
            workouts.addSet(WorkoutSet(exerciseId = 10, date = monday))
            workouts.addSet(WorkoutSet(exerciseId = 12, date = monday))
            workouts.addSet(WorkoutSet(exerciseId = 11, date = monday.plusDays(1)))

            assertEquals(2, countLogged(dayId, monday))
        }
}
