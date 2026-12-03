package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveRoutineUseCase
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

@OptIn(ExperimentalCoroutinesApi::class)
class RoutineListViewModelTest {
    private val routines = FakeRoutineRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()): RoutineListViewModel {
        val viewModel = RoutineListViewModel(routines, SaveRoutineUseCase(routines), savedState)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `without routines the list is empty and no dialog is open`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(emptyList<RoutineRow>(), state.routines)
            assertNull(state.draft)
            assertNull(state.openRoutineId)
        }

    @Test
    fun `the routines are listed by name with their notes and number of days`() =
        runTest {
            val upper = routines.addRoutine(Routine(name = "upper / lower", notes = "Deload"))
            val push = routines.addRoutine(Routine(name = "Push"))
            routines.addDay(push, "Day A")
            routines.addDay(push, "Day B")

            val rows = viewModel().uiState.value.routines

            assertEquals(listOf(push to 2, upper to 0), rows.map { it.id to it.dayCount })
            assertEquals(listOf("Push", "upper / lower"), rows.map { it.name })
            assertEquals("Deload", rows[1].notes)
        }

    @Test
    fun `creating a routine stores it trimmed, closes the dialog and asks to open it once`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onAddClick()
            assertEquals(
                "",
                viewModel.uiState.value.draft
                    ?.name,
            )
            assertNull(
                "an untouched empty name shows no error yet",
                viewModel.uiState.value.draft
                    ?.nameError,
            )
            viewModel.onNameChange("  Push  ")
            viewModel.onNotesChange(" Heavy first. ")
            viewModel.onSave()

            val stored =
                routines
                    .observeRoutines()
                    .first()
                    .single()
                    .routine
            assertEquals(Routine(stored.id, "Push", "Heavy first."), stored)
            assertNull(viewModel.uiState.value.draft)
            assertEquals(stored.id, viewModel.uiState.value.openRoutineId)
            viewModel.onRoutineOpened()
            assertNull(viewModel.uiState.value.openRoutineId)
        }

    @Test
    fun `a name taken ignoring case is shown as it is typed and cannot be saved`() =
        runTest {
            routines.addRoutine(Routine(name = "Push"))
            val viewModel = viewModel()

            viewModel.onAddClick()
            viewModel.onNameChange(" PUSH ")

            val draft = viewModel.uiState.value.draft!!
            assertEquals(RoutineNameError.TAKEN, draft.nameError)
            assertFalse(draft.canSave)
            viewModel.onSave()
            assertEquals(1, routines.observeRoutines().first().size)
            assertTrue("the dialog stays open", viewModel.uiState.value.draft != null)
        }

    @Test
    fun `an emptied name shows its error`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick()

            viewModel.onNameChange("P")
            viewModel.onNameChange("  ")

            assertEquals(
                RoutineNameError.EMPTY,
                viewModel.uiState.value.draft
                    ?.nameError,
            )
        }

    @Test
    fun `cancelling the dialog stores nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick()
            viewModel.onNameChange("Push")

            viewModel.onDismissDraft()

            assertNull(viewModel.uiState.value.draft)
            assertEquals(emptyList<Any>(), routines.observeRoutines().first())
        }

    @Test
    fun `an open dialog and a routine waiting to be opened survive the process being restored`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            first.onAddClick()
            first.onNameChange("Pull")
            first.onNotesChange("Rows")

            val restoredState = copyOf(savedState)
            val restored = viewModel(restoredState)

            assertEquals(
                "Pull",
                restored.uiState.value.draft
                    ?.name,
            )
            assertEquals(
                "Rows",
                restored.uiState.value.draft
                    ?.notes,
            )
            restored.onSave()
            val id =
                routines
                    .observeRoutines()
                    .first()
                    .single()
                    .routine.id
            val reopened = viewModel(copyOf(restoredState))
            assertNull(reopened.uiState.value.draft)
            assertEquals(id, reopened.uiState.value.openRoutineId)
        }
}
