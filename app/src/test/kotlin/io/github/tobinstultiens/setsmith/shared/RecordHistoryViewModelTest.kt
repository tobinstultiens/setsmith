package io.github.tobinstultiens.setsmith.shared

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The record history panel's state over the fixture dataset, whose histories were worked out by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordHistoryViewModelTest {
    private val settings = FakeSettingsRepository()
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, FixtureDataset.sets)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exerciseId: Long = FixtureDataset.benchPress.id,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): RecordHistoryViewModel {
        val viewModel = RecordHistoryViewModel(exerciseId, savedState, settings, exercises)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun RecordHistoryUiState.ids() = entries.map { it.id }

    @Test
    fun `the panel is closed until a rep count is opened`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isOpen)
            assertTrue(state.entries.isEmpty())
        }

    @Test
    fun `opening a rep count lists its record sets newest first`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onOpen(4)

            val state = viewModel.uiState.value
            assertTrue(state.isOpen)
            assertEquals(4, state.reps)
            assertFalse(state.isLoading)
            // 85 kg on 09-21 (12), then 90 kg on 10-05 (13).
            assertEquals(listOf(13L, 12L), state.ids())
        }

    @Test
    fun `equal weights are not listed twice, a rep count with one set has that set`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onOpen(8)
            assertEquals(listOf(6L, 1L), viewModel.uiState.value.ids())
            viewModel.onOpen(9)
            assertEquals(listOf(18L), viewModel.uiState.value.ids())
        }

    @Test
    fun `the weights are shown in the unit of the exercise`() =
        runTest {
            // The squat was typed in pounds: an exercise with its own unit shows it in a metric app.
            val viewModel = viewModel(FixtureDataset.squat.id)

            viewModel.onOpen(5)

            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.unitSystem)
            assertEquals(listOf(23L, 22L, 21L), viewModel.uiState.value.ids())
        }

    @Test
    fun `a rep count without a record opens an empty history, not an error`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onOpen(2)

            val state = viewModel.uiState.value
            assertTrue(state.isOpen)
            assertFalse(state.isLoading)
            assertTrue(state.entries.isEmpty())
        }

    @Test
    fun `a date range limits the sets that count, both dates included`() =
        runTest {
            val viewModel = viewModel()

            // September only: 85 kg x 4 on 09-21 is the only 4-rep set.
            viewModel.onOpen(4, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 21))
            assertEquals(listOf(12L), viewModel.uiState.value.ids())
            // The end date is included, the day after is not.
            viewModel.onOpen(4, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 20))
            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
            // Opening again without a range uses the whole history.
            viewModel.onOpen(4)
            assertEquals(listOf(13L, 12L), viewModel.uiState.value.ids())
        }

    @Test
    fun `an exercise of another type has no history`() =
        runTest {
            val viewModel = viewModel(FixtureDataset.run.id)

            viewModel.onOpen(5)

            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
        }

    @Test
    fun `dismissing closes the panel`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOpen(4)

            viewModel.onDismiss()

            assertFalse(viewModel.uiState.value.isOpen)
            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
        }

    @Test
    fun `an open panel and its dates come back after the app was killed`() =
        runTest {
            val first = SavedStateHandle()
            viewModel(savedState = first).onOpen(4, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30))

            // What the system saves and gives to the new ViewModel.
            val restored =
                SavedStateHandle(first.keys().associateWith { first.get<Any?>(it) })
            val state = viewModel(savedState = restored).uiState.value

            assertTrue(state.isOpen)
            assertEquals(4, state.reps)
            assertEquals(listOf(12L), state.ids())
        }

    @Test
    fun `an exercise that is not found keeps the panel loading`() =
        runTest {
            val viewModel = viewModel(exerciseId = 999)

            viewModel.onOpen(5)

            assertTrue(viewModel.uiState.value.isLoading)
            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
        }
}
