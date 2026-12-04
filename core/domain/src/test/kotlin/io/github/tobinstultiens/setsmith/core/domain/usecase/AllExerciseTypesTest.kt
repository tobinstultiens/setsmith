package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** Validation, save, update and pre-fill run over every one of the ten exercise types. */
@RunWith(Parameterized::class)
class AllExerciseTypesTest(
    private val type: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }

    private val today = LocalDate.of(2026, 12, 2)
    private val exercise = Exercise(id = 1, name = "Any", categoryId = 1, type = type)
    private val workouts = FakeWorkoutRepository()
    private val save = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())
    private val update = UpdateSetUseCase(workouts, workouts.rebuildRecords())
    private val initialValues = GetInitialSetValuesUseCase(workouts)

    /** Every field filled, so what a type does not record shows up if it leaks into storage. */
    private val everything =
        SetValues(
            weightKg = 80.0,
            reps = 8,
            distanceMetres = 5000.0,
            distanceUnit = DistanceUnit.KILOMETRES,
            durationSeconds = 1500,
        )

    private suspend fun stored() = workouts.observeSetsOn(today, exercise.id).first()

    @Test
    fun `ten types exist`() {
        assertEquals(10, ExerciseType.entries.size)
    }

    @Test
    fun `a set with every field empty or zero cannot be saved`() =
        runTest {
            assertEquals(SaveSetResult.Invalid(SetError.EMPTY), save(exercise, today, SetValues.Empty))
            assertTrue(stored().isEmpty())
        }

    @Test
    fun `a value the type does not record does not make a set valid`() =
        runTest {
            val unrecorded =
                SetValues(
                    weightKg = if (type.hasWeight) 0.0 else 50.0,
                    reps = if (type.hasReps) 0 else 5,
                    distanceMetres = if (type.hasDistance) 0.0 else 100.0,
                    durationSeconds = if (type.hasTime) 0 else 60,
                )
            assertEquals(SaveSetResult.Invalid(SetError.EMPTY), save(exercise, today, unrecorded))
        }

    @Test
    fun `each recorded field alone is enough to save`() =
        runTest {
            val singles =
                listOfNotNull(
                    SetValues(weightKg = 20.0).takeIf { type.hasWeight },
                    SetValues(reps = 5).takeIf { type.hasReps },
                    SetValues(distanceMetres = 400.0).takeIf { type.hasDistance },
                    SetValues(durationSeconds = 90).takeIf { type.hasTime },
                )
            singles.forEach { assertTrue(save(exercise, today, it) is SaveSetResult.Saved) }
            assertEquals(singles.size, stored().size)
        }

    @Test
    fun `save stores the recorded fields as given and the others as zero`() =
        runTest {
            val result = save(exercise, today, everything) as SaveSetResult.Saved

            val set = stored().single()
            assertEquals(result.set, set)
            assertEquals(if (type.hasWeight) 80.0 else 0.0, set.weightKg, 0.0)
            assertEquals(if (type.hasReps) 8 else 0, set.reps)
            assertEquals(if (type.hasDistance) 5000.0 else 0.0, set.distanceMetres, 0.0)
            assertEquals(if (type.hasDistance) DistanceUnit.KILOMETRES else DistanceUnit.METRES, set.distanceUnit)
            assertEquals(if (type.hasTime) 1500L else 0L, set.durationSeconds)
        }

    @Test
    fun `an empty field in a multi-field type is stored as zero`() =
        runTest {
            val onlyFirst =
                when {
                    type.hasWeight -> SetValues(weightKg = 60.0)
                    type.hasReps -> SetValues(reps = 12)
                    type.hasDistance -> SetValues(distanceMetres = 800.0)
                    else -> SetValues(durationSeconds = 45)
                }
            save(exercise, today, onlyFirst)

            assertEquals(onlyFirst.forType(type), SetValues.of(stored().single()))
        }

    @Test
    fun `update rewrites the recorded fields and keeps position, comment and the rest`() =
        runTest {
            val first = (save(exercise, today, everything) as SaveSetResult.Saved).set
            val withComment = first.copy(comment = "ok").also { workouts.updateSetComment(it.id, "ok") }
            save(exercise, today, everything)

            val changed =
                SetValues(
                    weightKg = 82.5,
                    reps = 6,
                    distanceMetres = 1609.344,
                    distanceUnit = DistanceUnit.MILES,
                    durationSeconds = 3723,
                )
            val result = update(exercise, first.id, changed)

            val expected =
                withComment.copy(
                    weightKg = if (type.hasWeight) 82.5 else 0.0,
                    reps = if (type.hasReps) 6 else 0,
                    distanceMetres = if (type.hasDistance) 1609.344 else 0.0,
                    distanceUnit = if (type.hasDistance) DistanceUnit.MILES else DistanceUnit.METRES,
                    durationSeconds = if (type.hasTime) 3723 else 0,
                )
            assertEquals(SaveSetResult.Saved(expected), result)
            assertEquals(expected, workouts.getSet(first.id))
            assertEquals(listOf(1, 2), stored().map { it.order })
        }

    @Test
    fun `update to empty values is refused and changes nothing`() =
        runTest {
            val first = (save(exercise, today, everything) as SaveSetResult.Saved).set

            assertEquals(SaveSetResult.Invalid(SetError.EMPTY), update(exercise, first.id, SetValues.Empty))
            assertEquals(first, workouts.getSet(first.id))
        }

    @Test
    fun `pre-fill takes the last set of the day, then the first of the previous workout`() =
        runTest {
            val earlier = everything.copy(reps = 3)
            save(exercise, today.minusDays(3), earlier)
            save(exercise, today.minusDays(3), everything.copy(reps = 9))
            val metric = UnitSystem.METRIC

            assertEquals(earlier.forType(type), initialValues(exercise.id, today, metric).forType(type))

            save(exercise, today, everything.copy(weightKg = 90.0))
            assertEquals(
                everything.copy(weightKg = 90.0).forType(type),
                initialValues(exercise.id, today, metric).forType(type),
            )
        }

    @Test
    fun `with no history the fields are empty and the unit is the default of the unit system`() =
        runTest {
            assertEquals(
                SetValues(distanceUnit = DistanceUnit.KILOMETRES),
                initialValues(exercise.id, today, UnitSystem.METRIC),
            )
            assertEquals(
                SetValues(distanceUnit = DistanceUnit.MILES),
                initialValues(exercise.id, today, UnitSystem.IMPERIAL),
            )
        }
}
