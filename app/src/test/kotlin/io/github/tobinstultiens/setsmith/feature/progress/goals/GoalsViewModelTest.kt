package io.github.tobinstultiens.setsmith.feature.progress.goals

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalError
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalSource
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalState
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The goals screen's state over the fixture dataset (see `FixtureGoals` for the hand-worked current values): rows with
 * their values as shown, the form kept in the saved state, validation at the fields, and every write.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GoalsViewModelTest {
    private val today = LocalDate.of(2026, 12, 4)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, FixtureDataset.sets)
    private val goals = FakeGoalRepository(exercises)
    private val bench = FixtureDataset.benchPress
    private val squat = FixtureDataset.squat

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): GoalsViewModel {
        val viewModel = GoalsViewModel(null, savedState, goals, exercises, settings, clock)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun GoalsViewModel.state() = uiState.value

    private suspend fun add(goal: Goal): Long = goals.addGoal(goal)!!

    @Test
    fun `the list is empty until a goal is added, then shows current, target and progress as shown`() =
        runTest {
            val viewModel = viewModel()
            assertFalse(viewModel.state().isLoading)
            assertEquals(emptyList<GoalRow>(), viewModel.state().rows)

            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))

            val row = viewModel.state().rows.single()
            assertEquals("Bench press", row.exerciseName)
            assertEquals(listOf(90.0, 100.0), listOf(row.progress.current, row.progress.target))
            assertEquals(90, row.progress.percent)
            assertEquals(0.9, row.progress.barFraction, 0.0)
            assertEquals(GoalState.IN_PROGRESS, row.progress.state)
        }

    @Test
    fun `a goal of an exercise in pounds is shown in pounds, and the app's unit switch changes the others`() =
        runTest {
            val viewModel = viewModel()
            // 300 lb as stored: the squat's heaviest set is 255 lb.
            add(Goal(exerciseId = squat.id, type = GoalType.MAX_WEIGHT, target = 136.0777))
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            val (squatRow, benchRow) = viewModel.state().rows
            assertEquals(UnitSystem.IMPERIAL, squatRow.weightUnit)
            assertEquals(listOf(255.0, 300.0), listOf(squatRow.progress.current, squatRow.progress.target))
            assertEquals(85, squatRow.progress.percent)
            assertEquals(UnitSystem.METRIC, benchRow.weightUnit)

            settings.setUnitSystem(UnitSystem.IMPERIAL)

            val inPounds = viewModel.state().rows[1]
            assertEquals(UnitSystem.IMPERIAL, inPounds.weightUnit)
            assertEquals(listOf(198.42, 220.46), listOf(inPounds.progress.current, inPounds.progress.target))
            // The squat is in pounds whatever the app's unit.
            assertEquals(squatRow.progress, viewModel.state().rows[0].progress)
        }

    @Test
    fun `adding picks the exercise first, then type and target in the exercise's unit, stored in kilograms`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onExercisePicked(squat.id)

            val form = viewModel.state().form!!
            assertTrue(form.isNew)
            assertEquals("Back squat", form.exerciseName)
            assertEquals(GoalType.forType(squat.type), form.types)
            assertEquals(GoalType.ESTIMATED_ONE_REP_MAX, form.type)
            assertEquals(UnitSystem.IMPERIAL, form.weightUnit)

            viewModel.onTypeChange(GoalType.MAX_WEIGHT)
            viewModel.onTargetChange(300.0)
            assertEquals(300.0, viewModel.state().form!!.target)
            viewModel.onStartChange(LocalDate.of(2026, 12, 1))
            viewModel.onSave()

            assertNull(viewModel.state().form)
            assertEquals(
                listOf(Goal(1, squat.id, GoalType.MAX_WEIGHT, 136.0777, LocalDate.of(2026, 12, 1), null, 0)),
                goals.all,
            )
            // No squat set since 12-01: no current value yet.
            assertNull(
                viewModel
                    .state()
                    .rows
                    .single()
                    .progress.current,
            )
            assertEquals(
                0,
                viewModel
                    .state()
                    .rows
                    .single()
                    .progress.percent,
            )
        }

    @Test
    fun `errors are shown at their field and nothing is stored until they are fixed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(bench.id)
            assertNull(viewModel.state().form!!.targetError)

            viewModel.onSave()
            assertEquals(GoalError.TARGET_NOT_ABOVE_ZERO, viewModel.state().form!!.targetError)
            viewModel.onTargetChange(0.0)
            viewModel.onSave()
            assertEquals(GoalError.TARGET_NOT_ABOVE_ZERO, viewModel.state().form!!.targetError)

            viewModel.onTargetChange(110.0)
            assertNull(viewModel.state().form!!.targetError)
            viewModel.onStartChange(LocalDate.of(2026, 12, 10))
            viewModel.onEndChange(LocalDate.of(2026, 12, 1))
            assertEquals(GoalError.END_BEFORE_START, viewModel.state().form!!.datesError)
            viewModel.onSave()
            assertEquals(emptyList<Goal>(), goals.all)

            viewModel.onEndChange(LocalDate.of(2026, 12, 10))
            viewModel.onSave()
            assertNull(viewModel.state().form)
            assertEquals(1, goals.all.size)
        }

    @Test
    fun `an exercise that records only a weight gets a max weight goal, and another exercise can be picked`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(FixtureDataset.shrugs.id)

            val form = viewModel.state().form!!
            assertEquals(listOf(GoalType.MAX_WEIGHT), form.types)
            assertEquals(GoalType.MAX_WEIGHT, form.type)

            // Another exercise can be picked in the open form; max weight stays, since the farmer walk has it too.
            viewModel.onExercisePicked(FixtureDataset.farmerWalk.id)
            val walk = viewModel.state().form!!
            assertEquals(listOf(GoalType.MAX_WEIGHT, GoalType.MAX_WORKOUT_DISTANCE), walk.types)
            assertEquals(GoalType.MAX_WEIGHT, walk.type)

            viewModel.onExercisePicked(FixtureDataset.shrugs.id)
            viewModel.onTargetChange(150.0)
            viewModel.onSave()
            // Shrugs: 120 kg on 09-07 and 10-12; the earlier set (802) is behind it.
            val row = viewModel.state().rows.single()
            assertEquals(listOf(120.0, 150.0), listOf(row.progress.current, row.progress.target))
            assertEquals(802L, (row.current!!.source as GoalSource.OneSet).set.id)
        }

    @Test
    fun `a target typed right after picking is converted with the picked exercise's unit`() =
        runTest {
            // No one collects the state, so the last shown form is still empty (or another exercise's) here.
            val viewModel = GoalsViewModel(null, SavedStateHandle(), goals, exercises, settings, clock)
            viewModel.onExercisePicked(bench.id)
            viewModel.onTypeChange(GoalType.MAX_WEIGHT)
            viewModel.onExercisePicked(squat.id)
            viewModel.onTargetChange(300.0)
            viewModel.onSave()

            // The squat is in pounds: 300 lb, not 300 kg.
            assertEquals(136.0777, goals.all.single().target, 0.0)
        }

    @Test
    fun `a target typed right after the unit system changed is converted with the new unit`() =
        runTest {
            val viewModel = GoalsViewModel(null, SavedStateHandle(), goals, exercises, settings, clock)
            viewModel.onExercisePicked(bench.id)
            viewModel.onTypeChange(GoalType.MAX_WEIGHT)
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            viewModel.onTargetChange(220.0)
            viewModel.onSave()

            // The bench press follows the app's unit: 220 lb.
            assertEquals(99.7903, goals.all.single().target, 0.0)
        }

    @Test
    fun `the open form with every field survives the process being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.onExercisePicked(FixtureDataset.run.id)
            first.onTypeChange(GoalType.MAX_WORKOUT_TIME)
            first.onTargetSecondsChange(3_600)
            first.onEndChange(LocalDate.of(2027, 1, 31))
            val before = first.state().form!!

            // A new ViewModel on what the system kept of the saved state.
            val restored = viewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any?>(it) }))

            assertEquals(before, restored.state().form)
            assertEquals(3_600L, before.targetSeconds)
            assertTrue(before.isTimeTarget)
        }

    @Test
    fun `changing a goal opens it with its values in their units and stores the change in place`() =
        runTest {
            val viewModel = viewModel()
            val first = add(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 40.0))
            val run =
                add(Goal(exerciseId = FixtureDataset.run.id, type = GoalType.MAX_WORKOUT_DISTANCE, target = 12000.0))

            viewModel.onChangeClick(run)

            val form = viewModel.state().form!!
            assertFalse(form.isNew)
            // The run's latest set was entered in metres.
            assertEquals(DistanceUnit.METRES, form.distanceUnit)
            assertEquals(12000.0, form.target)
            viewModel.onTargetChange(15000.0)
            viewModel.onSave()

            assertEquals(listOf(first, run), goals.all.map { it.id })
            assertEquals(15000.0, goals.all[1].target, 0.0)
            assertEquals(
                listOf(10000.0, 15000.0),
                viewModel
                    .state()
                    .rows[1]
                    .progress
                    .let { listOf(it.current, it.target) },
            )
        }

    @Test
    fun `a save the repository refuses keeps the form open and says so`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExercisePicked(FixtureDataset.pushUps.id)
            viewModel.onTargetChange(50.0)
            // The exercise is deleted on another screen while the form is open.
            val pushUps = FixtureDataset.pushUps.id
            exercises.deleteExercise(pushUps, exercises.getExerciseContents(pushUps)!!)

            viewModel.onSave()

            assertTrue(viewModel.state().form!!.refused)
            assertEquals(emptyList<Goal>(), goals.all)
            viewModel.onDismissForm()
            assertNull(viewModel.state().form)
        }

    @Test
    fun `deleting asks first and only the confirmed goal goes`() =
        runTest {
            val viewModel = viewModel()
            val kept = add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            val deleted = add(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 60.0))

            viewModel.onDeleteClick(deleted)
            assertEquals(deleted, viewModel.state().deleting?.id)
            viewModel.onDismissDelete()
            assertNull(viewModel.state().deleting)
            assertEquals(2, goals.all.size)

            viewModel.onDeleteClick(deleted)
            viewModel.onConfirmDelete()
            assertNull(viewModel.state().deleting)
            assertEquals(listOf(kept), viewModel.state().rows.map { it.id })
        }

    @Test
    fun `delete in the form of a goal closes it, asks first, and the confirmed goal goes`() =
        runTest {
            val viewModel = viewModel()
            val kept = add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            val changed = add(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 60.0))
            viewModel.onChangeClick(changed)

            viewModel.onDeleteFromForm()

            assertNull(viewModel.state().form)
            assertEquals(changed, viewModel.state().deleting?.id)
            assertEquals(2, goals.all.size)
            viewModel.onConfirmDelete()
            assertNull(viewModel.state().deleting)
            assertEquals(listOf(kept), viewModel.state().rows.map { it.id })
        }

    @Test
    fun `delete in the form of a new goal does nothing`() =
        runTest {
            val viewModel = viewModel()
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            viewModel.onExercisePicked(bench.id)
            assertTrue(viewModel.state().form!!.isNew)

            viewModel.onDeleteFromForm()

            assertTrue(viewModel.state().form!!.isNew)
            assertNull(viewModel.state().deleting)
            assertEquals(1, goals.all.size)
        }

    @Test
    fun `a drag stores the new order and a TalkBack move shifts one goal by one place`() =
        runTest {
            val viewModel = viewModel()
            val a = add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            val b = add(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_REPS, target = 60.0))
            val c = add(Goal(exerciseId = squat.id, type = GoalType.MAX_WEIGHT, target = 140.0))

            viewModel.onReorder(listOf(c, a, b))
            assertEquals(listOf(c, a, b), viewModel.state().rows.map { it.id })

            viewModel.onMove(c, 1)
            assertEquals(listOf(a, c, b), viewModel.state().rows.map { it.id })
            viewModel.onMove(a, -1)
            assertEquals(listOf(a, c, b), viewModel.state().rows.map { it.id })
        }

    @Test
    fun `the panel shows the set or the day behind the current value`() =
        runTest {
            val viewModel = viewModel()
            val weight = add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            val volume = add(Goal(exerciseId = bench.id, type = GoalType.WORKOUT_VOLUME, target = 2000.0))

            viewModel.onGoalClick(weight)
            // 90 x 3 on 08-24 and 90 x 4 on 10-05 tie: the earlier set.
            assertEquals(
                8L,
                (
                    viewModel
                        .state()
                        .panel!!
                        .current!!
                        .source as GoalSource.OneSet
                ).set.id,
            )
            viewModel.onDismissPanel()
            assertNull(viewModel.state().panel)

            viewModel.onGoalClick(volume)
            val day =
                viewModel
                    .state()
                    .panel!!
                    .current!!
                    .source as GoalSource.OneDay
            assertEquals(LocalDate.of(2026, 11, 2), day.date)
            assertEquals(listOf(15L, 16L), day.sets.map { it.id })
        }

    @Test
    fun `not started, ended and reached goals`() =
        runTest {
            val viewModel = viewModel()
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0, start = today.plusDays(1)))
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0, end = today.minusDays(1)))
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 90.0, end = LocalDate.of(2026, 9, 1)))
            // The best estimate is 98.1890 kg: it shows as 98.19, which reaches a target of 98.19.
            add(Goal(exerciseId = bench.id, type = GoalType.ESTIMATED_ONE_REP_MAX, target = 98.19))

            assertEquals(
                listOf(GoalState.NOT_STARTED, GoalState.ENDED, GoalState.REACHED, GoalState.REACHED),
                viewModel.state().rows.map { it.progress.state },
            )
            assertEquals(listOf(0, 90, 100, 100), viewModel.state().rows.map { it.progress.percent })
        }

    private fun TestScope.exerciseViewModel(exerciseId: Long): GoalsViewModel {
        val viewModel = GoalsViewModel(exerciseId, SavedStateHandle(), goals, exercises, settings, clock)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `an exercise's goals tab lists only that exercise's goals, the global list all`() =
        runTest {
            val global = viewModel()
            val tab = exerciseViewModel(squat.id)
            add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))
            add(Goal(exerciseId = squat.id, type = GoalType.MAX_WEIGHT, target = 136.0777))

            assertEquals(listOf("Bench press", "Back squat"), global.state().rows.map { it.exerciseName })
            assertEquals(listOf("Back squat"), tab.state().rows.map { it.exerciseName })
        }

    @Test
    fun `adding on an exercise's tab opens the form for that exercise, fixed, and the saved goal is its own`() =
        runTest {
            val global = viewModel()
            val tab = exerciseViewModel(bench.id)

            tab.onAddClick()
            assertEquals(bench.id, tab.state().form!!.exerciseId)
            assertTrue(tab.state().form!!.exerciseFixed)
            assertTrue(tab.state().form!!.isNew)

            tab.onTypeChange(GoalType.MAX_WEIGHT)
            tab.onTargetChange(100.0)
            tab.onSave()

            assertNull(tab.state().form)
            assertEquals(listOf(bench.id), goals.all.map { it.exerciseId })
            assertEquals(1, global.state().rows.size)
        }

    @Test
    fun `the global list's form lets the exercise be picked, and its add button opens nothing by itself`() =
        runTest {
            val global = viewModel()

            global.onAddClick()
            assertNull(global.state().form)
            global.onExercisePicked(bench.id)

            assertFalse(global.state().form!!.exerciseFixed)
        }

    @Test
    fun `changing and deleting a goal of the exercise's tab`() =
        runTest {
            val tab = exerciseViewModel(bench.id)
            val id = add(Goal(exerciseId = bench.id, type = GoalType.MAX_WEIGHT, target = 100.0))

            tab.onChangeClick(id)
            tab.onTargetChange(120.0)
            tab.onSave()
            assertEquals(120.0, goals.all.single().target, 0.0)

            tab.onDeleteClick(id)
            tab.onConfirmDelete()
            assertEquals(emptyList<Goal>(), goals.all)
            assertEquals(emptyList<GoalRow>(), tab.state().rows)
        }
}
