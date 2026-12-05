package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class ManageMeasurementsViewModelTest {
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() =
        ManageMeasurementsViewModel(repository, settings).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    @Test
    fun `reset deletes all entries of that measurement only and keeps it`() =
        runTest {
            val morning = LocalDateTime.of(2026, 12, 2, 7, 30)
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning, value = 81.0))
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning.minusDays(1), value = 81.5))
            val fat = repository.saveEntry(MeasurementEntry(measurementId = 2, dateTime = morning, value = 18.0))

            viewModel().reset(1)

            assertTrue(repository.observeEntries(1).first().isEmpty())
            assertEquals(listOf(fat), repository.observeEntries(2).first().map { it.id })
            assertEquals(11, repository.observeMeasurements().first().size)
        }

    @Test
    fun `lists every measurement with whether it is shown and where it can move`() =
        runTest {
            val rows = viewModel().uiState.value.measurements

            assertEquals(11, rows.size)
            assertEquals(listOf(true, true) + List(9) { false }, rows.map { it.isEnabled })
            assertEquals(ShownUnit(MeasurementUnit.CENTIMETRES), rows.single { it.name == "Calf" }.unit)
            assertFalse(rows.first().canMoveUp)
            assertTrue(rows.first().canMoveDown)
            assertTrue(rows.last().canMoveUp)
            assertFalse(rows.last().canMoveDown)
        }

    @Test
    fun `enabling and disabling keeps the entries`() =
        runTest {
            val viewModel = viewModel()
            repository.saveEntry(
                MeasurementEntry(measurementId = 2, dateTime = LocalDateTime.of(2026, 12, 2, 7, 0), value = 18.0),
            )

            viewModel.setEnabled(2, false)
            viewModel.setEnabled(3, true)

            assertEquals(
                listOf("Body Weight", "Neck"),
                repository.observeTrackedMeasurements().first().map { it.measurement.name },
            )
            assertEquals(1, repository.observeEntries(2).first().size)
            assertFalse(
                viewModel.uiState.value.measurements
                    .single { it.id == 2L }
                    .isEnabled,
            )
        }

    @Test
    fun `moves change the stored order and stop at the ends`() =
        runTest {
            val viewModel = viewModel()

            viewModel.move(3, -1)
            viewModel.move(3, -1)
            viewModel.move(3, -1)
            viewModel.move(11, 1)

            assertEquals(
                listOf(3L, 1L, 2L, 4L),
                viewModel.uiState.value.measurements
                    .take(4)
                    .map { it.id },
            )
            assertEquals(
                11L,
                viewModel.uiState.value.measurements
                    .last()
                    .id,
            )
            assertEquals(
                listOf("Neck", "Body Weight", "Body Fat"),
                repository
                    .observeMeasurements()
                    .first()
                    .take(3)
                    .map { it.name },
            )
        }

    @Test
    fun `a custom measurement is added at the end, and invalid input is ignored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.addMeasurement("  Resting pulse ", MeasurementUnit.CUSTOM, " bpm ")
            viewModel.addMeasurement("Lean mass", MeasurementUnit.POUNDS, "")
            viewModel.addMeasurement(" ", MeasurementUnit.KILOGRAMS, "")
            viewModel.addMeasurement("No unit text", MeasurementUnit.CUSTOM, "")

            val added = repository.observeMeasurements().first().drop(11)
            assertEquals(listOf("Resting pulse", "Lean mass"), added.map { it.name })
            assertEquals(listOf("bpm", ""), added.map { it.customUnit })
            assertEquals(listOf(MeasurementUnit.CUSTOM, MeasurementUnit.POUNDS), added.map { it.unit })
            assertTrue(added.all { it.isEnabled })
            assertEquals(
                ShownUnit(MeasurementUnit.CUSTOM, "bpm"),
                viewModel.uiState.value.measurements[11]
                    .unit,
            )
        }
}
