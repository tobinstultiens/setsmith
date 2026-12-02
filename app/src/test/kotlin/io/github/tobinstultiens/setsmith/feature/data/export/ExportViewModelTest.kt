package io.github.tobinstultiens.setsmith.feature.data.export

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCsvExportRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import kotlinx.coroutines.CompletableDeferred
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
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val exports = FakeCsvExportRepository(rows = 12)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(handle: SavedStateHandle = SavedStateHandle()): ExportViewModel {
        val viewModel = ExportViewModel(handle, exports, CurrentDate(fixedClock("2026-12-02T15:30:00Z")))
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private val ExportViewModel.state get() = uiState.value

    @Test
    fun `starts idle with no range`() =
        runTest {
            val state = viewModel().state
            assertEquals(ExportUiState(), state)
            assertEquals(ExportDateRange.All, state.range)
            assertFalse(state.isBusy)
        }

    @Test
    fun `save asks for a destination with a dated name and then writes the file there with the range`() =
        runTest {
            val viewModel = viewModel()
            val start = LocalDate.of(2026, 12, 1)
            viewModel.onStartChanged(start)

            viewModel.onSaveClick(ExportKind.WORKOUTS)
            assertEquals(
                SaveRequest(ExportKind.WORKOUTS, "setsmith_workouts_2026-12-02.csv"),
                viewModel.state.saveRequest,
            )
            viewModel.onSaveRequestShown()
            assertNull(viewModel.state.saveRequest)

            viewModel.onDestinationChosen("content://docs/w.csv")
            assertEquals(
                listOf(
                    FakeCsvExportRepository.Call(
                        ExportKind.WORKOUTS,
                        ExportDateRange(start, null),
                        "content://docs/w.csv",
                    ),
                ),
                exports.saved,
            )
            assertEquals(ExportMessage.Exported(ExportKind.WORKOUTS, 12), viewModel.state.message)
            assertNull(viewModel.state.work)
        }

    @Test
    fun `the body file gets its own name`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSaveClick(ExportKind.BODY)
            assertEquals("setsmith_body_2026-12-02.csv", viewModel.state.saveRequest?.fileName)
        }

    @Test
    fun `a cancelled picker writes nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSaveClick(ExportKind.BODY)
            viewModel.onSaveRequestShown()
            viewModel.onDestinationChosen(null)
            assertTrue(exports.saved.isEmpty())
            assertNull(viewModel.state.message)
            assertFalse(viewModel.state.isBusy)
        }

    @Test
    fun `a failed write is reported`() =
        runTest {
            exports.succeeds = false
            val viewModel = viewModel()
            viewModel.onSaveClick(ExportKind.WORKOUTS)
            viewModel.onSaveRequestShown()
            viewModel.onDestinationChosen("content://docs/w.csv")
            assertEquals(ExportMessage.Failed, viewModel.state.message)
        }

    @Test
    fun `an empty export reports zero rows`() =
        runTest {
            exports.rows = 0
            val viewModel = viewModel()
            viewModel.onShareClick(ExportKind.BODY)
            assertEquals(ExportMessage.Exported(ExportKind.BODY, 0), viewModel.state.message)
        }

    @Test
    fun `share writes a share file and asks the route to open the share sheet`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEndChanged(LocalDate.of(2026, 12, 1))

            viewModel.onShareClick(ExportKind.BODY)
            assertEquals(
                listOf(
                    FakeCsvExportRepository.Call(
                        ExportKind.BODY,
                        ExportDateRange(null, LocalDate.of(2026, 12, 1)),
                        "setsmith_body_2026-12-02.csv",
                    ),
                ),
                exports.shared,
            )
            assertEquals("content://exports/setsmith_body_2026-12-02.csv", viewModel.state.shareRequest)
            viewModel.onShareRequestShown()
            assertNull(viewModel.state.shareRequest)
            assertEquals(ExportMessage.Exported(ExportKind.BODY, 12), viewModel.state.message)
        }

    @Test
    fun `only one export runs at a time`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            exports.gate = gate
            val viewModel = viewModel()

            viewModel.onShareClick(ExportKind.WORKOUTS)
            assertEquals(ExportKind.WORKOUTS, viewModel.state.work)
            assertTrue(viewModel.state.isBusy)
            viewModel.onShareClick(ExportKind.BODY)
            viewModel.onSaveClick(ExportKind.BODY)
            assertNull(viewModel.state.saveRequest)

            gate.complete(Unit)
            assertEquals(1, exports.shared.size)
            assertNull(viewModel.state.work)
        }

    @Test
    fun `a range that ends before it starts cannot be exported`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onStartChanged(LocalDate.of(2026, 12, 5))
            viewModel.onEndChanged(LocalDate.of(2026, 12, 1))
            assertFalse(viewModel.state.isRangeValid)

            viewModel.onSaveClick(ExportKind.WORKOUTS)
            viewModel.onShareClick(ExportKind.WORKOUTS)
            assertNull(viewModel.state.saveRequest)
            assertTrue(exports.shared.isEmpty())

            viewModel.onEndChanged(null)
            assertTrue(viewModel.state.isRangeValid)
        }

    @Test
    fun `the range survives the process being killed`() =
        runTest {
            val handle = SavedStateHandle()
            val first = viewModel(handle)
            first.onStartChanged(LocalDate.of(2026, 11, 1))
            first.onEndChanged(LocalDate.of(2026, 11, 30))

            val restored = viewModel(handle).state
            assertEquals(LocalDate.of(2026, 11, 1), restored.start)
            assertEquals(LocalDate.of(2026, 11, 30), restored.end)

            first.onStartChanged(null)
            assertNull(viewModel(handle).state.start)
        }
}
