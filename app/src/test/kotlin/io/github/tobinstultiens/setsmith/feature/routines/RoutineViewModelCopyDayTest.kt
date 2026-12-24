package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddWorkoutToRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutinesKey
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Copying a day of the routine screen to another routine (RTN-04). */
@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelCopyDayTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt(), position = 0)
    private val bench = Exercise(id = 10, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 11, name = "Barbell Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val exercises = FakeExerciseRepository(listOf(bench, row))
    private val workouts = FakeWorkoutRepository()
    private val routines = FakeRoutineRepository()
    private val upperLower = runBlocking { routines.addRoutine(Routine(name = "Upper Lower")) }
    private val upper = runBlocking { routines.addDay(upperLower, "Upper")!! }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        runBlocking { routines.addDay(upperLower, "Lower") }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): RoutineViewModel {
        val viewModel =
            RoutineViewModel(
                RoutinesKey(LocalDate.of(2026, 11, 30).toString()),
                routines,
                routines,
                routines,
                routines,
                exercises,
                FakeCategoryRepository(listOf(chest)),
                SaveRoutineUseCase(routines),
                SaveRoutineDayUseCase(routines),
                CopyRoutineUseCase(routines),
                AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), routines),
                workouts,
                routines,
                FakeSettingsRepository(),
                SavedStateHandle(),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun exerciseIdsOf(dayId: Long) = routines.observeDayExercises(dayId).first().map { it.exerciseId }

    @Test
    fun `a day is copied to the end of the chosen routine, and the screen stays and says where it went`() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Push"))
            val arms = routines.addRoutine(Routine(name = "arms"))
            routines.addDay(push, "Day A")
            routines.addExercisesToDay(upper, listOf(bench.id, row.id))
            val viewModel = viewModel()
            viewModel.onSelectRoutine(upperLower)
            viewModel.onEditingChange(true)

            viewModel.onCopyDayClick(upper)
            val open = viewModel.uiState.value
            assertEquals(upper, open.copyingDayId)
            // The other routines in the order of the switcher, without the one shown.
            assertEquals(listOf(arms, push), open.otherRoutines.map { it.id })
            viewModel.onCopyDayTo(push)
            // A second tap of a double tap finds the list closed.
            viewModel.onCopyDayTo(push)

            val state = viewModel.uiState.value
            assertNull(state.copyingDayId)
            assertEquals(DayCopyUi.Copied("Upper", "Push"), state.dayCopy)
            assertEquals(upperLower, state.routineId)
            assertTrue(state.isEditing)
            assertEquals(listOf("Upper", "Lower"), state.days.map { it.name })
            val pushDays = routines.observeDays(push).first().map { it.day }
            assertEquals(listOf("Day A", "Upper"), pushDays.map { it.name })
            assertEquals(listOf(bench.id, row.id), exerciseIdsOf(pushDays.last().id))

            viewModel.onDayCopyShown()
            assertNull(viewModel.uiState.value.dayCopy)
        }

    @Test
    fun `dismissing the list of routines copies nothing, and opening it again ends the last message`() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Push"))
            val viewModel = viewModel()
            viewModel.onSelectRoutine(upperLower)

            viewModel.onCopyDayClick(upper)
            viewModel.onDismissCopyDay()
            viewModel.onCopyDayTo(push)
            assertNull(viewModel.uiState.value.copyingDayId)
            assertNull(viewModel.uiState.value.dayCopy)
            assertEquals(0, routines.observeDays(push).first().size)

            viewModel.onCopyDayClick(upper)
            viewModel.onCopyDayTo(push)
            viewModel.onCopyDayClick(upper)
            assertNull(viewModel.uiState.value.dayCopy)
            viewModel.onCopyDayTo(push)
            assertEquals(DayCopyUi.Copied("Upper", "Push"), viewModel.uiState.value.dayCopy)
            assertEquals(2, routines.observeDays(push).first().size)
        }

    @Test
    fun `copying a day that is gone, or to a routine that is gone, copies nothing and says so`() =
        runTest {
            val push = routines.addRoutine(Routine(name = "Push"))
            val viewModel = viewModel()
            viewModel.onSelectRoutine(upperLower)

            viewModel.onCopyDayClick(upper)
            routines.deleteRoutine(push, RoutineContents(0, 0))
            viewModel.onCopyDayTo(push)
            assertEquals(DayCopyUi.Failed, viewModel.uiState.value.dayCopy)
            viewModel.onDayCopyShown()
            assertNull(viewModel.uiState.value.dayCopy)

            val pull = routines.addRoutine(Routine(name = "Pull"))
            viewModel.onCopyDayClick(upper)
            routines.deleteDay(upper, confirmedExerciseCount = 0)
            // The list closes with its day; a tap that was already under way is answered.
            assertNull(viewModel.uiState.value.copyingDayId)
            viewModel.onCopyDayTo(pull)
            assertEquals(DayCopyUi.Failed, viewModel.uiState.value.dayCopy)
            assertEquals(0, routines.observeDays(pull).first().size)
        }
}
