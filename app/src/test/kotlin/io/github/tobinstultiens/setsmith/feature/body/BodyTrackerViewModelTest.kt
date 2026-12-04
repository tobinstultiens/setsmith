package io.github.tobinstultiens.setsmith.feature.body

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalArrow
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class BodyTrackerViewModelTest {
    private val morning = LocalDateTime.of(2026, 12, 2, 7, 30)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() =
        BodyTrackerViewModel(repository, settings).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    @Test
    fun `lists the enabled measurements in order with their latest value`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning.minusDays(1), value = 82.0))
            repository.saveEntry(
                MeasurementEntry(measurementId = 1, dateTime = morning, value = 81.5, comment = "fasted"),
            )

            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(listOf("Body Weight", "Body Fat"), state.measurements.map { it.name })
            val weight = state.measurements.first()
            assertEquals(ShownUnit(MeasurementUnit.KILOGRAMS), weight.unit)
            assertEquals(EntryRow(2, 81.5, morning, "fasted"), weight.latest)
            assertEquals(ShownUnit(MeasurementUnit.PERCENT), state.measurements[1].unit)
            assertNull(state.measurements[1].latest)
        }

    @Test
    fun `shows weights in pounds and lengths in inches when the unit system is imperial`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            repository.setMeasurementEnabled(8, true)
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning, value = 100.0))
            repository.saveEntry(MeasurementEntry(measurementId = 8, dateTime = morning, value = 81.28))

            val rows =
                viewModel()
                    .uiState.value.measurements
                    .associateBy { it.name }

            assertEquals(ShownUnit(MeasurementUnit.POUNDS), rows.getValue("Body Weight").unit)
            assertEquals(220.462, rows.getValue("Body Weight").latest!!.value, 0.001)
            assertEquals(ShownUnit(MeasurementUnit.INCHES), rows.getValue("Waist").unit)
            assertEquals(32.0, rows.getValue("Waist").latest!!.value, 1e-9)
        }

    @Test
    fun `follows changes to the measurements and the unit system`() =
        runTest {
            val viewModel = viewModel()

            repository.setMeasurementEnabled(2, false)
            val custom = repository.addMeasurement("Resting pulse", MeasurementUnit.CUSTOM, "bpm")
            assertEquals(
                listOf("Body Weight", "Resting pulse"),
                viewModel.uiState.value.measurements
                    .map { it.name },
            )
            assertEquals(
                ShownUnit(MeasurementUnit.CUSTOM, "bpm"),
                viewModel.uiState.value.measurements[1]
                    .unit,
            )

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(
                ShownUnit(MeasurementUnit.POUNDS),
                viewModel.uiState.value.measurements[0]
                    .unit,
            )
            assertEquals(
                custom.id,
                repository
                    .observeMeasurements()
                    .first()
                    .last()
                    .id,
            )
        }

    @Test
    fun `each row shows the goal arrow of its latest entry against the one before`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning.minusDays(1), value = 82.0))
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning, value = 81.5))
            repository.saveEntry(MeasurementEntry(measurementId = 2, dateTime = morning.minusDays(1), value = 18.0))
            repository.saveEntry(MeasurementEntry(measurementId = 2, dateTime = morning, value = 17.5))
            repository.setGoal(1, MeasurementGoal.Decrease)
            repository.setGoal(2, MeasurementGoal.Increase)

            val (weight, fat) = viewModel().uiState.value.measurements

            assertEquals(GoalStatus(arrow = GoalArrow(ValueDirection.DOWN, towardsGoal = true)), weight.status)
            assertEquals(GoalStatus(arrow = GoalArrow(ValueDirection.DOWN, towardsGoal = false)), fat.status)
        }

    @Test
    fun `a specific value shows what is left next to the latest value, and no arrow`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning.minusDays(1), value = 82.0))
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = morning, value = 81.5))
            repository.setGoal(1, MeasurementGoal.SpecificValue(80.0))

            val weight =
                viewModel()
                    .uiState.value.measurements
                    .first()

            assertNull(weight.status.arrow)
            assertEquals(GoalRemaining.ToGo(1.5, ValueDirection.DOWN), weight.status.remaining)
        }
}
