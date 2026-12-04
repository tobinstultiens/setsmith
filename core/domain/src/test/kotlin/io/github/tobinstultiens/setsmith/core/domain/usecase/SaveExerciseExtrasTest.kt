package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase.Companion.NEW_EXERCISE
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Saving an exercise's permanent extras (EXR-03) through the editor's use case. */
class SaveExerciseExtrasTest {
    private val day = LocalDate.of(2026, 1, 15)
    private val bench =
        Exercise(
            id = 1,
            name = "Barbell Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            notes = "Pause",
            link = "https://example.com/bench",
            weightIncrementKg = 2.5,
            restSeconds = 120,
            defaultGraph = GraphMetric.ESTIMATED_ONE_REP_MAX,
            isFavourite = true,
        )
    private val categories = FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0)))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(bench),
            initialSets = listOf(WorkoutSet(id = 1, exerciseId = 1, date = day, weightKg = 100.0, reps = 5)),
        )
    private val save = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises))

    /** The draft the editor makes of [exercise] when nothing is changed. */
    private fun draftOf(exercise: Exercise) =
        ExerciseDraft(
            name = exercise.name,
            notes = exercise.notes,
            categoryId = exercise.categoryId,
            type = exercise.type,
            weightUnit = exercise.weightUnit,
            link = exercise.link,
            restSeconds = exercise.restSeconds ?: 0,
            defaultGraph = exercise.defaultGraph,
            isFavourite = exercise.isFavourite,
        )

    @Test
    fun `a new exercise stores every extra, the increment read in its own unit`() =
        runTest {
            val draft =
                ExerciseDraft(
                    name = "Curl",
                    notes = "",
                    categoryId = 1,
                    type = ExerciseType.WEIGHT_AND_REPS,
                    weightUnit = ExerciseWeightUnit.POUNDS,
                    link = "  https://example.com/curl ",
                    weightIncrement = 2.5,
                    restSeconds = 90,
                    defaultGraph = GraphMetric.MAX_WEIGHT,
                    isFavourite = true,
                )

            val id = (save(NEW_EXERCISE, draft) as SaveExerciseResult.Saved).id

            val stored = exercises.getExercise(id)!!
            assertEquals("https://example.com/curl", stored.link)
            assertEquals(1.134, stored.weightIncrementKg!!, 0.0)
            assertEquals(2.5, UnitConverter.toDisplayWeight(stored.weightIncrementKg!!, UnitSystem.IMPERIAL), 0.0)
            assertEquals(90L, stored.restSeconds)
            assertEquals(GraphMetric.MAX_WEIGHT, stored.defaultGraph)
            assertEquals(true, stored.isFavourite)
        }

    @Test
    fun `saving without changes keeps every extra exactly`() =
        runTest {
            assertEquals(SaveExerciseResult.Saved(bench.id), save(bench.id, draftOf(bench)))

            assertEquals(bench, exercises.getExercise(bench.id))
        }

    @Test
    fun `an invalid link, increment or rest time stores nothing`() =
        runTest {
            val invalid =
                listOf(
                    draftOf(bench).copy(link = "javascript:alert(1)") to LinkError.NOT_WEB,
                    draftOf(bench).copy(link = "https://") to LinkError.MALFORMED,
                    draftOf(bench).copy(weightIncrement = 0.0, weightIncrementEdited = true) to null,
                    draftOf(bench).copy(restSeconds = 1801) to null,
                )
            for ((draft, linkError) in invalid) {
                assertEquals(SaveExerciseResult.InvalidExtras(linkError), save(bench.id, draft))
                assertEquals(SaveExerciseResult.InvalidExtras(linkError), save(NEW_EXERCISE, draft.copy(name = "New")))
            }
            assertEquals(bench, exercises.getExercise(bench.id))
            assertEquals(1, exercises.observeExercisesCount())
        }

    @Test
    fun `emptied fields store no link, no own increment and no rest time`() =
        runTest {
            val draft =
                draftOf(bench).copy(link = " ", weightIncrement = null, weightIncrementEdited = true, restSeconds = 0)

            save(bench.id, draft)

            val stored = exercises.getExercise(bench.id)!!
            assertEquals("", stored.link)
            assertEquals(null, stored.weightIncrementKg)
            assertEquals(null, stored.restSeconds)
        }

    @Test
    fun `a type change clears a default graph that no longer applies in the same write`() =
        runTest {
            val draft = draftOf(bench).copy(type = ExerciseType.WEIGHT)
            val impact = (save(bench.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact

            assertEquals(SaveExerciseResult.Saved(bench.id), save(bench.id, draft, confirmedTypeChange = impact))

            val update = exercises.writtenUpdates.single()
            assertEquals(null, update.exercise.defaultGraph)
            assertEquals(ExerciseType.WEIGHT, update.exercise.type)
            assertEquals(null, exercises.getExercise(bench.id)!!.defaultGraph)
        }

    @Test
    fun `a type change keeps a default graph that still applies`() =
        runTest {
            exercises.updateExercise(
                ExerciseUpdate(
                    bench.copy(defaultGraph = GraphMetric.MAX_WEIGHT),
                    bench,
                ),
            )
            val stored = exercises.getExercise(bench.id)!!
            val draft = draftOf(stored).copy(type = ExerciseType.WEIGHT)
            val impact = (save(bench.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact

            save(bench.id, draft, confirmedTypeChange = impact)

            assertEquals(GraphMetric.MAX_WEIGHT, exercises.getExercise(bench.id)!!.defaultGraph)
        }

    @Test
    fun `an untouched increment follows a unit change like the logged weights`() =
        runTest {
            val draft = draftOf(bench).copy(weightUnit = ExerciseWeightUnit.POUNDS)

            // Convert: 2.5 kg stays 2.5 kg, shown as 5.51 lb.
            val convert = WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.CONVERT)
            save(bench.id, draft, unitDecision = convert)
            assertEquals(2.5, exercises.getExercise(bench.id)!!.weightIncrementKg!!, 0.0)

            // Back to kilograms keeping the numbers: 5.51 lb becomes 5.51 kg.
            val keep =
                WeightUnitDecision(UnitSystem.IMPERIAL, UnitSystem.METRIC, WeightUnitChangeMode.KEEP_NUMBERS)
            save(bench.id, draftOf(bench).copy(weightUnit = ExerciseWeightUnit.KILOGRAMS), unitDecision = keep)
            assertEquals(5.51, exercises.getExercise(bench.id)!!.weightIncrementKg!!, 0.0)
        }

    @Test
    fun `an increment typed together with a unit change is read in the new unit`() =
        runTest {
            val draft =
                draftOf(bench).copy(
                    weightUnit = ExerciseWeightUnit.POUNDS,
                    weightIncrement = 2.5,
                    weightIncrementEdited = true,
                )
            val keep = WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)

            save(bench.id, draft, unitDecision = keep)

            val stored = exercises.getExercise(bench.id)!!.weightIncrementKg!!
            assertEquals(2.5, UnitConverter.toDisplayWeight(stored, UnitSystem.IMPERIAL), 0.0)
        }

    @Test
    fun `the editor keeps the bar weight the plate calculator stored, also across a unit change`() =
        runTest {
            exercises.setBarWeight(bench.id, 15.0)

            save(bench.id, draftOf(bench).copy(name = "Bench", notes = "No pause"))
            assertEquals(15.0, exercises.getExercise(bench.id)!!.barWeightKg!!, 0.0)

            // The bar is a physical object: its kilograms stay whatever the logged numbers do.
            val keep = WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)
            save(bench.id, draftOf(bench).copy(weightUnit = ExerciseWeightUnit.POUNDS), unitDecision = keep)
            assertEquals(15.0, exercises.getExercise(bench.id)!!.barWeightKg!!, 0.0)
        }

    private suspend fun FakeExerciseRepository.observeExercisesCount(): Int = observeExercises().first().size
}
