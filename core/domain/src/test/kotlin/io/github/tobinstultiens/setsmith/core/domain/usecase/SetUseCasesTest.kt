package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SetUseCasesTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts = FakeWorkoutRepository()
    private val save = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())
    private val update = UpdateSetUseCase(workouts, workouts.rebuildRecords())
    private val initialValues = GetInitialSetValuesUseCase(workouts)

    private suspend fun setsToday() = workouts.observeSetsOn(today, bench.id).first()

    @Test
    fun `saving the same values twice stores two sets`() =
        runTest {
            save(bench, today, SetValues(80.0, 8))
            save(bench, today, SetValues(80.0, 8))

            assertEquals(listOf(1, 2), setsToday().map { it.order })
            assertEquals(listOf(80.0, 80.0), setsToday().map { it.weightKg })
        }

    @Test
    fun `an empty set is not saved`() =
        runTest {
            val result = save(bench, today, SetValues(0.0, 0))

            assertEquals(SaveSetResult.Invalid(SetError.EMPTY), result)
            assertTrue(setsToday().isEmpty())
        }

    @Test
    fun `zero weight with reps is saved`() =
        runTest {
            assertTrue(save(bench, today, SetValues(0.0, 10)) is SaveSetResult.Saved)
            assertEquals(1, setsToday().size)
        }

    @Test
    fun `update changes the values and keeps position and comment`() =
        runTest {
            val first =
                workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 80.0, reps = 8, comment = "ok"))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 85.0, reps = 5))

            update(bench, first.id, SetValues(82.5, 6))

            assertEquals(first.copy(weightKg = 82.5, reps = 6, isPersonalRecord = true), workouts.getSet(first.id))
        }

    @Test
    fun `update to empty values is refused and changes nothing`() =
        runTest {
            val first = workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 80.0, reps = 8))

            val result = update(bench, first.id, SetValues(0.0, 0))

            assertEquals(SaveSetResult.Invalid(SetError.EMPTY), result)
            assertEquals(first, workouts.getSet(first.id))
        }

    @Test
    fun `update of a missing set says so`() =
        runTest {
            assertEquals(SaveSetResult.NotFound, update(bench, 99, SetValues(80.0, 8)))
        }

    @Test
    fun `without sets today and without history the fields are empty`() =
        runTest {
            assertEquals(SetValues(distanceUnit = DistanceUnit.KILOMETRES), initialValues(1, today, UnitSystem.METRIC))
        }

    @Test
    fun `without sets today the fields take the first set of the most recent earlier workout`() =
        runTest {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(10), weightKg = 50.0, reps = 10))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(4), weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(4), weightKg = 90.0, reps = 3))
            workouts.addSet(WorkoutSet(exerciseId = 2, date = today.minusDays(1), weightKg = 20.0, reps = 20))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.plusDays(1), weightKg = 70.0, reps = 7))

            assertEquals(SetValues(80.0, 8), initialValues(1, today, UnitSystem.METRIC))
        }

    @Test
    fun `with sets today the fields take the last saved set`() =
        runTest {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(4), weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 60.0, reps = 12))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 65.0, reps = 10))

            assertEquals(SetValues(65.0, 10), initialValues(1, today, UnitSystem.METRIC))
        }
}
