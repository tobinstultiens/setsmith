package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalArrow
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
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
    fun `a measurement starts without a goal, arrow or remaining difference`() =
        runTest {
            add(1, morning.minusDays(1), 82.0)
            add(1, morning, 81.0)

            val state = viewModel(1).uiState.value

            assertEquals(GoalSummary(), state.goal)
            assertEquals(GoalStatus(), state.status)
        }

    @Test
    fun `a decrease goal shows a green arrow for a drop and a red one for a rise`() =
        runTest {
            add(1, morning.minusDays(1), 82.0)
            val latest = add(1, morning, 81.0)
            val viewModel = viewModel(1)

            viewModel.setGoal(MeasurementGoalKind.DECREASE, 0.0)

            assertEquals(GoalSummary(MeasurementGoalKind.DECREASE), viewModel.uiState.value.goal)
            assertEquals(GoalArrow(ValueDirection.DOWN, towardsGoal = true), viewModel.uiState.value.status.arrow)

            repository.saveEntry(MeasurementEntry(latest, 1, morning, 83.0))
            assertEquals(GoalArrow(ValueDirection.UP, towardsGoal = false), viewModel.uiState.value.status.arrow)
        }

    @Test
    fun `a specific value is typed in pounds and stored in kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            add(1, morning, 90.718474)
            val viewModel = viewModel(1)

            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, 180.0)

            val stored =
                repository
                    .observeMeasurements()
                    .first()
                    .first { it.id == 1L }
                    .goal
            assertEquals(81.6466266, (stored as MeasurementGoal.SpecificValue).value, 1e-6)
            assertEquals(GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 180.0), viewModel.uiState.value.goal)
            assertEquals(GoalRemaining.ToGo(20.0, ValueDirection.DOWN), viewModel.uiState.value.status.remaining)
        }

    @Test
    fun `a specific value saved again after crossing it starts from where the user stands now`() =
        runTest {
            add(1, morning.minusDays(2), 76.0)
            val viewModel = viewModel(1)
            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, 80.0)
            add(1, morning, 83.0)
            assertEquals(GoalRemaining.Reached, viewModel.uiState.value.status.remaining)

            // The same value saved again is written again, with the latest entry (83 kg) as its start.
            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, 80.0)

            assertEquals(2, repository.goalWrites)
            assertEquals(GoalRemaining.ToGo(3.0, ValueDirection.DOWN), viewModel.uiState.value.status.remaining)
        }

    @Test
    fun `a goal set after the value crossed it shows what is left, not reached`() =
        runTest {
            add(1, morning.minusYears(2), 85.0)
            add(1, morning, 75.0)
            val viewModel = viewModel(1)

            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, 80.0)

            assertEquals(GoalRemaining.ToGo(5.0, ValueDirection.UP), viewModel.uiState.value.status.remaining)
        }

    @Test
    fun `an invalid value or an unchanged goal stores nothing, and no goal clears it`() =
        runTest {
            val viewModel = viewModel(1)

            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, 0.0)
            viewModel.setGoal(MeasurementGoalKind.SPECIFIC_VALUE, -5.0)
            viewModel.setGoal(MeasurementGoalKind.NONE, 0.0)
            assertEquals(0, repository.goalWrites)

            viewModel.setGoal(MeasurementGoalKind.INCREASE, 0.0)
            viewModel.setGoal(MeasurementGoalKind.INCREASE, 0.0)
            assertEquals(1, repository.goalWrites)

            viewModel.setGoal(MeasurementGoalKind.NONE, 0.0)
            assertEquals(GoalSummary(), viewModel.uiState.value.goal)
            assertEquals(2, repository.goalWrites)
        }

    @Test
    fun `a goal is set on this measurement only`() =
        runTest {
            viewModel(2).setGoal(MeasurementGoalKind.INCREASE, 0.0)

            val goals = repository.observeMeasurements().first().associate { it.id to it.goal }
            assertEquals(MeasurementGoal.Increase, goals[2])
            assertTrue(goals.filterKeys { it != 2L }.values.all { it == MeasurementGoal.None })
        }

    @Test
    fun `an unknown measurement shows nothing`() =
        runTest {
            val state = viewModel(99).uiState.value

            assertEquals(MeasurementHistoryUiState(isLoading = false), state)
        }

    @Test
    fun `every entry carries its change from the entry before it, the first none`() =
        runTest {
            val first = add(1, morning.minusDays(2), 82.0)
            val second = add(1, morning.minusDays(1), 81.0)
            val third = add(1, morning, 81.0)
            // Added last but dated between the first two.
            val between = add(1, morning.minusDays(2).plusHours(1), 83.0)
            repository.setGoal(1, MeasurementGoal.Decrease)

            val rows =
                viewModel(1)
                    .uiState.value.entries
                    .associateBy { it.id }

            assertEquals(null, rows.getValue(first).change)
            assertEquals(EntryChange(ValueDirection.UP, 1.0, GoalEffect.AWAY), rows.getValue(between).change)
            assertEquals(EntryChange(ValueDirection.DOWN, 2.0, GoalEffect.TOWARDS), rows.getValue(second).change)
            assertEquals(EntryChange(null, 0.0, GoalEffect.NEUTRAL), rows.getValue(third).change)
        }
}
