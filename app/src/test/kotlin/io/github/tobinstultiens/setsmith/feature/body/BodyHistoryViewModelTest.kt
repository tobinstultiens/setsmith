package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class BodyHistoryViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val repository = FakeMeasurementRepository()
    private val history = FakeMeasurementHistoryRepository(repository)
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        BodyHistoryViewModel(repository, history, settings, savedState).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    private suspend fun add(
        measurementId: Long,
        dateTime: LocalDateTime,
        value: Double,
    ) = repository.saveEntry(MeasurementEntry(measurementId = measurementId, dateTime = dateTime, value = value))

    @Test
    fun `entries are grouped by date, newest date first, in the measurements' order within a date`() =
        runTest {
            add(2, today.minusDays(7).atTime(7, 5), 20.0)
            add(1, today.minusDays(7).atTime(7, 0), 82.0)
            add(2, today.atTime(7, 5), 19.5)
            add(1, today.atTime(7, 0), 81.0)

            val state = viewModel().uiState.value

            assertEquals(listOf(today, today.minusDays(7)), state.days.map { it.date })
            assertEquals(listOf("Body Weight", "Body Fat"), state.days[0].rows.map { it.name })
            assertEquals(listOf("Body Weight", "Body Fat"), state.days[1].rows.map { it.name })
            assertFalse(state.hasMore)
        }

    @Test
    fun `every row has its change from that measurement's previous entry, coloured by its goal`() =
        runTest {
            add(1, today.minusDays(7).atTime(7, 0), 82.0)
            add(2, today.minusDays(1).atTime(7, 0), 20.0)
            add(1, today.atTime(7, 0), 81.0)
            add(2, today.atTime(7, 0), 20.0)
            repository.setGoal(1, MeasurementGoal.Increase)

            val days = viewModel().uiState.value.days

            assertEquals(EntryChange(ValueDirection.DOWN, 1.0, GoalEffect.AWAY), days.first().rows[0].change)
            assertEquals(EntryChange(null, 0.0, GoalEffect.NEUTRAL), days.first().rows[1].change)
            assertNull(
                days
                    .last()
                    .rows
                    .first()
                    .change,
            )
        }

    @Test
    fun `values and changes are shown in pounds when the unit system is imperial`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            add(1, today.minusDays(1).atTime(7, 0), 80.0)
            add(1, today.atTime(7, 0), 81.0)

            val row =
                viewModel()
                    .uiState.value.days
                    .first()
                    .rows
                    .single()

            assertEquals(178.57, row.value, 0.01)
            assertEquals(2.2, row.change!!.amount, 1e-9)
        }

    @Test
    fun `the filter narrows the list to one measurement and is kept in the saved state`() =
        runTest {
            add(1, today.atTime(7, 0), 81.0)
            add(2, today.atTime(7, 0), 20.0)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)

            viewModel.onMeasurementChange(2)

            assertEquals(2L, viewModel.uiState.value.selectedMeasurementId)
            assertEquals(
                listOf("Body Fat"),
                viewModel.uiState.value.days
                    .single()
                    .rows
                    .map { it.name },
            )

            // A new ViewModel with the same saved state (rotation, process death) has the same filter.
            assertEquals(2L, viewModel(savedState = savedState).uiState.value.selectedMeasurementId)

            viewModel.onMeasurementChange(null)
            assertEquals(
                2,
                viewModel.uiState.value.days
                    .single()
                    .rows.size,
            )
        }

    @Test
    fun `showing a date limits the list to that date and all measurements until all dates are asked for`() =
        runTest {
            add(1, today.minusDays(1).atTime(7, 0), 82.0)
            add(1, today.atTime(7, 0), 81.0)
            add(2, today.atTime(7, 0), 20.0)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onMeasurementChange(2)
            viewModel.onShowDate(today)

            assertEquals(today, viewModel.uiState.value.date)
            assertNull(viewModel.uiState.value.selectedMeasurementId)
            assertEquals(
                listOf(today),
                viewModel.uiState.value.days
                    .map { it.date },
            )

            viewModel.onShowAllDates()
            assertNull(viewModel.uiState.value.date)
            assertEquals(2, viewModel.uiState.value.days.size)
            // The choice survives the ViewModel (rotation, the app being killed).
            assertNull(viewModel(savedState).uiState.value.date)
        }

    @Test
    fun `a disabled measurement with entries is listed and offered by the filter`() =
        runTest {
            repository.setMeasurementEnabled(1, false)
            add(1, today.atTime(7, 0), 81.0)

            val state = viewModel().uiState.value

            assertEquals(
                listOf("Body Weight"),
                state.days
                    .single()
                    .rows
                    .map { it.name },
            )
            assertEquals(
                listOf(HistoryFilterOption(1, "Body Weight", false), HistoryFilterOption(2, "Body Fat", true)),
                state.filters,
            )
        }

    @Test
    fun `a long history is loaded a page at a time`() =
        runTest {
            val total = BodyHistoryViewModel.PAGE_SIZE + 20
            for (day in 0 until total) add(1, today.minusDays(day.toLong()).atTime(7, 0), 80.0 + day)
            val viewModel = viewModel()

            assertEquals(BodyHistoryViewModel.PAGE_SIZE, viewModel.uiState.value.days.size)
            assertTrue(viewModel.uiState.value.hasMore)

            viewModel.onLoadMore()

            assertEquals(total, viewModel.uiState.value.days.size)
            assertFalse(viewModel.uiState.value.hasMore)
            // Asking again at the end changes nothing.
            viewModel.onLoadMore()
            assertEquals(total, viewModel.uiState.value.days.size)
            assertEquals(
                listOf(BodyHistoryViewModel.PAGE_SIZE, BodyHistoryViewModel.PAGE_SIZE * 2),
                history.requestedLimits.distinct(),
            )
        }
}
