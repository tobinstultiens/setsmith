package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class MeasurementHistoryViewModelTest {
    private val morning = LocalDateTime.of(2026, 12, 2, 7, 30)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(measurementId: Long) =
        MeasurementHistoryViewModel(measurementId, repository, settings).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    private suspend fun add(
        measurementId: Long,
        dateTime: LocalDateTime,
        value: Double,
    ) = repository.saveEntry(MeasurementEntry(measurementId = measurementId, dateTime = dateTime, value = value))

    @Test
    fun `history lists only this measurement's entries, newest first`() =
        runTest {
            val old = add(1, morning.minusDays(7), 82.0)
            val newest = add(1, morning, 81.0)
            val middle = add(1, morning.minusDays(1), 81.5)
            add(2, morning.plusDays(1), 18.0)

            val state = viewModel(1).uiState.value

            assertEquals("Body Weight", state.name)
            assertEquals(ShownUnit(MeasurementUnit.KILOGRAMS), state.unit)
            assertEquals(listOf(newest, middle, old), state.entries.map { it.id })
        }

    @Test
    fun `values are shown in the unit system's unit`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            add(1, morning, 90.718474)

            val state = viewModel(1).uiState.value

            assertEquals(ShownUnit(MeasurementUnit.POUNDS), state.unit)
            assertEquals(200.0, state.entries.single().value, 1e-6)
        }

    @Test
    fun `reset deletes all entries of this measurement only and keeps it`() =
        runTest {
            add(1, morning, 81.0)
            add(1, morning.minusDays(1), 81.5)
            val fat = add(2, morning, 18.0)
            val viewModel = viewModel(1)

            viewModel.reset()

            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
            assertEquals("Body Weight", viewModel.uiState.value.name)
            assertEquals(listOf(fat), repository.observeEntries(2).first().map { it.id })
            assertEquals(11, repository.observeMeasurements().first().size)
        }

    @Test
    fun `an unknown measurement shows nothing`() =
        runTest {
            val state = viewModel(99).uiState.value

            assertEquals(MeasurementHistoryUiState(isLoading = false), state)
        }
}
