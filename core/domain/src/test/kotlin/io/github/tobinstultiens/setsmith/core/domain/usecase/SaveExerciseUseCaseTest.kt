package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase.Companion.NEW_EXERCISE
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SaveExerciseUseCaseTest {
    private val day = LocalDate.of(2026, 1, 15)
    private val bench =
        Exercise(id = 1, name = "Barbell Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Barbell Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0), Category(2, "Legs", 0)))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(bench, squat),
            initialSets =
                listOf(
                    set(1, bench.id, weightKg = 100.0, reps = 5, comment = "easy"),
                    set(2, bench.id, weightKg = 0.0, reps = 12),
                    set(3, bench.id, weightKg = 20.0, reps = 0, comment = "hold"),
                    set(4, squat.id, weightKg = 140.0, reps = 3),
                ),
        )
    private val goals = FakeGoalRepository(exercises)
    private val save = SaveExerciseUseCase(exercises, categories, settings, goals)

    private fun set(
        id: Long,
        exerciseId: Long,
        weightKg: Double,
        reps: Int,
        comment: String = "",
    ) = WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = day,
        order = id.toInt(),
        weightKg = weightKg,
        reps = reps,
        comment = comment,
    )

    private fun Exercise.draft(
        name: String = this.name,
        notes: String = this.notes,
        categoryId: Long = this.categoryId,
        type: ExerciseType = this.type,
        weightUnit: ExerciseWeightUnit = this.weightUnit,
    ) = ExerciseDraft(name, notes, categoryId, type, weightUnit)

    private suspend fun weights(exerciseId: Long) = exercises.getLoggedSets(exerciseId).map { it.weightKg }

    @Test
    fun `a new exercise is stored trimmed with all its fields`() =
        runTest {
            val draft =
                ExerciseDraft(
                    " Zercher Squat ",
                    " Bar in the elbows\n",
                    2,
                    ExerciseType.WEIGHT,
                    ExerciseWeightUnit.POUNDS,
                )

            val id = (save(NEW_EXERCISE, draft) as SaveExerciseResult.Saved).id

            assertEquals(
                Exercise(id, "Zercher Squat", 2, ExerciseType.WEIGHT, "Bar in the elbows", ExerciseWeightUnit.POUNDS),
                exercises.getExercise(id),
            )
        }

    @Test
    fun `a new exercise is stored with the equipment of the draft, or with none when the draft has none`() =
        runTest {
            val both = setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL)
            val walk =
                ExerciseDraft("Suitcase Carry", "", 2, ExerciseType.WEIGHT_AND_DISTANCE, ExerciseWeightUnit.APP_DEFAULT)

            val withEquipment = (save(NEW_EXERCISE, walk.copy(equipment = both)) as SaveExerciseResult.Saved).id
            val other = (save(NEW_EXERCISE, walk.copy(name = "Sled Drag")) as SaveExerciseResult.Saved).id
            // A name that names equipment is not guessed from: the draft decides.
            val named = (save(NEW_EXERCISE, walk.copy(name = "Cable Carry")) as SaveExerciseResult.Saved).id

            assertEquals(both, exercises.getExercise(withEquipment)?.equipment)
            assertEquals(emptySet<Equipment>(), exercises.getExercise(other)?.equipment)
            assertEquals(emptySet<Equipment>(), exercises.getExercise(named)?.equipment)
        }

    @Test
    fun `a change sets the equipment of the draft, also to none, and keeps the stored set when the draft has none`() =
        runTest {
            val machine = setOf(Equipment.MACHINE)
            val stored = bench.copy(equipment = setOf(Equipment.BARBELL))
            exercises.updateExercise(ExerciseUpdate(stored, basedOn = bench))

            // The editor of today does not edit equipment: renaming and moving keep it.
            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(name = "Bench", categoryId = 2)),
            )
            assertEquals(stored.copy(name = "Bench", categoryId = 2), exercises.getExercise(bench.id))

            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(name = "Bench").copy(equipment = machine)),
            )
            assertEquals(machine, exercises.getExercise(bench.id)?.equipment)

            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(name = "Bench").copy(equipment = emptySet())),
            )
            assertEquals(emptySet<Equipment>(), exercises.getExercise(bench.id)?.equipment)
            // The other exercise is not touched.
            assertEquals(squat, exercises.getExercise(squat.id))
        }

    @Test
    fun `equipment is not written when the save is refused`() =
        runTest {
            val result = save(bench.id, bench.draft(name = "barbell squat").copy(equipment = setOf(Equipment.CABLE)))

            assertEquals(SaveExerciseResult.InvalidName(ExerciseNameError.TAKEN), result)
            assertEquals(bench, exercises.getExercise(bench.id))
        }

    @Test
    fun `an empty or taken name is refused and nothing is stored`() =
        runTest {
            assertEquals(
                SaveExerciseResult.InvalidName(ExerciseNameError.EMPTY),
                save(NEW_EXERCISE, bench.draft(name = "  ")),
            )
            assertEquals(
                SaveExerciseResult.InvalidName(ExerciseNameError.TAKEN),
                save(NEW_EXERCISE, bench.draft(name = "barbell SQUAT")),
            )
            assertEquals(
                SaveExerciseResult.InvalidName(ExerciseNameError.TAKEN),
                save(bench.id, bench.draft(name = "Barbell Squat ")),
            )
            assertEquals(listOf(bench, squat), listOf(exercises.getExercise(1), exercises.getExercise(2)))
        }

    @Test
    fun `an exercise may be renamed to its own name in other capitals, given notes and moved with its sets`() =
        runTest {
            val result = save(bench.id, bench.draft(name = "BARBELL bench press", notes = "Touch", categoryId = 2))

            assertEquals(SaveExerciseResult.Saved(bench.id), result)
            assertEquals(
                bench.copy(name = "BARBELL bench press", notes = "Touch", categoryId = 2),
                exercises.getExercise(1),
            )
            assertEquals(listOf(100.0, 0.0, 20.0), weights(bench.id))
        }

    @Test
    fun `a category that no longer exists is refused`() =
        runTest {
            assertEquals(
                SaveExerciseResult.CategoryNotFound,
                save(NEW_EXERCISE, bench.draft(name = "X", categoryId = 9)),
            )
            assertEquals(SaveExerciseResult.CategoryNotFound, save(bench.id, bench.draft(categoryId = 9)))
        }

    @Test
    fun `changing an exercise that was deleted meanwhile stores nothing`() =
        runTest {
            assertEquals(SaveExerciseResult.NotFound, save(77, bench.draft(name = "Gone")))
        }

    @Test
    fun `a type change that removes logged values asks first and then removes them`() =
        runTest {
            val draft = bench.draft(type = ExerciseType.REPS)

            val asked = save(bench.id, draft)

            val impact = TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 2, 1, 1)
            assertEquals(SaveExerciseResult.ConfirmTypeChange(impact, countsChanged = false), asked)
            assertEquals(ExerciseType.WEIGHT_AND_REPS, exercises.getExercise(bench.id)?.type)

            assertEquals(SaveExerciseResult.Saved(bench.id), save(bench.id, draft, confirmedTypeChange = impact))
            assertEquals(ExerciseType.REPS, exercises.getExercise(bench.id)?.type)
            // The 20 kg x 0 set had nothing left and is gone with its comment; the others lost their weight only.
            assertEquals(listOf(1L to 5, 2L to 12), exercises.getLoggedSets(bench.id).map { it.id to it.reps })
            assertEquals(listOf("easy", ""), exercises.getLoggedSets(bench.id).map { it.comment })
            assertEquals(listOf(0.0, 0.0), weights(bench.id))
            assertEquals(listOf(140.0), weights(squat.id))
        }

    @Test
    fun `a confirmation of numbers that changed since is asked again with the new numbers`() =
        runTest {
            val draft = bench.draft(type = ExerciseType.REPS)
            val shown = (save(bench.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact
            exercises.setLoggedSets(
                bench.id,
                exercises.getLoggedSets(bench.id) + set(9, bench.id, weightKg = 60.0, reps = 0),
            )

            val result = save(bench.id, draft, confirmedTypeChange = shown)

            assertEquals(
                SaveExerciseResult.ConfirmTypeChange(
                    TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 3, 2, 1),
                    countsChanged = true,
                ),
                result,
            )
            assertEquals(ExerciseType.WEIGHT_AND_REPS, exercises.getExercise(bench.id)?.type)
            assertEquals(4, exercises.getLoggedSets(bench.id).size)
        }

    @Test
    fun `a type change that deletes goals asks first, counts them and deletes only those`() =
        runTest {
            exercises.setLoggedSets(squat.id, emptyList())
            val heavy = goals.addGoal(Goal(exerciseId = squat.id, type = GoalType.MAX_WEIGHT, target = 150.0))!!
            val reps = goals.addGoal(Goal(exerciseId = squat.id, type = GoalType.WORKOUT_REPS, target = 50.0))!!
            val benchGoal = goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 120.0))!!
            val draft = squat.draft(type = ExerciseType.REPS)

            val impact = TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 0, 0, 0, deletedGoals = 1)
            assertEquals(SaveExerciseResult.ConfirmTypeChange(impact, countsChanged = false), save(squat.id, draft))
            assertEquals(listOf(heavy, reps, benchGoal), goals.all.map { it.id })

            assertEquals(SaveExerciseResult.Saved(squat.id), save(squat.id, draft, confirmedTypeChange = impact))
            assertEquals(listOf(reps, benchGoal), goals.all.map { it.id })
            // The goal left applies to the new type, so changing back and forth again asks nothing.
            assertEquals(
                SaveExerciseResult.Saved(squat.id),
                save(squat.id, squat.draft(type = ExerciseType.REPS_AND_TIME)),
            )
            assertEquals(listOf(reps, benchGoal), goals.all.map { it.id })
        }

    @Test
    fun `a type change of an exercise without logged sets asks nothing`() =
        runTest {
            val draft = squat.draft(type = ExerciseType.DISTANCE_AND_TIME)
            exercises.setLoggedSets(squat.id, emptyList())

            assertEquals(SaveExerciseResult.Saved(squat.id), save(squat.id, draft))
            assertEquals(ExerciseType.DISTANCE_AND_TIME, exercises.getExercise(squat.id)?.type)
        }

    @Test
    fun `a type change that only adds fields asks nothing and keeps every value`() =
        runTest {
            val draft = squat.draft(type = ExerciseType.WEIGHT)
            assertTrue(save(squat.id, draft) is SaveExerciseResult.ConfirmTypeChange)
            val weightOnly = (save(squat.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact
            save(squat.id, draft, confirmedTypeChange = weightOnly)

            assertEquals(
                SaveExerciseResult.Saved(squat.id),
                save(squat.id, squat.draft(type = ExerciseType.WEIGHT_AND_TIME)),
            )
            assertEquals(listOf(140.0), weights(squat.id))
        }

    @Test
    fun `a unit change of an exercise with logged weights asks how to treat them`() =
        runTest {
            val draft = bench.draft(weightUnit = ExerciseWeightUnit.POUNDS)

            assertEquals(
                SaveExerciseResult.ChooseWeightUnitMode(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                save(bench.id, draft),
            )
            assertEquals(ExerciseWeightUnit.APP_DEFAULT, exercises.getExercise(bench.id)?.weightUnit)
        }

    @Test
    fun `converting changes the unit and keeps every stored kilogram`() =
        runTest {
            val decision = WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.CONVERT)

            val result = save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.POUNDS), unitDecision = decision)

            assertEquals(SaveExerciseResult.Saved(bench.id), result)
            assertEquals(ExerciseWeightUnit.POUNDS, exercises.getExercise(bench.id)?.weightUnit)
            assertEquals(listOf(100.0, 0.0, 20.0), weights(bench.id))
            assertEquals(null, exercises.writtenUpdates.single().keepNumbers)
        }

    @Test
    fun `keeping the numbers rewrites the stored kilograms so 100 kg becomes 100 lb`() =
        runTest {
            val decision =
                WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)

            save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.POUNDS), unitDecision = decision)

            assertEquals(
                WeightRewrite(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                exercises.writtenUpdates.single().keepNumbers,
            )
            assertEquals(
                listOf(100.0, 0.0, 20.0),
                weights(bench.id).map { UnitConverter.toDisplayWeight(it, UnitSystem.IMPERIAL) },
            )
            assertEquals(listOf(140.0), weights(squat.id))
            assertEquals(listOf("easy", "", "hold"), exercises.getLoggedSets(bench.id).map { it.comment })
            assertEquals(listOf(5, 12, 0), exercises.getLoggedSets(bench.id).map { it.reps })
        }

    @Test
    fun `a decision for another change of unit is not used`() =
        runTest {
            val stale = WeightUnitDecision(UnitSystem.IMPERIAL, UnitSystem.METRIC, WeightUnitChangeMode.KEEP_NUMBERS)

            assertEquals(
                SaveExerciseResult.ChooseWeightUnitMode(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.POUNDS), unitDecision = stale),
            )
        }

    @Test
    fun `switching between app default and the unit it resolves to asks nothing and rewrites nothing`() =
        runTest {
            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.KILOGRAMS)),
            )
            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.APP_DEFAULT)),
            )

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.POUNDS)),
            )

            assertEquals(listOf(100.0, 0.0, 20.0), weights(bench.id))
            assertTrue(exercises.writtenUpdates.all { it.keepNumbers == null })
        }

    @Test
    fun `a unit change without logged weights asks nothing`() =
        runTest {
            exercises.setLoggedSets(bench.id, listOf(set(1, bench.id, weightKg = 0.0, reps = 12)))

            assertEquals(
                SaveExerciseResult.Saved(bench.id),
                save(bench.id, bench.draft(weightUnit = ExerciseWeightUnit.POUNDS)),
            )
        }

    @Test
    fun `a unit change to a type without weight asks nothing about the unit`() =
        runTest {
            val draft = bench.draft(type = ExerciseType.REPS, weightUnit = ExerciseWeightUnit.POUNDS)
            val impact = (save(bench.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact

            assertEquals(SaveExerciseResult.Saved(bench.id), save(bench.id, draft, confirmedTypeChange = impact))
        }

    @Test
    fun `a type change that keeps the weight and a unit change ask both questions, then write both`() =
        runTest {
            val draft = bench.draft(type = ExerciseType.WEIGHT, weightUnit = ExerciseWeightUnit.POUNDS)
            val impact = (save(bench.id, draft) as SaveExerciseResult.ConfirmTypeChange).impact
            assertEquals(TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.WEIGHT, 2, 1, 0), impact)

            assertEquals(
                SaveExerciseResult.ChooseWeightUnitMode(UnitSystem.METRIC, UnitSystem.IMPERIAL),
                save(bench.id, draft, confirmedTypeChange = impact),
            )
            val decision =
                WeightUnitDecision(UnitSystem.METRIC, UnitSystem.IMPERIAL, WeightUnitChangeMode.KEEP_NUMBERS)
            assertEquals(SaveExerciseResult.Saved(bench.id), save(bench.id, draft, impact, decision))

            val sets = exercises.getLoggedSets(bench.id)
            assertEquals(listOf(1L, 3L), sets.map { it.id })
            assertEquals(listOf(0, 0), sets.map { it.reps })
            assertEquals(
                listOf(100.0, 20.0),
                sets.map { UnitConverter.toDisplayWeight(it.weightKg, UnitSystem.IMPERIAL) },
            )
        }
}
