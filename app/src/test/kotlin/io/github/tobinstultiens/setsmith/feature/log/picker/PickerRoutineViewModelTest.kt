package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CountLoggedRoutineExercisesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveRoutineContentsUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PickerRoutineViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val bench =
        Exercise(id = 10, name = "Barbell Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val fly = Exercise(id = 11, name = "Cable Fly", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 12, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val monday = LocalDate.of(2026, 11, 30)

    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val exercises = FakeExerciseRepository(listOf(bench, fly, squat))
    private val workouts = FakeWorkoutRepository()
    private val settings = FakeSettingsRepository()
    private val routines = FakeRoutineRepository()
    private val upperLower = runBlocking { routines.addRoutine(Routine(name = "Upper Lower")) }
    private val upper = runBlocking { routines.addDay(upperLower, "Upper")!! }
    private val lower = runBlocking { routines.addDay(upperLower, "Lower")!! }
    private val pushPull = runBlocking { routines.addRoutine(Routine(name = "Push Pull")) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking {
            routines.addExercisesToDay(upper, listOf(bench.id, fly.id))
            routines.addExercisesToDay(lower, listOf(squat.id))
            val benchEntry = routines.observeDayExercises(upper).first().first()
            routines.addPredefinedSet(benchEntry.id, PredefinedSetValues(100.0, 5))
            routines.addPredefinedSet(benchEntry.id, PredefinedSetValues(100.0, 5))
        }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        settings: SettingsRepository = this@PickerRoutineViewModelTest.settings,
    ): PickerRoutineViewModel {
        val viewModel =
            PickerRoutineViewModel(
                monday,
                savedState,
                routines,
                ObserveRoutineContentsUseCase(routines, routines, routines, routines),
                exercises,
                categories,
                CountLoggedRoutineExercisesUseCase(routines, workouts),
                settings,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `it opens on all exercises and offers every routine for the title menu in the routines' order`() =
        runTest {
            val state = viewModel().uiState.value

            assertNull(state.routineId)
            assertEquals(listOf("Push Pull", "Upper Lower"), state.routines.map { it.name })
            assertEquals(emptyList<Long>(), state.days.map { it.id })
        }

    @Test
    fun `with no routine the menu has nothing to offer but all exercises`() =
        runTest {
            val none = FakeRoutineRepository()
            val viewModel =
                PickerRoutineViewModel(
                    monday,
                    SavedStateHandle(),
                    none,
                    ObserveRoutineContentsUseCase(none, none, none, none),
                    exercises,
                    categories,
                    CountLoggedRoutineExercisesUseCase(none, workouts),
                    FakeSettingsRepository(),
                )
            viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))

            assertEquals(emptyList<PickerRoutineChoice>(), viewModel.uiState.value.routines)
            assertNull(viewModel.uiState.value.routineId)
        }

    @Test
    fun `a chosen routine lists its days with their exercises and set counts`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRoutineChosen(upperLower)

            val state = viewModel.uiState.value
            assertEquals(upperLower, state.routineId)
            assertEquals("Upper Lower", state.routine?.name)
            assertEquals(listOf("Upper", "Lower"), state.days.map { it.name })
            assertEquals(
                listOf(Triple("Barbell Bench Press", 10L, 2), Triple("Cable Fly", 11L, 0)),
                state.days[0].exercises.map { Triple(it.name, it.exerciseId, it.setCount) },
            )
            assertEquals(chest.color, state.days[0].exercises[0].categoryColor)
            assertEquals(listOf("Squat"), state.days[1].exercises.map { it.name })
        }

    @Test
    fun `an empty routine has no days`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRoutineChosen(pushPull)

            assertEquals(pushPull, viewModel.uiState.value.routineId)
            assertEquals(
                emptyList<Long>(),
                viewModel.uiState.value.days
                    .map { it.id },
            )
        }

    @Test
    fun `search filters the routine's exercises and hides the days without a match`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRoutineChosen(upperLower)

            viewModel.onQueryChange("pre bar")
            assertEquals(listOf("Upper" to listOf("Barbell Bench Press")), viewModel.uiState.value.lines())
            assertEquals(true, viewModel.uiState.value.isSearching)

            viewModel.onQueryChange("squ")
            assertEquals(listOf("Lower" to listOf("Squat")), viewModel.uiState.value.lines())

            viewModel.onQueryChange("deadlift")
            assertEquals(emptyList<Pair<String, List<String>>>(), viewModel.uiState.value.lines())

            viewModel.onQueryChange("")
            assertEquals(
                listOf("Upper", "Lower"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
            assertEquals(false, viewModel.uiState.value.isSearching)
        }

    @Test
    fun `the choice survives recreation with the saved state`() =
        runTest {
            val savedState = SavedStateHandle()
            viewModel(savedState).onRoutineChosen(upperLower)
            settings.setPickerRoutineId(pushPull)

            val recreated = viewModel(savedState.recreated())

            assertEquals(upperLower, recreated.uiState.value.routineId)
        }

    @Test
    fun `a picker opened anew starts on the routine chosen last`() =
        runTest {
            viewModel().onRoutineChosen(upperLower)

            val opened = viewModel().uiState.value

            assertEquals(upperLower, opened.routineId)
            assertEquals(listOf("Upper", "Lower"), opened.days.map { it.name })
        }

    @Test
    fun `a picker opened anew starts on all exercises once those were chosen again`() =
        runTest {
            settings.setPickerRoutineId(upperLower)
            viewModel().onRoutineChosen(null)

            assertNull(settings.pickerRoutineId.first())
            assertNull(viewModel().uiState.value.routineId)
        }

    @Test
    fun `a stored routine that was deleted is skipped`() =
        runTest {
            settings.setPickerRoutineId(pushPull)
            routines.deleteRoutine(pushPull, RoutineContents(dayCount = 0, exerciseCount = 0))

            val state = viewModel().uiState.value

            assertEquals(false, state.isLoading)
            assertNull(state.routineId)
        }

    @Test
    fun `all exercises chosen in an open picker beats the stored routine, also after process death`() =
        runTest {
            val savedState = SavedStateHandle()
            settings.setPickerRoutineId(upperLower)
            val viewModel = viewModel(savedState)

            viewModel.onRoutineChosen(null)
            // Another picker chose a routine since.
            settings.setPickerRoutineId(pushPull)

            assertNull(viewModel.uiState.value.routineId)
            assertNull(viewModel(savedState.recreated()).uiState.value.routineId)
        }

    @Test
    fun `the state is loading until the stored choice was read, never all exercises first`() =
        runTest {
            val stored = CompletableDeferred<Long?>()
            val viewModel = viewModel(settings = slowSettings(stored))
            assertEquals(true, viewModel.uiState.value.isLoading)

            stored.complete(upperLower)

            assertEquals(false, viewModel.uiState.value.isLoading)
            assertEquals(upperLower, viewModel.uiState.value.routineId)
        }

    @Test
    fun `a choice made before the stored one was read wins`() =
        runTest {
            val stored = CompletableDeferred<Long?>()
            val viewModel = viewModel(settings = slowSettings(stored))

            viewModel.onRoutineChosen(null)
            stored.complete(upperLower)

            assertEquals(false, viewModel.uiState.value.isLoading)
            assertNull(viewModel.uiState.value.routineId)
        }

    /** Settings whose stored picker routine arrives only when [stored] completes. */
    private fun slowSettings(stored: CompletableDeferred<Long?>): SettingsRepository =
        object : SettingsRepository by settings {
            override val pickerRoutineId = flow { emit(stored.await()) }
        }

    private fun SavedStateHandle.recreated() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    @Test
    fun `choosing all exercises again clears the choice`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRoutineChosen(upperLower)

            viewModel.onRoutineChosen(null)

            assertNull(viewModel.uiState.value.routineId)
        }

    @Test
    fun `a routine deleted meanwhile counts as not chosen`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRoutineChosen(pushPull)

            routines.deleteRoutine(pushPull, RoutineContents(dayCount = 0, exerciseCount = 0))

            assertNull(viewModel.uiState.value.routineId)
        }

    @Test
    fun `log all of a day without any of its exercises logged opens the review at once`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRoutineChosen(upperLower)

            viewModel.onLogAllClick(upper)

            assertEquals(upper, viewModel.uiState.value.openLogDayId)
            assertNull(viewModel.uiState.value.logWarning)
            viewModel.onLogOpened()
            assertNull(viewModel.uiState.value.openLogDayId)
        }

    @Test
    fun `log all asks first when the day being edited already has some of the exercises`() =
        runTest {
            workouts.addSet(WorkoutSet(exerciseId = bench.id, date = monday, weightKg = 60.0, reps = 10))
            val viewModel = viewModel()
            viewModel.onRoutineChosen(upperLower)

            viewModel.onLogAllClick(upper)

            assertEquals(PickerLogWarningUi(upper, 1), viewModel.uiState.value.logWarning)
            assertNull(viewModel.uiState.value.openLogDayId)

            viewModel.onDismissLogWarning()
            assertNull(viewModel.uiState.value.logWarning)
            assertNull(viewModel.uiState.value.openLogDayId)

            viewModel.onLogAllClick(upper)
            viewModel.onConfirmLog()
            assertNull(viewModel.uiState.value.logWarning)
            assertEquals(upper, viewModel.uiState.value.openLogDayId)
        }

    @Test
    fun `the date of the state is the day being edited`() =
        runTest {
            assertEquals(monday, viewModel().uiState.value.date)
        }

    private fun PickerRoutineUiState.lines() = days.map { day -> day.name to day.exercises.map { it.name } }
}
