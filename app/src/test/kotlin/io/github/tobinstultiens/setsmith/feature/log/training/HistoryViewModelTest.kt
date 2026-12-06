package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.PaceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val workouts = FakeWorkoutRepository()
    private val history = FakeExerciseHistoryRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, running))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): HistoryViewModel {
        val viewModel =
            HistoryViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = FakeSettingsRepository(),
                history = history,
                exercises = exercises,
                copySets = CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        date: LocalDate,
        weightKg: Double = 80.0,
        reps: Int = 8,
        comment: String = "",
        exercise: Exercise = bench,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps, comment = comment),
    )

    private suspend fun logDays(count: Int) = repeat(count) { log(today.minusDays(it.toLong())) }

    @Test
    fun `an exercise without sets has an empty history`() =
        runTest {
            val viewModel = viewModel()
            assertTrue(viewModel.uiState.value.isLoading)

            viewModel.onShown()

            assertTrue(viewModel.uiState.value.isEmpty)
        }

    @Test
    fun `workouts are listed newest first with numbered sets and comments, the open day included`() =
        runTest {
            log(today.minusDays(5), 60.0, 10)
            log(today, 80.0, 8)
            log(today, 82.5, 6, comment = "Felt easy")
            val viewModel = viewModel()

            viewModel.onShown()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals(listOf(today, today.minusDays(5)), state.days.map { it.date })
            assertEquals(listOf(1, 2), state.days[0].sets.map { it.number })
            assertEquals(
                "Felt easy",
                state.days[0]
                    .sets[1]
                    .set.comment,
            )
            assertEquals(today, state.copyDate)
            assertTrue(state.endReached)
        }

    @Test
    fun `pages load by date and the last page ends the list`() =
        runTest {
            logDays(HistoryViewModel.PAGE_SIZE + 15)
            val viewModel = viewModel()

            viewModel.onShown()
            assertEquals(HistoryViewModel.PAGE_SIZE, viewModel.uiState.value.days.size)
            assertFalse(viewModel.uiState.value.endReached)

            viewModel.onLoadMore()
            val state = viewModel.uiState.value
            assertEquals(HistoryViewModel.PAGE_SIZE + 15, state.days.size)
            assertEquals(state.days.map { it.date }.distinct(), state.days.map { it.date })
            assertTrue(state.endReached)

            val requests = history.pageRequests
            viewModel.onLoadMore()
            assertEquals(requests, history.pageRequests)
        }

    @Test
    fun `showing the tab again reads the pages again, so a new set appears`() =
        runTest {
            logDays(3)
            val viewModel = viewModel()
            viewModel.onShown()

            log(today, 100.0, 1)
            log(today.plusDays(1), 90.0, 2)
            viewModel.onShown()

            val days = viewModel.uiState.value.days
            assertEquals(listOf(today.plusDays(1), today, today.minusDays(1), today.minusDays(2)), days.map { it.date })
            assertEquals(2, days[1].sets.size)
        }

    @Test
    fun `tapping a date opens the totals of that workout and tapping it again closes them`() =
        runTest {
            log(today.minusDays(1), 80.0, 8)
            log(today.minusDays(1), 82.5, 6)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onDateClick(today.minusDays(1))
            val totals = viewModel.uiState.value.totals!!
            assertEquals(today.minusDays(1), totals.date)
            assertEquals(1_135.0, totals.totals.volumeKg!!, 0.0)
            assertEquals(14, totals.totals.reps)
            assertEquals(2, totals.totals.setCount)

            viewModel.onDateClick(today.minusDays(1))
            assertNull(viewModel.uiState.value.totals)
        }

    @Test
    fun `a cardio workout has distance and duration totals in the unit of its most recent set`() =
        runTest {
            val date = today.minusDays(2)
            workouts.addSet(
                WorkoutSet(
                    exerciseId = 2,
                    date = date,
                    distanceMetres = 5_000.0,
                    durationSeconds = 1_500,
                    distanceUnit = DistanceUnit.KILOMETRES,
                ),
            )
            workouts.addSet(
                WorkoutSet(
                    exerciseId = 2,
                    date = date,
                    distanceMetres = 1_609.344,
                    durationSeconds = 600,
                    distanceUnit = DistanceUnit.MILES,
                ),
            )
            val viewModel = viewModel(running)
            viewModel.onShown()

            viewModel.onDateClick(date)

            val totals =
                viewModel.uiState.value.totals!!
                    .totals
            assertEquals(6_609.344, totals.distanceMetres!!, 0.0)
            assertEquals(DistanceUnit.MILES, totals.distanceUnit)
            assertEquals(2_100L, totals.durationSeconds)
            assertNull(totals.volumeKg)
        }

    @Test
    fun `tapping a set opens its details and tapping it again closes them`() =
        runTest {
            val set = log(today.minusDays(1), 82.5, 6)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onSetClick(set.id)
            val details = viewModel.uiState.value.details!!
            assertEquals(set.id, details.set.id)
            assertEquals(1, details.number)
            assertEquals(495.0, details.details.volumeKg!!, 0.0)

            viewModel.onSetClick(set.id)
            assertNull(viewModel.uiState.value.details)
        }

    @Test
    fun `the details of a run have speed and pace in the unit it was entered in`() =
        runTest {
            val run =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = 2,
                        date = today.minusDays(1),
                        distanceMetres = 5_000.0,
                        durationSeconds = 1_500,
                        distanceUnit = DistanceUnit.KILOMETRES,
                    ),
                )
            val viewModel = viewModel(running)
            viewModel.onShown()

            viewModel.onSetClick(run.id)

            val speedAndPace =
                viewModel.uiState.value.details!!
                    .details.speedAndPace!!
            assertEquals(PaceUnit.KILOMETRE, speedAndPace.unit)
            assertEquals(12.0, speedAndPace.speed, 0.0)
            assertEquals(300, speedAndPace.paceSeconds)
        }

    @Test
    fun `sets are selected in selection mode and copied to the open day without their comment`() =
        runTest {
            val first = log(today.minusDays(3), 70.0, 5, comment = "Warm up")
            val second = log(today.minusDays(3), 75.0, 4)
            log(today, 50.0, 10)
            val viewModel = viewModel()
            viewModel.onShown()

            // Outside selection mode a tap opens details, not a selection.
            viewModel.onSetClick(first.id)
            assertTrue(
                viewModel.uiState.value.selectedSetIds
                    .isEmpty(),
            )

            // Pressing and holding a set starts the selection with it, and closes the details.
            viewModel.onSetLongClick(first.id)
            assertTrue(viewModel.uiState.value.isSelecting)
            assertNull(viewModel.uiState.value.details)
            assertEquals(setOf(first.id), viewModel.uiState.value.selectedSetIds)
            viewModel.onSetClick(second.id)
            assertEquals(setOf(first.id, second.id), viewModel.uiState.value.selectedSetIds)
            viewModel.onSetClick(second.id)
            viewModel.onSetClick(second.id)

            viewModel.onCopyClick()

            val onToday = workouts.observeSetsOn(today, bench.id).first()
            assertEquals(listOf(50.0, 70.0, 75.0), onToday.map { it.weightKg })
            assertEquals(listOf("", "", ""), onToday.map { it.comment })
            assertEquals(listOf(1, 2, 3), onToday.map { it.order })
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
            assertFalse(viewModel.uiState.value.isSelecting)
            assertTrue(
                viewModel.uiState.value.selectedSetIds
                    .isEmpty(),
            )
            assertEquals("Warm up", workouts.getSet(first.id)!!.comment)

            viewModel.onExitHandled()
            assertNull(viewModel.uiState.value.exit)
        }

    private suspend fun drop(
        parent: WorkoutSet,
        weightKg: Double,
    ) = checkNotNull(
        workouts.addDrop(
            parent.id,
            WorkoutSet(exerciseId = parent.exerciseId, date = parent.date, weightKg = weightKg, reps = 10),
        ),
    )

    @Test
    fun `a set's drops are numbered with it, directly under it, and a set with drops counts once (EFF-03)`() =
        runTest {
            val first = log(today, 80.0, 8)
            log(today, 82.5, 6)
            drop(first, 60.0)
            drop(first, 40.0)
            val viewModel = viewModel()
            viewModel.onShown()

            val day =
                viewModel.uiState.value.days
                    .single()
            assertEquals(listOf(80.0, 60.0, 40.0, 82.5), day.sets.map { it.set.weightKg })
            assertEquals(listOf(1, 1, 1, 2), day.sets.map { it.number })
            assertEquals(listOf(false, true, true, false), day.sets.map { it.isDrop })
            assertEquals(2, day.totals.setCount)
        }

    @Test
    fun `selecting a drop selects its set, and copying a set takes its drops along (EFF-03)`() =
        runTest {
            val first = log(today.minusDays(3), 80.0, 8)
            val second = log(today.minusDays(3), 85.0, 5)
            val firstDrop = drop(first, 60.0)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onSetLongClick(firstDrop.id)
            assertEquals(setOf(first.id), viewModel.uiState.value.selectedSetIds)
            viewModel.onSetClick(second.id)
            viewModel.onSetClick(firstDrop.id)
            assertEquals(
                "a tap on the drop deselects its set",
                setOf(second.id),
                viewModel.uiState.value.selectedSetIds,
            )
            viewModel.onSetClick(first.id)

            viewModel.onCopyClick()

            val onToday = workouts.observeSetsOn(today, bench.id).first()
            assertEquals(listOf(80.0, 60.0, 85.0), onToday.map { it.weightKg })
            assertEquals(listOf(false, true, false), onToday.map { it.isDrop })
        }

    @Test
    fun `Copy in a set's details takes the set's drops along (EFF-03)`() =
        runTest {
            val set = log(today.minusDays(3), 80.0, 8)
            drop(set, 60.0)
            drop(set, 40.0)
            log(today.minusDays(3), 85.0, 5)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onCopySetClick(set.id)

            val onToday = workouts.observeSetsOn(today, bench.id).first()
            assertEquals(listOf(80.0, 60.0, 40.0), onToday.map { it.weightKg })
            assertEquals(listOf(false, true, true), onToday.map { it.isDrop })
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
        }

    @Test
    fun `Copy in a drop's details copies its whole chain, the set and all its drops (EFF-03)`() =
        runTest {
            val set = log(today.minusDays(3), 80.0, 8)
            drop(set, 60.0)
            val second = drop(set, 40.0)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onCopySetClick(second.id)

            val onToday = workouts.observeSetsOn(today, bench.id).first()
            assertEquals(listOf(80.0, 60.0, 40.0), onToday.map { it.weightKg })
            assertEquals(listOf(false, true, true), onToday.map { it.isDrop })
            assertEquals(HistoryExit.ShowTrack, viewModel.uiState.value.exit)
        }

    @Test
    fun `a copy that stores nothing does not report success`() =
        runTest {
            // A drop whose set is gone (no write of the app leaves one, a restored backup might) is never copied alone.
            val orphan =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = bench.id,
                        date = today.minusDays(3),
                        weightKg = 60.0,
                        reps = 8,
                        setType = SetType.DROP,
                        parentSetId = 9_999,
                    ),
                )
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSetClick(orphan.id)

            viewModel.onCopySetClick(orphan.id)

            assertNotNull("the details stay open", viewModel.uiState.value.details)
            assertNull(viewModel.uiState.value.exit)
            assertTrue(workouts.observeSetsOn(today, bench.id).first().isEmpty())
        }

    @Test
    fun `deselecting the last set ends the selection and cancelling forgets it`() =
        runTest {
            val first = log(today.minusDays(3), 70.0, 5)
            val second = log(today.minusDays(3), 75.0, 4)
            val viewModel = viewModel()
            viewModel.onShown()

            viewModel.onSetLongClick(first.id)
            // While selecting, pressing and holding toggles like a tap.
            viewModel.onSetLongClick(second.id)
            assertEquals(setOf(first.id, second.id), viewModel.uiState.value.selectedSetIds)
            viewModel.onSetClick(second.id)
            viewModel.onSetClick(first.id)
            assertFalse(viewModel.uiState.value.isSelecting)

            viewModel.onSetLongClick(second.id)
            viewModel.onSelectionCancel()
            assertFalse(viewModel.uiState.value.isSelecting)
            assertTrue(
                viewModel.uiState.value.selectedSetIds
                    .isEmpty(),
            )
            assertTrue(workouts.observeSetsOn(today, bench.id).first().isEmpty())
        }

    @Test
    fun `copying with nothing selected does nothing`() =
        runTest {
            log(today.minusDays(1))
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSetLongClick(workouts.allSets.first().id)
            viewModel.onSetLongClick(workouts.allSets.first().id)

            viewModel.onCopyClick()

            assertNull(viewModel.uiState.value.exit)
            assertTrue(workouts.observeSetsOn(today, bench.id).first().isEmpty())
        }

    @Test
    fun `editing a set asks to open it on its own day and closes the details`() =
        runTest {
            val set = log(today.minusDays(4))
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSetClick(set.id)

            viewModel.onEditClick(set.id)

            assertEquals(HistoryExit.EditSet(today.minusDays(4), set.id), viewModel.uiState.value.exit)
            assertNull(viewModel.uiState.value.details)
            viewModel.onExitHandled()
            assertNull(viewModel.uiState.value.exit)
        }

    @Test
    fun `selection, open totals and details and the loaded pages are restored from saved state`() =
        runTest {
            logDays(HistoryViewModel.PAGE_SIZE + 10)
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onShown()
            first.onLoadMore()
            val setIds =
                first.uiState.value.days
                    .flatMap { day -> day.sets.map { it.set.id } }
            first.onDateClick(today)
            first.onSetLongClick(setIds[0])
            first.onSetClick(setIds[35])

            // The process was killed: a new ViewModel on the saved state loads as many workouts as before.
            val restored = viewModel(savedState = savedState)
            assertTrue(restored.uiState.value.isLoading)
            restored.onShown()

            val state = restored.uiState.value
            assertEquals(HistoryViewModel.PAGE_SIZE + 10, state.days.size)
            // A page that is exactly full may be followed by an empty one, so the end is found by the next load.
            assertFalse(state.endReached)
            assertTrue(state.isSelecting)
            assertEquals(setOf(setIds[0], setIds[35]), state.selectedSetIds)
            assertEquals(today, state.totals!!.date)
        }

    @Test
    fun `details survive being restored`() =
        runTest {
            val set = log(today.minusDays(1))
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onShown()
            first.onSetClick(set.id)

            val restored = viewModel(savedState = savedState)
            restored.onShown()

            assertEquals(
                set.id,
                restored.uiState.value.details!!
                    .set.id,
            )
        }

    @Test
    fun `a selected set that was deleted drops out of the selection`() =
        runTest {
            val keep = log(today.minusDays(1))
            val gone = log(today.minusDays(2))
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSetLongClick(keep.id)
            viewModel.onSetClick(gone.id)

            workouts.deleteSet(gone.id)
            viewModel.onShown()

            assertEquals(setOf(keep.id), viewModel.uiState.value.selectedSetIds)
        }

    @Test
    fun `the weight unit is the exercise's own, resolved by WeightUnitRules`() =
        runTest {
            val pounds = bench.copy(id = 3, name = "Pounds Press", weightUnit = ExerciseWeightUnit.POUNDS)
            val kilograms = bench.copy(id = 4, name = "Kilo Press", weightUnit = ExerciseWeightUnit.KILOGRAMS)
            val imperialApp = FakeSettingsRepository().also { it.setUnitSystem(UnitSystem.IMPERIAL) }
            val allExercises = FakeExerciseRepository(listOf(bench, pounds, kilograms))

            fun stateOf(
                exercise: Exercise,
                settings: FakeSettingsRepository,
            ): HistoryViewModel {
                val viewModel =
                    HistoryViewModel(
                        key = TrainingKey(exercise.id, today.toString()),
                        savedState = SavedStateHandle(),
                        settings = settings,
                        history = history,
                        exercises = allExercises,
                        copySets =
                            CopySetsUseCase(
                                SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                            ),
                    )
                viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
                return viewModel
            }
            log(today.minusDays(1), exercise = pounds)
            val metricApp = FakeSettingsRepository()

            assertEquals(UnitSystem.IMPERIAL, stateOf(pounds, metricApp).uiState.value.unitSystem)
            assertEquals(UnitSystem.METRIC, stateOf(kilograms, imperialApp).uiState.value.unitSystem)
            assertEquals(UnitSystem.IMPERIAL, stateOf(bench, imperialApp).uiState.value.unitSystem)
            assertEquals(UnitSystem.METRIC, stateOf(bench, metricApp).uiState.value.unitSystem)
        }

    @Test
    fun `an exercise that no longer exists shows nothing and does not crash`() =
        runTest {
            log(today.minusDays(1))
            val viewModel = viewModel(Exercise(id = 99, name = "Gone", categoryId = 1, type = ExerciseType.REPS))

            viewModel.onShown()
            viewModel.onSetLongClick(1L)
            viewModel.onCopyClick()

            assertTrue(
                viewModel.uiState.value.days
                    .isEmpty(),
            )
            assertTrue(viewModel.uiState.value.isLoading)
        }

    @Test
    fun `sets deleted underneath the history are gone when the tab is shown again`() =
        runTest {
            val only = log(today.minusDays(1))
            val viewModel = viewModel()
            viewModel.onShown()
            viewModel.onSetClick(only.id)
            viewModel.onDateClick(today.minusDays(1))

            workouts.deleteSet(only.id)
            viewModel.onShown()

            assertTrue(viewModel.uiState.value.isEmpty)
            assertNull(viewModel.uiState.value.details)
            assertNull(viewModel.uiState.value.totals)
        }
}
