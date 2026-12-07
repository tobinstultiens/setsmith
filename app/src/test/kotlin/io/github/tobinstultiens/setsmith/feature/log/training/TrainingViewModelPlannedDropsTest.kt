package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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

/**
 * A set's planned drops on the training screen (EFF-04): the targets of the set the form is for, the form taking the
 * planned drops one after the other with the weight recalculated from the weight just saved, "Not a drop", and the rest
 * timer and the superset jump waiting for them, also after a tick with "Mark sets complete".
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelPlannedDropsTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val pulldown = Exercise(id = 1, name = "Lat Pulldown", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 2, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(pulldown, row))
    private val supersets = FakeSupersetRepository(workouts)
    private val automation = FakeSetAutomation()
    private val range = SetPlan(RepRange.of(8, 12), Effort.of(8))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(pulldown.id, today.toString()),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = supersets,
                completeSet = completeSetUseCase(workouts, automation, exercises),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops =
                    finishPlannedDropsUseCase(
                        workouts,
                        automation,
                        backgroundScope + UnconfinedTestDispatcher(testScheduler),
                    ),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    /** A planned set of [kg] with the range 8–12 and target 8, and its planned drops to [percents] of it. */
    private suspend fun plannedWithDrops(
        kg: Double,
        vararg percents: Int,
    ): WorkoutSet =
        workouts.addSetWithDrops(
            WorkoutSet(exerciseId = pulldown.id, date = today, weightKg = kg, reps = 8, isPlanned = true, plan = range),
            percents.map {
                WorkoutSet(exerciseId = pulldown.id, date = today, weightKg = kg * it / 100, reps = 8, dropPercent = it)
            },
        )

    private suspend fun planned(kg: Double) =
        workouts.addSet(
            WorkoutSet(exerciseId = pulldown.id, date = today, weightKg = kg, reps = 8, isPlanned = true, plan = range),
        )

    private suspend fun stored() = workouts.observeSetsOn(today, pulldown.id).first()

    private suspend fun drops(of: Long) = stored().filter { it.parentSetId == of }

    private val TrainingViewModel.state get() = uiState.value

    @Test
    fun `the form shows the targets of the planned set it stands on, and none in the drop state`() =
        runTest {
            plannedWithDrops(60.0, 50)
            val viewModel = viewModel()

            assertEquals(range, viewModel.state.target)
            viewModel.onSaveClick()
            assertEquals(SetPlan.None, viewModel.state.target)
        }

    @Test
    fun `after the set is saved the form takes its planned drops one after the other, from the saved weight`() =
        runTest {
            val set = plannedWithDrops(60.0, 70, 50)
            val viewModel = viewModel()

            viewModel.onWeightChange(70.0)
            viewModel.onSaveClick()

            val (seventy, fifty) = drops(set.id)
            val active = viewModel.state.drop.active!!
            assertTrue(active.isPlanned)
            assertEquals(70, active.percent)
            assertEquals(70.0, active.setWeightKg, 0.0)
            // 70% of the 70 kg just saved, by the drop weight rule; not 70% of the 60 kg planned.
            assertEquals(seventy.weightKg, viewModel.state.weight, 0.0)
            assertEquals(50.0, viewModel.state.weight, 0.0)
            assertEquals(listOf(set.id), automation.heldRest)

            viewModel.onRepsChange(6.0)
            viewModel.onSaveClick()
            assertFalse(stored().first { it.id == seventy.id }.isPlanned)
            assertEquals(6, stored().first { it.id == seventy.id }.reps)
            assertEquals(
                50,
                viewModel.state.drop.active
                    ?.percent,
            )
            assertEquals(fifty.weightKg, viewModel.state.weight, 0.0)
            assertTrue("the rest timer still waits", automation.afterDrops.isEmpty())

            viewModel.onSaveClick()
            assertNull(viewModel.state.drop.active)
            assertTrue(stored().none { it.isPlanned })
            // Back on the values of the set, as after a drop the form goes back to what it was before.
            assertEquals(70.0, viewModel.state.weight, 0.0)
            assertEquals(8, viewModel.state.reps)
            assertEquals(
                listOf(fifty.id to RestTrigger.SET_SAVED),
                automation.afterDrops.map { it.first.id to it.second },
            )
        }

    @Test
    fun `Not a drop leaves the planned drops planned, lets the rest timer go and goes on to the next planned set`() =
        runTest {
            val set = plannedWithDrops(60.0, 50)
            val next = planned(62.5)
            val viewModel = viewModel()

            viewModel.onSaveClick()
            assertTrue(
                viewModel.state.drop.active!!
                    .isPlanned,
            )
            viewModel.onNotADropClick()

            assertNull(viewModel.state.drop.active)
            assertTrue(drops(set.id).single().isPlanned)
            assertEquals(
                listOf(set.id to RestTrigger.SET_SAVED),
                automation.afterDrops.map { it.first.id to it.second },
            )
            assertEquals(next.id, viewModel.state.standingSetId)
            assertEquals(62.5, viewModel.state.weight, 0.0)
        }

    @Test
    fun `Not a drop with no planned set left puts the set's values back in the form`() =
        runTest {
            plannedWithDrops(60.0, 50)
            val viewModel = viewModel()

            viewModel.onSaveClick()
            assertEquals(30.0, viewModel.state.weight, 0.0)
            viewModel.onNotADropClick()

            assertNull(viewModel.state.drop.active)
            assertNull(viewModel.state.standingSetId)
            assertEquals(60.0, viewModel.state.weight, 0.0)
            assertEquals(8, viewModel.state.reps)
        }

    @Test
    fun `a planned drop left behind can be tapped and saved later`() =
        runTest {
            val set = plannedWithDrops(60.0, 50)
            val viewModel = viewModel()
            viewModel.onSaveClick()
            viewModel.onNotADropClick()
            val drop = drops(set.id).single()

            viewModel.onSetClick(drop.id)
            assertTrue(viewModel.state.isPlannedSelected)
            viewModel.onSaveClick()

            assertFalse(drops(set.id).single().isPlanned)
        }

    @Test
    fun `the superset jump waits for the planned drops`() =
        runTest {
            plannedWithDrops(60.0, 50)
            workouts.addSet(WorkoutSet(exerciseId = row.id, date = today, weightKg = 40.0, reps = 8))
            supersets.createSuperset(
                today,
                listOf(pulldown.id, row.id),
                SupersetSettings("Pair", CategoryRules.palette[0], true),
            )
            val viewModel = viewModel()

            viewModel.onSaveClick()
            assertNull("no jump while the drop is open", viewModel.state.jump)
            viewModel.onSaveClick()

            assertEquals(row.id, viewModel.state.jump?.exerciseId)
        }

    @Test
    fun `ticking a planned set with planned drops puts the form on them and the rest timer waits`() =
        runTest {
            settings.setMarkSetsComplete(true)
            settings.setAutoSelectNextSet(true)
            val set = plannedWithDrops(60.0, 50)
            planned(62.5)
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(set.id, isCompleted = true)

            assertTrue(
                viewModel.state.drop.active!!
                    .isPlanned,
            )
            assertNull("auto select waits for the drops", viewModel.state.selectedSetId)
            assertEquals(listOf(set.id, set.id), automation.heldRest)
            viewModel.onSaveClick()

            val drop = drops(set.id).single()
            assertFalse(drop.isPlanned)
            assertEquals(
                listOf(drop.id to RestTrigger.SET_TICKED),
                automation.afterDrops.map { it.first.id to it.second },
            )
        }

    @Test
    fun `leaving the screen on a planned drop lets the rest timer go without a jump`() =
        runTest {
            val set = plannedWithDrops(60.0, 50)
            workouts.addSet(WorkoutSet(exerciseId = row.id, date = today, weightKg = 40.0, reps = 8))
            supersets.createSuperset(
                today,
                listOf(pulldown.id, row.id),
                SupersetSettings("Pair", CategoryRules.palette[0], true),
            )
            val store = ViewModelStore()
            val created = viewModel()
            val viewModel =
                ViewModelProvider.create(store, viewModelFactory { initializer { created } })[TrainingViewModel::class]
            viewModel.onSaveClick()
            assertTrue("the rest timer still waits", automation.afterDrops.isEmpty())

            store.clear()

            assertEquals(
                listOf(set.id to RestTrigger.SET_SAVED),
                automation.afterDrops.map { it.first.id to it.second },
            )
            assertTrue(drops(set.id).single().isPlanned)
            assertNull(viewModel.state.jump)
        }

    @Test
    fun `leaving the screen outside the planned drops lets nothing go`() =
        runTest {
            plannedWithDrops(60.0, 50)
            val store = ViewModelStore()
            val created = viewModel()
            ViewModelProvider.create(store, viewModelFactory { initializer { created } })[TrainingViewModel::class]

            store.clear()

            assertTrue(automation.afterDrops.isEmpty())
        }

    @Test
    fun `the planned drops' state survives rotation`() =
        runTest {
            plannedWithDrops(60.0, 70, 50)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onSaveClick()

            val restored = viewModel(copyOf(savedState))

            assertEquals(
                70,
                restored.state.drop.active
                    ?.percent,
            )
            assertTrue(
                restored.state.drop.active!!
                    .isPlanned,
            )
            restored.onSaveClick()
            assertEquals(
                50,
                restored.state.drop.active
                    ?.percent,
            )
        }

    private fun copyOf(state: SavedStateHandle): SavedStateHandle =
        SavedStateHandle(state.keys().associateWith { state.get<Any>(it) })
}
