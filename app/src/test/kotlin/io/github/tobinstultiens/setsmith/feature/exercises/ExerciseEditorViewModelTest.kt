package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorViewModelTest {
    private val day = LocalDate.of(2026, 1, 15)
    private val chest = Category(id = 1, name = "Chest", color = 0, position = 1)
    private val legs = Category(id = 2, name = "Legs", color = 0, position = 0)
    private val bench =
        Exercise(id = 1, name = "Barbell Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Barbell Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)

    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val settings =
        FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC, initialCategoryOrder = CategoryOrder.MANUAL)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(bench, squat),
            initialSets =
                listOf(
                    set(1, weightKg = 100.0, reps = 5, comment = "easy"),
                    set(2, weightKg = 0.0, reps = 12),
                    set(3, weightKg = 20.0, reps = 0, comment = "hold"),
                ),
        )

    private val goals = FakeGoalRepository(exercises)

    private fun set(
        id: Long,
        weightKg: Double,
        reps: Int,
        comment: String = "",
    ) = WorkoutSet(
        id = id,
        exerciseId = bench.id,
        date = day,
        order = id.toInt(),
        weightKg = weightKg,
        reps = reps,
        comment = comment,
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: ExerciseEditorKey = ExerciseEditorKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): ExerciseEditorViewModel {
        val ordered = ObserveCategoriesInOrderUseCase(categories, settings)
        val viewModel =
            ExerciseEditorViewModel(
                key = key,
                exercises = exercises,
                orderedCategories = ordered,
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, goals),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TestScope.editBench(savedState: SavedStateHandle = SavedStateHandle()) =
        viewModel(ExerciseEditorKey(exerciseId = bench.id), savedState)

    @Test
    fun `a new exercise starts empty in the first category of the user's order, or in the one it was opened from`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isNew)
            assertEquals("", state.name)
            assertEquals(legs.id, state.categoryId)
            assertEquals(listOf("Legs", "Chest"), state.categories.map { it.name })
            assertEquals(ExerciseType.WEIGHT_AND_REPS, state.type)
            assertEquals(ExerciseWeightUnit.APP_DEFAULT, state.weightUnit)
            assertTrue(state.showsWeightUnit)
            assertNull(state.nameError)
            assertFalse(state.canSave)

            assertEquals(chest.id, viewModel(ExerciseEditorKey(categoryId = chest.id)).uiState.value.categoryId)
        }

    @Test
    fun `a new exercise is saved with every field and the editor finishes`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange(" Zercher Squat ")
            viewModel.onNotesChange("Bar in the elbows")
            viewModel.onTypeChange(ExerciseType.WEIGHT)
            viewModel.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            val stored = exercises.loggedSets.let { exercises.getExercise(3) }
            assertEquals(
                Exercise(
                    3,
                    "Zercher Squat",
                    legs.id,
                    ExerciseType.WEIGHT,
                    "Bar in the elbows",
                    ExerciseWeightUnit.POUNDS,
                ),
                stored,
            )
        }

    @Test
    fun `the unit is only offered for types that record weight`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onTypeChange(ExerciseType.DISTANCE_AND_TIME)

            assertFalse(viewModel.uiState.value.showsWeightUnit)
        }

    @Test
    fun `a taken name is shown at once and refused, an empty one after editing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNameChange("barbell squat")

            assertEquals(ExerciseNameError.TAKEN, viewModel.uiState.value.nameError)
            assertFalse(viewModel.uiState.value.canSave)
            viewModel.save()
            assertFalse(viewModel.uiState.value.isFinished)

            viewModel.onNameChange("  ")
            assertEquals(ExerciseNameError.EMPTY, viewModel.uiState.value.nameError)
        }

    @Test
    fun `save and new keeps category, type and unit and empties name and notes`() =
        runTest {
            val viewModel = viewModel(ExerciseEditorKey(categoryId = chest.id))
            viewModel.onNameChange("Floor Press")
            viewModel.onNotesChange("Pause")
            viewModel.onTypeChange(ExerciseType.WEIGHT)
            viewModel.onWeightUnitChange(ExerciseWeightUnit.KILOGRAMS)
            val generation = viewModel.uiState.value.formGeneration

            viewModel.saveAndNew()

            val state = viewModel.uiState.value
            assertFalse(state.isFinished)
            assertEquals("", state.name)
            assertEquals("", state.notes)
            assertEquals(chest.id, state.categoryId)
            assertEquals(ExerciseType.WEIGHT, state.type)
            assertEquals(ExerciseWeightUnit.KILOGRAMS, state.weightUnit)
            assertEquals("Floor Press", state.lastSaved)
            assertEquals(generation + 1, state.formGeneration)
            assertNull(state.nameError)
            assertEquals(ExerciseType.WEIGHT, exercises.getExercise(3)?.type)

            viewModel.onNameChange("Board Press")
            viewModel.saveAndNew()
            assertEquals(listOf("Board Press", "Floor Press"), listOf(4L, 3L).map { exercises.getExercise(it)?.name })
        }

    @Test
    fun `an existing exercise is loaded, renamed in other capitals and moved`() =
        runTest {
            val viewModel = editBench()
            assertEquals("Barbell Bench Press", viewModel.uiState.value.name)
            assertFalse(viewModel.uiState.value.isNew)

            viewModel.onNameChange("BARBELL bench press")
            viewModel.onCategoryChange(legs.id)
            assertNull(viewModel.uiState.value.nameError)
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(
                bench.copy(name = "BARBELL bench press", categoryId = legs.id),
                exercises.getExercise(bench.id),
            )
            assertEquals(3, exercises.getLoggedSets(bench.id).size)
        }

    @Test
    fun `a type change asks with the counts, cancel changes nothing and confirm removes the fields`() =
        runTest {
            val viewModel = editBench()
            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.save()

            val impact = TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 2, 1, 1)
            assertEquals(PendingTypeChange(impact, countsChanged = false), viewModel.uiState.value.typeChange)
            assertFalse(viewModel.uiState.value.isFinished)

            viewModel.dismissTypeChange()
            assertNull(viewModel.uiState.value.typeChange)
            assertEquals(ExerciseType.WEIGHT_AND_REPS, exercises.getExercise(bench.id)?.type)
            assertEquals(3, exercises.getLoggedSets(bench.id).size)

            viewModel.save()
            viewModel.confirmTypeChange()

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(ExerciseType.REPS, exercises.getExercise(bench.id)?.type)
            assertEquals(listOf("easy", ""), exercises.getLoggedSets(bench.id).map { it.comment })
        }

    @Test
    fun `a type change counts the goals it deletes, also after the app is restored, and deletes them`() =
        runTest {
            val heavy = goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 120.0))!!
            val reps = goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 40.0))!!
            val savedState = SavedStateHandle()
            val viewModel = editBench(savedState)
            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.save()

            val impact = TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 2, 1, 1, deletedGoals = 1)
            assertEquals(PendingTypeChange(impact, countsChanged = false), viewModel.uiState.value.typeChange)
            val restored = editBench(savedState.copied())
            assertEquals(PendingTypeChange(impact, countsChanged = false), restored.uiState.value.typeChange)
            assertEquals(listOf(heavy, reps), goals.all.map { it.id })

            restored.confirmTypeChange()

            assertTrue(restored.uiState.value.isFinished)
            assertEquals(listOf(reps), goals.all.map { it.id })
        }

    @Test
    fun `a type change confirmation saved before goals existed is read as deleting no goals`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = editBench(savedState)
            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.save()
            // What an older version of the app kept: three counts.
            savedState["typeChange"] = intArrayOf(2, 1, 1)

            val restored = editBench(savedState.copied())

            val impact = TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 2, 1, 1)
            assertEquals(PendingTypeChange(impact, countsChanged = false), restored.uiState.value.typeChange)
        }

    @Test
    fun `counts that changed before the confirmation are shown again and nothing is written`() =
        runTest {
            val viewModel = editBench()
            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.save()
            exercises.setLoggedSets(bench.id, exercises.getLoggedSets(bench.id) + set(4, weightKg = 60.0, reps = 0))

            viewModel.confirmTypeChange()

            val shown = viewModel.uiState.value.typeChange
            assertEquals(
                PendingTypeChange(
                    TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 3, 2, 1),
                    countsChanged = true,
                ),
                shown,
            )
            assertEquals(ExerciseType.WEIGHT_AND_REPS, exercises.getExercise(bench.id)?.type)
            assertEquals(4, exercises.getLoggedSets(bench.id).size)

            viewModel.confirmTypeChange()
            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(2, exercises.getLoggedSets(bench.id).size)
        }

    @Test
    fun `a unit change asks with the example, and converting keeps the stored kilograms`() =
        runTest {
            val viewModel = editBench()
            viewModel.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            viewModel.save()

            val question = viewModel.uiState.value.unitChange!!
            assertEquals(PendingUnitChange(UnitSystem.METRIC, UnitSystem.IMPERIAL), question)
            assertEquals(100.0, question.example, 0.0)
            assertEquals(220.46, question.convertedExample, 0.0)

            viewModel.chooseWeightUnitMode(WeightUnitChangeMode.CONVERT)

            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(ExerciseWeightUnit.POUNDS, exercises.getExercise(bench.id)?.weightUnit)
            assertEquals(listOf(100.0, 0.0, 20.0), exercises.getLoggedSets(bench.id).map { it.weightKg })
        }

    @Test
    fun `keeping the numbers turns 100 kg into 100 lb, and cancelling the question changes nothing`() =
        runTest {
            val viewModel = editBench()
            viewModel.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            viewModel.save()
            viewModel.dismissWeightUnitChange()
            assertNull(viewModel.uiState.value.unitChange)
            assertEquals(ExerciseWeightUnit.APP_DEFAULT, exercises.getExercise(bench.id)?.weightUnit)

            viewModel.save()
            viewModel.chooseWeightUnitMode(WeightUnitChangeMode.KEEP_NUMBERS)

            assertEquals(
                listOf(100.0, 0.0, 20.0),
                exercises
                    .getLoggedSets(
                        bench.id,
                    ).map { UnitConverter.toDisplayWeight(it.weightKg, UnitSystem.IMPERIAL) },
            )
        }

    @Test
    fun `app default and the unit it resolves to ask nothing`() =
        runTest {
            val viewModel = editBench()
            viewModel.onWeightUnitChange(ExerciseWeightUnit.KILOGRAMS)
            viewModel.save()

            assertNull(viewModel.uiState.value.unitChange)
            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `delete states the count and a count that changed before confirming is shown again`() =
        runTest {
            val viewModel = editBench()
            viewModel.requestDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(3), false), viewModel.uiState.value.deletion)

            exercises.setLoggedSets(bench.id, exercises.getLoggedSets(bench.id).dropLast(1))
            viewModel.confirmDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(2), true), viewModel.uiState.value.deletion)
            assertEquals(bench, exercises.getExercise(bench.id))

            viewModel.confirmDelete()
            assertTrue(viewModel.uiState.value.isFinished)
            assertNull(exercises.getExercise(bench.id))
            assertTrue(exercises.getLoggedSets(bench.id).isEmpty())
        }

    @Test
    fun `delete counts the goals of the exercise and a goal added meanwhile is shown again`() =
        runTest {
            val viewModel = editBench()
            viewModel.requestDelete()
            assertEquals(
                0,
                viewModel.uiState.value.deletion
                    ?.contents
                    ?.goalCount,
            )

            viewModel.dismissDelete()
            goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 120.0))
            goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 30.0))
            goals.addGoal(Goal(exerciseId = squat.id, type = GoalType.MAX_WEIGHT, target = 150.0))
            viewModel.requestDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(3, 0, 2), false), viewModel.uiState.value.deletion)

            // The confirmation counted two goals; a third makes the delete refuse and show the new number.
            goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_VOLUME, target = 5000.0))
            viewModel.confirmDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(3, 0, 3), true), viewModel.uiState.value.deletion)
            assertEquals(bench, exercises.getExercise(bench.id))

            viewModel.confirmDelete()
            assertTrue(viewModel.uiState.value.isFinished)
            assertEquals(listOf(squat.id), goals.all.map { it.exerciseId })
        }

    @Test
    fun `every field and an open confirmation survive the app being restored`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = editBench(savedState)
            first.onNameChange("Bench (paused)")
            first.onNotesChange("2 s")
            first.onCategoryChange(legs.id)
            first.onTypeChange(ExerciseType.REPS)
            first.save()
            val before = first.uiState.value
            assertTrue(before.typeChange != null)

            // A new ViewModel on the same saved state: what the system restores after the process was killed.
            val restored = editBench(savedState.copied())
            val after = restored.uiState.value

            assertEquals(before, after)
            assertEquals("Bench (paused)", after.name)
            assertEquals(
                PendingTypeChange(TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, 2, 1, 1), false),
                after.typeChange,
            )

            restored.confirmTypeChange()
            assertEquals(
                bench.copy(name = "Bench (paused)", notes = "2 s", categoryId = legs.id, type = ExerciseType.REPS),
                exercises.getExercise(bench.id),
            )
        }

    @Test
    fun `an open unit question and delete confirmation survive the app being restored`() =
        runTest {
            val savedState = SavedStateHandle()
            editBench(savedState).apply {
                onWeightUnitChange(ExerciseWeightUnit.POUNDS)
                save()
            }
            val restoredState = savedState.copied()
            val restored = editBench(restoredState)
            assertEquals(PendingUnitChange(UnitSystem.METRIC, UnitSystem.IMPERIAL), restored.uiState.value.unitChange)

            restored.dismissWeightUnitChange()
            goals.addGoal(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 120.0))
            restored.requestDelete()
            val again = editBench(restoredState.copied())
            assertEquals(PendingExerciseDeletion(ExerciseContents(3, 0, 1), false), again.uiState.value.deletion)
            assertEquals(ExerciseWeightUnit.POUNDS, again.uiState.value.weightUnit)
        }

    @Test
    fun `an exercise deleted meanwhile closes the editor`() =
        runTest {
            assertTrue(viewModel(ExerciseEditorKey(exerciseId = 77)).uiState.value.isFinished)
        }

    // What the system hands a new ViewModel after the process was killed: the saved values, not the old handle.
    private fun SavedStateHandle.copied() = SavedStateHandle(keys().associateWith { get<Any>(it) })
}
