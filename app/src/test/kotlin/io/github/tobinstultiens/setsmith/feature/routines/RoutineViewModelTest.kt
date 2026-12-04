package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyRoutineUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineDayUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
import io.github.tobinstultiens.setsmith.navigation.RoutineKey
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

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineViewModelTest {
    private val routines = FakeRoutineRepository()
    private val naming = CopyNaming { original, n -> if (n == 1) "$original (copy)" else "$original (copy $n)" }
    private val pushId = runBlocking { routines.addRoutine(Routine(name = "Push", notes = "Heavy first")) }
    private val dayA = runBlocking { routines.addDay(pushId, "Day A")!! }
    private val dayB = runBlocking { routines.addDay(pushId, "Day B")!! }

    init {
        runBlocking { routines.addExercisesToDay(dayA, listOf(1L, 2L, 1L)) }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        routineId: Long = pushId,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): RoutineViewModel {
        val viewModel =
            RoutineViewModel(
                RoutineKey(routineId, "2026-12-02"),
                routines,
                routines,
                SaveRoutineUseCase(routines),
                SaveRoutineDayUseCase(routines),
                CopyRoutineUseCase(routines),
                savedState,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun dayIds(routineId: Long = pushId) = routines.observeDays(routineId).first().map { it.day.id }

    @Test
    fun `shows the routine's notes and its days in order with their exercise counts`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals("Push", state.name)
            assertEquals("Heavy first", state.notes)
            assertEquals(listOf(RoutineDayRow(dayA, "Day A", 3), RoutineDayRow(dayB, "Day B", 0)), state.days)
            assertFalse(state.isFinished)
        }

    @Test
    fun `a day is added trimmed after the others, and an empty name is refused`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onAddDayClick()
            viewModel.onDayNameChange("   ")
            assertTrue(
                viewModel.uiState.value.dayDraft!!
                    .showError,
            )
            assertFalse(
                viewModel.uiState.value.dayDraft!!
                    .canSave,
            )
            viewModel.onSaveDay()
            assertEquals(2, dayIds().size)

            viewModel.onDayNameChange("  Day A ")
            viewModel.onSaveDay()

            assertNull(viewModel.uiState.value.dayDraft)
            assertEquals(
                "a day may share a name with another day",
                listOf("Day A", "Day B", "Day A"),
                viewModel.uiState.value.days
                    .map { it.name },
            )
        }

    @Test
    fun `a drop stores the new day order in one write`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onReorderDays(listOf(dayB, dayA))

            assertEquals(listOf(dayB, dayA), dayIds())
            assertEquals(listOf(listOf(dayB, dayA)), routines.reorders)
        }

    @Test
    fun `talkback moves a day down and stops at the end`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onMoveDay(dayA, 1)
            viewModel.onMoveDay(dayA, 1)

            assertEquals(listOf(dayB, dayA), dayIds())
            assertEquals("the second move changes nothing and writes nothing", 1, routines.reorders.size)
        }

    @Test
    fun `editing stores the trimmed name and notes, and a taken name is refused`() =
        runTest {
            routines.addRoutine(Routine(name = "Pull"))
            val viewModel = viewModel()

            viewModel.onEditClick()
            assertEquals(
                "Push",
                viewModel.uiState.value.draft
                    ?.name,
            )
            assertEquals(
                "Heavy first",
                viewModel.uiState.value.draft
                    ?.notes,
            )
            viewModel.onNameChange("pull")
            assertEquals(
                RoutineNameError.TAKEN,
                viewModel.uiState.value.draft
                    ?.nameError,
            )
            viewModel.onSaveDraft()
            assertEquals("Push", routines.observeRoutine(pushId).first()?.name)

            viewModel.onNameChange(" Push day ")
            viewModel.onNotesChange("")
            viewModel.onSaveDraft()

            assertEquals(Routine(pushId, "Push day", ""), routines.observeRoutine(pushId).first())
            assertNull(viewModel.uiState.value.draft)
        }

    @Test
    fun `keeping the routine's own name in another case is allowed`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEditClick()
            viewModel.onNameChange("PUSH")

            assertNull(
                viewModel.uiState.value.draft
                    ?.nameError,
            )
            viewModel.onSaveDraft()
            assertEquals("PUSH", routines.observeRoutine(pushId).first()?.name)
        }

    @Test
    fun `a copy gets a free name, holds every day and exercise, and is opened`() =
        runTest {
            routines.addRoutine(Routine(name = "push (COPY)"))
            val viewModel = viewModel()

            viewModel.onCopy(naming)

            val copyId = viewModel.uiState.value.openRoutineId!!
            assertEquals("Push (copy 2)", routines.observeRoutine(copyId).first()?.name)
            assertEquals("Heavy first", routines.observeRoutine(copyId).first()?.notes)
            assertEquals(
                listOf("Day A" to 3, "Day B" to 0),
                routines.observeDays(copyId).first().map { it.day.name to it.exerciseCount },
            )
            viewModel.onRoutineOpened()
            assertNull(viewModel.uiState.value.openRoutineId)
        }

    @Test
    fun `delete shows the counts and deletes the routine with its days once confirmed`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onDeleteClick()
            assertEquals(
                RoutineDeletionUi(RoutineContents(dayCount = 2, exerciseCount = 3), countsChanged = false),
                viewModel.uiState.value.deletion,
            )
            viewModel.onConfirmDelete()

            assertNull(routines.observeRoutine(pushId).first())
            assertEquals(emptyList<Any>(), routines.observeDays(pushId).first())
            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `a delete confirmed after the counts changed deletes nothing and shows the new counts`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onDeleteClick()

            routines.addExercisesToDay(dayB, listOf(5L))
            viewModel.onConfirmDelete()

            assertEquals(
                RoutineDeletionUi(RoutineContents(dayCount = 2, exerciseCount = 4), countsChanged = true),
                viewModel.uiState.value.deletion,
            )
            assertEquals("Push", routines.observeRoutine(pushId).first()?.name)
            viewModel.onConfirmDelete()
            assertNull(routines.observeRoutine(pushId).first())
        }

    @Test
    fun `cancelling the delete keeps the routine`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onDeleteClick()

            viewModel.onDismissDelete()

            assertNull(viewModel.uiState.value.deletion)
            assertEquals("Push", routines.observeRoutine(pushId).first()?.name)
        }

    @Test
    fun `a routine that no longer exists closes the screen`() =
        runTest {
            assertTrue(viewModel(routineId = 999).uiState.value.isFinished)
        }

    @Test
    fun `open dialogs survive the process being restored`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.onEditClick()
            first.onNameChange("Push A")
            first.onAddDayClick()
            first.onDayNameChange("Legs")
            first.onDeleteClick()

            val restored = viewModel(savedState = copyOf(savedState)).uiState.value

            assertEquals("Push A", restored.draft?.name)
            assertEquals("Heavy first", restored.draft?.notes)
            assertEquals("Legs", restored.dayDraft?.name)
            assertEquals(RoutineContents(2, 3), restored.deletion?.contents)
        }
}
