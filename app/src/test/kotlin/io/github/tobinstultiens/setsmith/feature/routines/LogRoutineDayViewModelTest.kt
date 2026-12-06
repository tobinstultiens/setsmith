package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.LogPlannedRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ResolveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.navigation.LogRoutineDayKey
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class LogRoutineDayViewModelTest {
    private val bench =
        Exercise(
            id = 10,
            name = "Bench Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.KILOGRAMS,
        )
    private val curl =
        Exercise(
            id = 11,
            name = "Barbell Curl",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val row = Exercise(id = 12, name = "Barbell Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val tuesday = LocalDate.of(2026, 12, 1)

    private val exercises = FakeExerciseRepository(listOf(bench, curl, row))
    private val settings = FakeSettingsRepository()

    // The day already has a bench press set: logged sets of the bench press go after it.
    private val workouts =
        FakeWorkoutRepository(
            listOf(WorkoutSet(id = 1, exerciseId = bench.id, date = tuesday, weightKg = 60.0, reps = 10)),
        )
    private val transfers = FakeWorkoutTransferRepository(workouts) { id -> exercises.byId(id)?.type }
    private val routines = FakeRoutineRepository()
    private val dayId = runBlocking { routines.addDay(routines.addRoutine(Routine(name = "Upper / Lower")), "Upper")!! }
    private val entries =
        runBlocking {
            routines.addExercisesToDay(dayId, listOf(bench.id, curl.id, row.id))
            routines.observeDayExercises(dayId).first().map { it.id }
        }
    private val benchEntry = entries[0]
    private val curlEntry = entries[1]

    init {
        runBlocking {
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(weightKg = 100.0, reps = 5))
            // A bodyweight set: reps without a weight is logged with weight 0.
            routines.addPredefinedSet(benchEntry, PredefinedSetValues(reps = 5))
            // Nothing to fill it in from: no earlier curl.
            routines.addPredefinedSet(curlEntry, PredefinedSetValues.Blank)
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun FakeExerciseRepository.byId(id: Long) = runBlocking { getExercise(id) }

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): LogRoutineDayViewModel {
        val viewModel =
            LogRoutineDayViewModel(
                LogRoutineDayKey(dayId, tuesday.toString()),
                routines,
                routines,
                exercises,
                settings,
                ResolveRoutineDayUseCase(routines, routines, exercises, FakeExerciseHistoryRepository(workouts)),
                LogPlannedRoutineDayUseCase(transfers, exercises, settings),
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `the review names the day, starts with every set ticked in the day's order and blocks a missing value`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(tuesday, state.date)
            assertEquals("Upper", state.dayName)
            assertEquals(listOf("Bench Press", "Barbell Curl", "Barbell Row"), state.exercises.map { it.name })
            assertEquals(
                listOf(PredefinedSetValues(weightKg = 100.0, reps = 5), PredefinedSetValues(reps = 5)),
                state.exercises[0].sets.map { it.values },
            )
            assertTrue(state.exercises.flatMap { it.sets }.all { it.isTicked })
            assertEquals("a weight left blank with reps is not missing", listOf(false, false), missing(state, 0))
            assertEquals(listOf(true), missing(state, 1))
            assertEquals(
                "an exercise without predefined sets has none to log",
                emptyList<LogSetUi>(),
                state.exercises[2].sets,
            )
            assertEquals(3, state.tickedCount)
            assertTrue(state.hasMissing)
            assertFalse(state.canSave)
        }

    private fun missing(
        state: LogRoutineDayUiState,
        exercise: Int,
    ) = state.exercises[exercise].sets.map { it.isMissing }

    @Test
    fun `unticking the set that lacks a value allows saving, and an exercise ticks and unticks all its sets`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSetTickChange(1, 0, false)
            assertFalse(viewModel.uiState.value.hasMissing)
            assertTrue(viewModel.uiState.value.canSave)
            assertEquals(2, viewModel.uiState.value.tickedCount)

            viewModel.onExerciseTickChange(0, false)
            assertTrue(
                viewModel.uiState.value.exercises[0]
                    .isNoneTicked,
            )
            assertFalse("nothing ticked: nothing to log", viewModel.uiState.value.canSave)

            viewModel.onExerciseTickChange(0, true)
            assertTrue(
                viewModel.uiState.value.exercises[0]
                    .isAllTicked,
            )
        }

    @Test
    fun `the editor changes a set in the exercise's own unit, and ticks and edits survive the process being killed`() =
        runTest {
            settings.setUnitSystem(UnitSystem.METRIC)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onSetTickChange(0, 1, false)

            // The curl is in pounds.
            viewModel.onSetClick(1, 0)
            assertEquals(
                UnitSystem.IMPERIAL,
                viewModel.uiState.value.editor
                    ?.weightUnits,
            )
            assertTrue(
                viewModel.uiState.value.editor!!
                    .isMissing,
            )
            viewModel.onWeightChange(45.0)
            viewModel.onRepsChange(10.0)

            val restored = viewModel(copyOf(savedState))
            val editor = restored.uiState.value.editor!!
            assertEquals(45.0, editor.entry.weight!!, 1e-9)
            assertEquals(10, editor.entry.reps)
            assertFalse(editor.isMissing)

            restored.onEditorDone()
            val state = restored.uiState.value
            assertNull(state.editor)
            val set = state.exercises[1].sets.single()
            assertEquals(UnitConverter.toStoredKilograms(45.0, UnitSystem.IMPERIAL), set.values.weightKg!!, 1e-9)
            assertEquals(10, set.values.reps)
            assertFalse(set.isMissing)
            assertFalse("the untick was kept", state.exercises[0].sets[1].isTicked)
            assertTrue(state.canSave)
        }

    @Test
    fun `cancelling the editor keeps the set as it was`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSetClick(0, 0)
            viewModel.onRepsChange(8.0)
            viewModel.onEditorDismiss()

            assertNull(viewModel.uiState.value.editor)
            assertEquals(
                5,
                viewModel.uiState.value.exercises[0]
                    .sets[0]
                    .values.reps,
            )
        }

    @Test
    fun `nothing is logged while a ticked set lacks a value`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSave()

            assertEquals(emptyList<Any>(), transfers.logRequests)
            assertFalse(viewModel.uiState.value.isLogged)
            assertEquals(1, workouts.allSets.size)
        }

    @Test
    fun `log adds the ticked sets after the day's own, not completed, recreates the superset and goes home once`() =
        runTest {
            routines.createRoutineSuperset(dayId, listOf(benchEntry, curlEntry), SupersetSettings("Push pull", PURPLE))
            val viewModel = viewModel()
            viewModel.onSetClick(1, 0)
            viewModel.onWeightChange(45.0)
            viewModel.onRepsChange(10.0)
            viewModel.onEditorDone()

            viewModel.onSave()

            assertTrue(viewModel.uiState.value.isLogged)
            assertEquals(1, transfers.logRequests.size)
            val day =
                workouts.allSets.filter { it.date == tuesday }.sortedWith(
                    compareBy({ it.exercisePosition }, { it.order }),
                )
            assertEquals(listOf(bench.id, bench.id, bench.id, curl.id), day.map { it.exerciseId })
            assertEquals("the bench press keeps its own set first", 1L, day.first().id)
            assertEquals(listOf(60.0, 100.0, 0.0), day.take(3).map { it.weightKg })
            assertTrue(day.none { it.isCompleted })
            // The routine's sets are planned until they are done (EFF-06); the day's own set stays done.
            assertEquals(listOf(false, true, true, true), day.map { it.isPlanned })
            val superset = workouts.supersetsOn(tuesday).single()
            assertEquals("Push pull", superset.name)
            assertEquals(PURPLE, superset.color)
            assertEquals(listOf(bench.id, curl.id), superset.exerciseIds)

            viewModel.onLoggedShown()
            assertFalse(viewModel.uiState.value.isLogged)
            viewModel.onSave()
            assertEquals("a second tap after the log does not log again", 1, transfers.logRequests.size)
        }

    @Test
    fun `a log the storage refuses keeps the review with its ticks and edits and says so until it is tried again`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onSetTickChange(0, 1, false)
            viewModel.onSetClick(1, 0)
            viewModel.onWeightChange(45.0)
            viewModel.onRepsChange(10.0)
            viewModel.onEditorDone()
            transfers.beforeWrite = { error("disk full") }

            viewModel.onSave()

            val failed = viewModel.uiState.value
            assertTrue(failed.saveFailed)
            assertFalse(failed.isLogged)
            assertFalse(failed.isSaving)
            assertTrue("the review can be logged again", failed.canSave)
            assertEquals(listOf(true, false), failed.exercises[0].sets.map { it.isTicked })
            val edited = failed.exercises[1].sets[0].values
            assertEquals(UnitConverter.toStoredKilograms(45.0, UnitSystem.IMPERIAL), edited.weightKg!!, 1e-9)
            assertEquals(10, edited.reps)
            assertEquals("nothing was written", 1, workouts.allSets.size)
            val restored = viewModel(copyOf(savedState)).uiState.value
            assertTrue("the message survives the process being killed", restored.saveFailed)

            // A change takes the message away; the next log goes through.
            viewModel.onSetTickChange(0, 1, true)
            assertFalse(viewModel.uiState.value.saveFailed)
            transfers.beforeWrite = {}
            viewModel.onSave()
            assertTrue(viewModel.uiState.value.isLogged)
            assertFalse(viewModel.uiState.value.saveFailed)
        }

    @Test
    fun `a day with the same exercises twice in two supersets shows both and logs one superset`() =
        runTest {
            // "Add from workout" twice from a day with bench press and row in a superset.
            val twice = routines.addDay(routines.addRoutine(Routine(name = "Twice")), "Twice")!!
            routines.addExercisesToDay(twice, listOf(bench.id, row.id, bench.id, row.id))
            val ids = routines.observeDayExercises(twice).first().map { it.id }
            ids.forEach { routines.addPredefinedSet(it, PredefinedSetValues(weightKg = 50.0, reps = 5)) }
            routines.createRoutineSuperset(twice, ids.take(2), SupersetSettings("First", PURPLE))
            routines.createRoutineSuperset(twice, ids.drop(2), SupersetSettings("Second", PURPLE))
            val viewModel =
                LogRoutineDayViewModel(
                    LogRoutineDayKey(twice, tuesday.toString()),
                    routines,
                    routines,
                    exercises,
                    settings,
                    ResolveRoutineDayUseCase(routines, routines, exercises, FakeExerciseHistoryRepository(workouts)),
                    LogPlannedRoutineDayUseCase(transfers, exercises, settings),
                    SavedStateHandle(),
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            val state = viewModel.uiState.value
            assertEquals(listOf(0, 1, 2, 3), state.exercises.map { it.index })
            assertEquals(listOf("First", "First", "Second", "Second"), state.exercises.map { it.superset?.name })

            viewModel.onSave()

            assertTrue(viewModel.uiState.value.isLogged)
            assertFalse(viewModel.uiState.value.saveFailed)
            assertEquals(listOf(listOf(bench.id, row.id)), workouts.supersetsOn(tuesday).map { it.exerciseIds })
            // The day's own bench press set and the four logged ones.
            assertEquals(5, workouts.allSets.count { it.date == tuesday && it.exerciseId in setOf(bench.id, row.id) })
        }

    @Test
    fun `when nothing can be logged the screen says so once`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onExerciseTickChange(0, false)
            viewModel.onExerciseTickChange(1, false)

            viewModel.onSave()

            assertTrue(viewModel.uiState.value.nothingLogged)
            assertFalse(viewModel.uiState.value.isLogged)
            viewModel.onNothingLoggedShown()
            assertFalse(viewModel.uiState.value.nothingLogged)
        }

    @Test
    fun `the review survives as text with blanks, units and ticks`() {
        val review =
            listOf(
                LogReviewExercise(
                    routineExerciseId = 3,
                    exerciseId = 10,
                    sets =
                        listOf(
                            LogReviewSet(PredefinedSetValues(weightKg = 102.0583, reps = 5)),
                            LogReviewSet(PredefinedSetValues(reps = 5), isTicked = false),
                            LogReviewSet(
                                PredefinedSetValues(
                                    distanceMetres = 1609.344,
                                    distanceUnit = DistanceUnit.MILES,
                                    durationSeconds = 90,
                                ),
                            ),
                        ),
                ),
                LogReviewExercise(routineExerciseId = 4, exerciseId = 12, sets = emptyList()),
            )

        assertEquals(review, LogReviewCodec.decode(LogReviewCodec.encode(review)))
        assertEquals(emptyList<LogReviewExercise>(), LogReviewCodec.decode(LogReviewCodec.encode(emptyList())))
    }

    @Test
    fun `the review keeps each set's plan as text, and reads a review written before plans`() {
        val drops = PlannedDrops.of(listOf(70, 50))!!
        val review =
            listOf(
                LogReviewExercise(
                    routineExerciseId = 3,
                    exerciseId = 10,
                    sets =
                        listOf(
                            LogReviewSet(
                                PredefinedSetValues(weightKg = 60.0, reps = 8),
                                plan = SetPlan(RepRange.of(8, 12), Effort.of(8)),
                                drops = drops,
                            ),
                            LogReviewSet(PredefinedSetValues(reps = 5), plan = SetPlan(effort = Effort.of(9))),
                            LogReviewSet(PredefinedSetValues(reps = 5), isTicked = false),
                        ),
                ),
            )

        assertEquals(review, LogReviewCodec.decode(LogReviewCodec.encode(review)))
        // The text of a review kept before EFF-04: six fields per set.
        assertEquals(
            listOf(LogReviewExercise(3, 10, listOf(LogReviewSet(PredefinedSetValues(weightKg = 60.0, reps = 8))))),
            LogReviewCodec.decode("3;10;1,60.0,8,,,"),
        )
    }

    @Test
    fun `the review shows each set's plan and logs its range, target and planned drops`() =
        runTest {
            val set = routines.observePredefinedSets(benchEntry).first().first()
            routines.updatePredefinedSetPlan(
                set.id,
                PredefinedSetPlan(8, Effort.of(8), PlannedDrops.of(listOf(50))!!),
                ExerciseType.WEIGHT_AND_REPS,
            )
            val viewModel = viewModel()

            val summary =
                viewModel.uiState.value.exercises[0]
                    .sets[0]
                    .summary
            assertEquals(RepRange.of(5, 8), summary.range)
            assertEquals(Effort.of(8), summary.effort)
            assertEquals(listOf(50), summary.drops)

            viewModel.onExerciseTickChange(1, false)
            viewModel.onSave()

            val logged = workouts.allSets.filter { it.date == tuesday && it.isPlanned }
            val head = logged.first { it.parentSetId == null && it.weightKg == 100.0 }
            assertEquals(SetPlan(RepRange.of(5, 8), Effort.of(8)), head.plan)
            val drop = logged.single { it.parentSetId == head.id }
            assertEquals(50, drop.dropPercent)
            assertEquals(50.0, drop.weightKg!!, 0.0)
        }

    private companion object {
        val PURPLE = CategoryRules.palette[4]
    }
}
