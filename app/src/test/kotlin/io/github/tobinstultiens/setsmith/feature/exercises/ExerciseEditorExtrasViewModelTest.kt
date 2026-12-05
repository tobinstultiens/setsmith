package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.IncrementError
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimeError
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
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

/** The exercise editor's permanent extras (EXR-03): link, increment, rest time, default graph, star. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseEditorExtrasViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0)
    private val bench =
        Exercise(
            id = 1,
            name = "Barbell Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            link = "https://example.com/bench",
            weightIncrementKg = 1.25,
            restSeconds = 120,
            defaultGraph = GraphMetric.ESTIMATED_ONE_REP_MAX,
            isFavourite = true,
        )
    private val categories = FakeCategoryRepository(listOf(chest))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(bench),
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = LocalDate.of(2026, 1, 15), weightKg = 100.0, reps = 5),
                ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: ExerciseEditorKey = ExerciseEditorKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): ExerciseEditorViewModel {
        val viewModel =
            ExerciseEditorViewModel(
                key = key,
                exercises = exercises,
                orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TestScope.editBench(savedState: SavedStateHandle = SavedStateHandle()) =
        viewModel(ExerciseEditorKey(exerciseId = bench.id), savedState)

    @Test
    fun `a new exercise in pounds is saved with every extra, the increment read in pounds and stored in kilograms`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(UnitSystem.METRIC, viewModel.uiState.value.incrementUnit)
            assertEquals(2.5, viewModel.uiState.value.appIncrement, 0.0)
            assertNull(viewModel.uiState.value.weightIncrement)

            viewModel.onNameChange("Incline Press")
            viewModel.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            // The field now stands for pounds, and empty means the app's pound increment.
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.incrementUnit)
            assertEquals(5.0, viewModel.uiState.value.appIncrement, 0.0)
            viewModel.onLinkChange("  https://example.com/incline  ")
            viewModel.onIncrementChange(2.5)
            viewModel.onRestChange(150)
            viewModel.onDefaultGraphChange(GraphMetric.MAX_WEIGHT)
            viewModel.onFavouriteChange(true)
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            val stored = exercises.getExercise(2)!!
            assertEquals("https://example.com/incline", stored.link)
            assertEquals(UnitConverter.toStoredKilograms(2.5, UnitSystem.IMPERIAL), stored.weightIncrementKg!!, 0.0)
            assertEquals(2.5, UnitConverter.toDisplayWeight(stored.weightIncrementKg!!, UnitSystem.IMPERIAL), 0.0)
            assertEquals(150L, stored.restSeconds)
            assertEquals(GraphMetric.MAX_WEIGHT, stored.defaultGraph)
            assertTrue(stored.isFavourite)
        }

    @Test
    fun `a refused link, a zero increment or a rest time above 30 minutes is shown at its field and stores nothing`() =
        runTest {
            val viewModel = editBench()
            val cases: List<Pair<() -> Unit, (ExerciseEditorUiState) -> Any?>> =
                listOf(
                    { viewModel.onLinkChange("javascript:alert(1)") } to { it.linkError },
                    { viewModel.onLinkChange("ftp://example.com/a.mp4") } to { it.linkError },
                    { viewModel.onLinkChange("https://") } to { it.linkError },
                    { viewModel.onIncrementChange(0.0) } to { it.incrementError },
                    { viewModel.onRestChange(30 * 60 + 1L) } to { it.restError },
                )
            val expected =
                listOf(LinkError.NOT_WEB, LinkError.NOT_WEB, LinkError.MALFORMED, IncrementError.NOT_ABOVE_ZERO)

            cases.forEachIndexed { index, (change, error) ->
                change()
                val state = viewModel.uiState.value
                assertEquals(expected.getOrElse(index) { RestTimeError.TOO_LONG }, error(state))
                assertFalse(state.canSave)
                viewModel.save()
                assertFalse(viewModel.uiState.value.isFinished)
                assertEquals(bench, exercises.getExercise(bench.id))
                // Put the field right again before the next case.
                viewModel.onLinkChange(bench.link)
                viewModel.onIncrementChange(1.25)
                viewModel.onRestChange(120)
            }

            // 30 minutes exactly is allowed; an empty link and an empty increment mean none.
            viewModel.onRestChange(30 * 60L)
            viewModel.onLinkChange("")
            viewModel.onIncrementChange(null)
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.save()
            val stored = exercises.getExercise(bench.id)!!
            assertEquals(listOf("", null, 1800L), listOf(stored.link, stored.weightIncrementKg, stored.restSeconds))
        }

    @Test
    fun `an untouched increment follows a unit change like the weights, a typed one is read in the new unit`() =
        runTest {
            // Converting: the kilograms stay, so 1.25 kg is now shown as 2.76 lb.
            val convert = editBench()
            assertEquals(1.25, convert.uiState.value.weightIncrement!!, 0.0)
            convert.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            assertEquals(
                UnitConverter.toDisplayWeight(1.25, UnitSystem.IMPERIAL),
                convert.uiState.value.weightIncrement!!,
                0.0,
            )
            convert.save()
            convert.chooseWeightUnitMode(WeightUnitChangeMode.CONVERT)
            assertEquals(1.25, exercises.getExercise(bench.id)!!.weightIncrementKg!!, 1e-9)

            // Keeping the numbers: 1.25 kg becomes 1.25 lb, like 100 kg becomes 100 lb.
            val keep = viewModel(ExerciseEditorKey(exerciseId = bench.id))
            keep.onWeightUnitChange(ExerciseWeightUnit.KILOGRAMS)
            keep.save()
            keep.chooseWeightUnitMode(WeightUnitChangeMode.KEEP_NUMBERS)
            val kept = exercises.getExercise(bench.id)!!
            assertEquals(ExerciseWeightUnit.KILOGRAMS, kept.weightUnit)
            assertEquals(UnitConverter.toDisplayWeight(1.25, UnitSystem.IMPERIAL), kept.weightIncrementKg!!, 0.01)

            // Typed after the unit change: read in the new unit, whatever the mode.
            val typed = viewModel(ExerciseEditorKey(exerciseId = bench.id))
            typed.onWeightUnitChange(ExerciseWeightUnit.POUNDS)
            typed.onIncrementChange(5.0)
            typed.save()
            typed.chooseWeightUnitMode(WeightUnitChangeMode.KEEP_NUMBERS)
            val inPounds = exercises.getExercise(bench.id)!!
            assertEquals(5.0, UnitConverter.toDisplayWeight(inPounds.weightIncrementKg!!, UnitSystem.IMPERIAL), 1e-9)
        }

    @Test
    fun `the graph offers only the metrics of the type and a type change clears one that no longer applies`() =
        runTest {
            val viewModel = editBench()
            assertEquals(GraphMetric.forType(ExerciseType.WEIGHT_AND_REPS), viewModel.uiState.value.graphOptions)
            assertEquals(GraphMetric.ESTIMATED_ONE_REP_MAX, viewModel.uiState.value.defaultGraph)

            viewModel.onTypeChange(ExerciseType.DISTANCE_AND_TIME)
            assertEquals(
                listOf(
                    GraphMetric.MAX_DISTANCE,
                    GraphMetric.MAX_TIME,
                    GraphMetric.MAX_SPEED,
                    GraphMetric.MAX_PACE,
                    GraphMetric.TOTAL_DISTANCE,
                    GraphMetric.TOTAL_TIME,
                ),
                viewModel.uiState.value.graphOptions,
            )
            assertNull(viewModel.uiState.value.defaultGraph)
            // A change back before saving keeps the choice: it is only cleared in the write.
            viewModel.onTypeChange(ExerciseType.WEIGHT)
            assertNull(viewModel.uiState.value.defaultGraph)
            viewModel.onTypeChange(ExerciseType.WEIGHT_AND_REPS)
            assertEquals(GraphMetric.ESTIMATED_ONE_REP_MAX, viewModel.uiState.value.defaultGraph)

            viewModel.onTypeChange(ExerciseType.REPS)
            viewModel.save()
            viewModel.confirmTypeChange()
            val stored = exercises.getExercise(bench.id)!!
            assertEquals(ExerciseType.REPS, stored.type)
            assertNull(stored.defaultGraph)
            // The other extras are kept.
            assertEquals(bench.copy(type = ExerciseType.REPS, defaultGraph = null), stored)
        }

    @Test
    fun `the delete confirmation counts the routines the exercise is in and deletes after confirming`() =
        runTest {
            exercises.routineCounts[bench.id] = 2
            val viewModel = editBench()
            viewModel.requestDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(1, 2), false), viewModel.uiState.value.deletion)

            // Taken out of a routine meanwhile: the numbers are shown again.
            exercises.routineCounts[bench.id] = 1
            viewModel.confirmDelete()
            assertEquals(PendingExerciseDeletion(ExerciseContents(1, 1), true), viewModel.uiState.value.deletion)
            assertEquals(bench, exercises.getExercise(bench.id))

            viewModel.confirmDelete()
            assertTrue(viewModel.uiState.value.isFinished)
            assertNull(exercises.getExercise(bench.id))
        }

    @Test
    fun `typed extras survive the app being restored and Save and new starts without them`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = editBench(savedState)
            first.onLinkChange("https://example.com/new")
            first.onIncrementChange(0.5)
            first.onRestChange(75)
            first.onDefaultGraphChange(GraphMetric.REP_MAXES)
            first.onFavouriteChange(false)
            val before = first.uiState.value

            val restored = editBench(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
            assertEquals(before, restored.uiState.value)
            restored.save()
            assertEquals(
                bench.copy(
                    link = "https://example.com/new",
                    weightIncrementKg = 0.5,
                    restSeconds = 75,
                    defaultGraph = GraphMetric.REP_MAXES,
                    isFavourite = false,
                ),
                exercises.getExercise(bench.id),
            )

            val new = viewModel()
            new.onNameChange("Dip")
            new.onLinkChange("https://example.com/dip")
            new.onIncrementChange(1.0)
            new.onFavouriteChange(true)
            new.saveAndNew()
            val next = new.uiState.value
            assertEquals("Dip", next.lastSaved)
            assertEquals(
                listOf<Any?>("", null, 0L, null, false),
                listOf(next.link, next.weightIncrement, next.restSeconds, next.defaultGraph, next.isFavourite),
            )
        }
}
