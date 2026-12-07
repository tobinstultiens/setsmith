package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.timerSetAutomation
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The workout timer's two options (LOG-10) as the Track tab triggers them: saving the first set of today starts the
 * timer, ticking the last set of today stops it. The rules are in the domain; this checks the screen's saves and
 * ticks go through the use cases that apply them, and that another day never starts it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelTimerTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val clock = MutableClock(Instant.parse("2026-12-02T17:00:00Z"))
    private val settings =
        FakeSettingsRepository(
            initialMarkSetsComplete = true,
            initialWorkoutTimerOptions = WorkoutTimerOptions(autoStart = true, autoStop = true),
        )
    private val workouts = FakeWorkoutRepository()
    private val times = FakeWorkoutTimeRepository(workouts)
    private val automation = timerSetAutomation(settings, workouts, clock, times)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(date: LocalDate = today): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(bench.id, date.toString()),
                savedState = SavedStateHandle(),
                settings = settings,
                workouts = workouts,
                exercises = FakeExerciseRepository(listOf(bench)),
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), automation),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
                supersets = FakeSupersetRepository(workouts),
                completeSet = completeSetUseCase(workouts, automation, FakeExerciseRepository(listOf(bench)), settings),
                restTimerTools = restTimerTools(clock = clock),
                addDrop = AddDropUseCase(workouts, settings, automation),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, automation),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun saveSet(viewModel: TrainingViewModel) {
        viewModel.onWeightChange(80.0)
        viewModel.onRepsChange(5.0)
        viewModel.onSaveClick()
    }

    @Test
    fun `the first set of today starts the timer, and ticking every set of today stops it`() =
        runTest {
            val viewModel = viewModel()
            saveSet(viewModel)
            assertEquals(listOf(WorkoutTime(today, TimePoint(clock.instant, ZoneOffset.UTC))), times.all)

            saveSet(viewModel)
            clock.advance(Duration.ofMinutes(30))
            val ids = workouts.allSets.map { it.id }
            viewModel.onSetCompletedChange(ids[0], true)
            assertTrue("one set still open: still running", times.all.single().isRunning)

            viewModel.onSetCompletedChange(ids[1], true)

            assertEquals(TimePoint(clock.instant, ZoneOffset.UTC), times.all.single().end)

            viewModel.onSetCompletedChange(ids[1], false)
            assertEquals("unticking does not start it again", false, times.all.single().isRunning)
        }

    @Test
    fun `on a routine day ticking the first planned set keeps the timer running until the last one is ticked`() =
        runTest {
            // "Log all" left three planned sets (EFF-06); the timer runs.
            val sets =
                listOf(60.0, 62.5, 65.0).map { kg ->
                    workouts.addSet(
                        WorkoutSet(exerciseId = bench.id, date = today, weightKg = kg, reps = 8, isPlanned = true),
                    )
                }
            times.put(WorkoutTime(today, TimePoint(clock.instant, ZoneOffset.UTC)))
            val viewModel = viewModel()

            viewModel.onSetCompletedChange(sets[0].id, true)
            assertTrue("sets 2 and 3 still planned: still running", times.all.single().isRunning)
            viewModel.onSetCompletedChange(sets[1].id, true)
            assertTrue("set 3 still planned: still running", times.all.single().isRunning)

            clock.advance(Duration.ofMinutes(45))
            viewModel.onSetCompletedChange(sets[2].id, true)
            assertEquals(TimePoint(clock.instant, ZoneOffset.UTC), times.all.single().end)
        }

    @Test
    fun `a set saved on another day never starts it`() =
        runTest {
            saveSet(viewModel(today.minusDays(1)))

            assertTrue(times.all.isEmpty())
        }
}
