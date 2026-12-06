package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RepRangeEntry
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.SavePredefinedSetUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineExerciseKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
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

/** The plan form of a routine's set (EFF-04): the range, the effort target, the drops and "Use for all sets". */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanFormViewModelTest {
    private val pulldown = Exercise(id = 10, name = "Lat Pulldown", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 11, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val exercises = FakeExerciseRepository(listOf(pulldown, plank))
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val routines = FakeRoutineRepository()
    private val day =
        runBlocking {
            val routine = routines.addRoutine(Routine(name = "Upper Lower"))
            routines.addDay(routine, "Upper")!!.also { routines.addExercisesToDay(it, listOf(10, 11)) }
        }
    private val entries = runBlocking { routines.observeDayExercises(day).first().map { it.id } }
    private val entry = entries[0]

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        at: Long = entry,
    ): PredefinedSetsViewModel {
        val viewModel =
            PredefinedSetsViewModel(
                RoutineExerciseKey(at),
                routines,
                routines,
                routines,
                routines,
                exercises,
                settings,
                SavePredefinedSetUseCase(routines, settings),
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun stored() = routines.observePredefinedSets(entry).first()

    @Test
    fun `the subtitle names the routine and the day, and the effort row follows Track effort`() =
        runTest {
            val viewModel = viewModel()

            assertEquals("Upper Lower" to "Upper", viewModel.uiState.value.let { it.routineName to it.dayName })
            assertTrue(viewModel.uiState.value.showEffort)
            settings.setTrackEffort(false)
            assertFalse(viewModel.uiState.value.showEffort)
        }

    @Test
    fun `the reps steppers keep to at or above from, and the same number twice is one number`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRepsFromTyped(8)
            assertEquals(RepRangeEntry(8, null), viewModel.uiState.value.range)
            repeat(4) { viewModel.onRepsToStep(1) }
            assertEquals(RepRangeEntry(8, 12), viewModel.uiState.value.range)
            // Raising "from" to "to" makes one number; lowering "to" below "from" pulls it down.
            repeat(4) { viewModel.onRepsFromStep(1) }
            assertEquals(RepRangeEntry(12, null), viewModel.uiState.value.range)
            viewModel.onRepsToStep(-1)
            assertEquals(RepRangeEntry(11, null), viewModel.uiState.value.range)
            // "To" shows "from" while there is no range.
            assertEquals(11, viewModel.uiState.value.range.shownTo)
        }

    @Test
    fun `add stores the values with the range, the effort target and the drops in one write`() =
        runTest {
            settings.setTrackEffort(true)
            val viewModel = viewModel()

            viewModel.onRepsFromTyped(8)
            viewModel.onRepsToTyped(12)
            viewModel.onEffortSelect(Effort.of(8))
            viewModel.onDropToggle(50)
            viewModel.onAdd()

            val set = stored().single()
            assertEquals(PredefinedSetValues(reps = 8), set.values)
            assertEquals(PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(50))!!), set.plan)
            // The set and its plan are one write, so neither can be stored without the other.
            assertEquals(listOf("addPredefinedSetWithPlan"), routines.predefinedSetWrites)
            assertEquals(
                RepRange.of(8, 12),
                viewModel.uiState.value.summaries
                    .single()
                    .range,
            )
            assertEquals(
                listOf(50),
                viewModel.uiState.value.summaries
                    .single()
                    .drops,
            )
        }

    @Test
    fun `a typed to below from pulls from down when stored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRepsFromTyped(8)
            viewModel.onRepsToTyped(1)
            assertEquals(RepRangeEntry(8, 1), viewModel.uiState.value.range)
            viewModel.onAdd()

            assertEquals(PredefinedSetValues(reps = 1), stored().single().values)
            assertNull(stored().single().plan.repsMax)
            assertEquals(RepRangeEntry(1, null), viewModel.uiState.value.range)
        }

    @Test
    fun `the drops row offers the steps and keeps a percentage that is no step until it is turned off`() =
        runTest {
            val id = routines.addPredefinedSet(entry, PredefinedSetValues(weightKg = 60.0, reps = 8))!!
            routines.updatePredefinedSetPlan(
                id,
                PredefinedSetPlan(drops = PlannedDrops.of(listOf(45))!!),
                ExerciseType.WEIGHT_AND_REPS,
            )
            settings.setDropSteps(DropSteps.of(listOf(70, 50, 30))!!)
            val viewModel = viewModel()

            viewModel.onSetClick(id)
            assertEquals(listOf(70, 50, 45, 30), viewModel.uiState.value.dropOptions)
            viewModel.onDropToggle(45)
            viewModel.onDropToggle(70)
            assertEquals(listOf(70, 50, 30), viewModel.uiState.value.dropOptions)
            viewModel.onUpdate()

            assertEquals(
                listOf(70),
                stored()
                    .single()
                    .plan.drops.percents,
            )
            assertNull(viewModel.uiState.value.selectedId)
        }

    @Test
    fun `use for all sets asks naming the sets, then copies reps and effort, never drops or weights`() =
        runTest {
            settings.setTrackEffort(true)
            val drops = PlannedDrops.of(listOf(50))!!
            val first = routines.addPredefinedSet(entry, PredefinedSetValues(weightKg = 60.0, reps = 5))!!
            val second = routines.addPredefinedSet(entry, PredefinedSetValues(weightKg = 50.0, reps = 5))!!
            routines.addPredefinedSet(entry, PredefinedSetValues(reps = 6))
            routines.updatePredefinedSetPlan(second, PredefinedSetPlan(drops = drops), ExerciseType.WEIGHT_AND_REPS)
            val viewModel = viewModel()
            assertFalse(viewModel.uiState.value.canUseForAll)

            viewModel.onSetClick(first)
            viewModel.onRepsFromTyped(8)
            viewModel.onRepsToTyped(12)
            viewModel.onEffortSelect(Effort.of(8))
            assertTrue(viewModel.uiState.value.canUseForAll)
            viewModel.onUseForAllClick()
            assertTrue(viewModel.uiState.value.confirmingUseForAll)
            assertEquals(3, viewModel.uiState.value.sets.size)
            viewModel.onDismissUseForAll()
            assertFalse(viewModel.uiState.value.confirmingUseForAll)
            assertEquals(5, stored().first().values.reps)

            viewModel.onUseForAllClick()
            routines.predefinedSetWrites.clear()
            viewModel.onConfirmUseForAll()

            assertEquals(listOf("updatePredefinedSetWithPlan"), routines.predefinedSetWrites)

            val sets = stored()
            assertEquals(listOf(8, 8, 8), sets.map { it.values.reps })
            assertEquals(listOf(12, 12, 12), sets.map { it.plan.repsMax })
            assertEquals(List(3) { Effort.of(8) }, sets.map { it.plan.effort })
            assertEquals(listOf(60.0, 50.0, null), sets.map { it.values.weightKg })
            assertEquals(listOf(PlannedDrops.None, drops, PlannedDrops.None), sets.map { it.plan.drops })
            assertFalse(viewModel.uiState.value.confirmingUseForAll)
        }

    @Test
    fun `one set alone cannot be used for all`() =
        runTest {
            val only = routines.addPredefinedSet(entry, PredefinedSetValues(reps = 5))!!
            val viewModel = viewModel()

            viewModel.onSetClick(only)
            assertFalse(viewModel.uiState.value.canUseForAll)
            viewModel.onUseForAllClick()
            assertFalse(viewModel.uiState.value.confirmingUseForAll)
        }

    @Test
    fun `the range, the effort target and the drops survive the app being killed`() =
        runTest {
            settings.setTrackEffort(true)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onRepsFromTyped(8)
            viewModel.onRepsToStep(1)
            viewModel.onEffortSelect(Effort.of(9))
            viewModel.onDropToggle(70)

            val restored = viewModel(copyOf(savedState))

            assertEquals(RepRangeEntry(8, 9), restored.uiState.value.range)
            assertEquals(Effort.of(9), restored.uiState.value.effort)
            assertEquals(listOf(70), restored.uiState.value.drops.percents)
        }

    @Test
    fun `the fields start with the last set's plan, and clear empties it`() =
        runTest {
            val id = routines.addPredefinedSet(entry, PredefinedSetValues(reps = 8))!!
            routines.updatePredefinedSetPlan(id, PredefinedSetPlan(12, Effort.of(8)), ExerciseType.WEIGHT_AND_REPS)
            val viewModel = viewModel()

            assertEquals(RepRangeEntry(8, 12), viewModel.uiState.value.range)
            assertEquals(Effort.of(8), viewModel.uiState.value.effort)
            viewModel.onClear()
            assertEquals(RepRangeEntry(null, null), viewModel.uiState.value.range)
            assertNull(viewModel.uiState.value.effort)
        }

    @Test
    fun `with Track effort off a new set gets no effort target, also when the last set has one`() =
        runTest {
            settings.setTrackEffort(false)
            val id = routines.addPredefinedSet(entry, PredefinedSetValues(reps = 8))!!
            routines.updatePredefinedSetPlan(id, PredefinedSetPlan(12, Effort.of(8)), ExerciseType.WEIGHT_AND_REPS)
            val viewModel = viewModel()

            viewModel.onAdd()

            val (last, added) = stored()
            assertEquals(PredefinedSetPlan(12, null), added.plan)
            assertEquals("the hidden target of the set already there stays", Effort.of(8), last.plan.effort)
        }

    @Test
    fun `update stores the values and the plan in one write`() =
        runTest {
            val id = routines.addPredefinedSet(entry, PredefinedSetValues(reps = 8))!!
            val viewModel = viewModel()
            viewModel.onSetClick(id)
            viewModel.onRepsToTyped(10)
            routines.predefinedSetWrites.clear()

            viewModel.onUpdate()

            assertEquals(listOf("updatePredefinedSetWithPlan"), routines.predefinedSetWrites)
            assertEquals(PredefinedSetPlan(10), stored().single().plan)
        }

    @Test
    fun `a type without reps or weight stores neither range nor drops`() =
        runTest {
            settings.setTrackEffort(true)
            val viewModel = viewModel(at = entries[1])

            viewModel.onDurationChange(60)
            viewModel.onEffortSelect(Effort.of(7))
            viewModel.onAdd()

            val set = routines.observePredefinedSets(entries[1]).first().single()
            assertEquals(PredefinedSetPlan(effort = Effort.of(7)), set.plan)
        }
}
