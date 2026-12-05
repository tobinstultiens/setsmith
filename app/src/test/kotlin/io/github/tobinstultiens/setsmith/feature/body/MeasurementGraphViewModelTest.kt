package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRemaining
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphRange
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoalKind
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** The state of a measurement's graph (BDY-02), over a fake repository and settings and a fixed today. */
@OptIn(ExperimentalCoroutinesApi::class)
class MeasurementGraphViewModelTest {
    private val today = LocalDate.of(2026, 12, 3)
    private val clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        MeasurementGraphViewModel(repository, settings, savedState, clock).also {
            it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        }

    private suspend fun add(
        daysAgo: Long,
        value: Double,
        hour: Int = 7,
        measurementId: Long = 1,
    ) = repository.saveEntry(
        MeasurementEntry(
            measurementId = measurementId,
            dateTime = LocalDateTime.of(today.minusDays(daysAgo), LocalTime.of(hour, 0)),
            value = value,
        ),
    )

    /** Body weight over ten weeks, two entries on one day, and one Body Fat entry that must not show. */
    private suspend fun addWeeks() {
        for (week in 0L..9L) add(daysAgo = week * 7, value = 80.0 + week)
        add(daysAgo = 0, value = 79.5, hour = 21)
        add(daysAgo = 1, value = 18.0, measurementId = 2)
    }

    @Test
    fun `all entries are drawn one point per day, the last of a day by time, in date order`() =
        runTest {
            addWeeks()

            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Body Weight", state.name)
            assertEquals(ShownUnit(MeasurementUnit.KILOGRAMS), state.unit)
            assertEquals(GraphRange.ALL, state.range)
            assertTrue(state.hasEntries)
            assertEquals(10, state.points.size)
            assertEquals(today.minusWeeks(9), state.points.first().date)
            assertEquals(today, state.points.last().date)
            assertEquals(79.5, state.points.last().value, 0.0)
        }

    @Test
    fun `a range keeps the entries of its dates, ending today, and survives a new ViewModel`() =
        runTest {
            addWeeks()
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)

            viewModel.onRangeChange(GraphRange.ONE_MONTH)

            val state = viewModel.uiState.value
            assertEquals(GraphRange.ONE_MONTH, state.range)
            assertEquals(DateSpan(today.minusMonths(1), today), state.span)
            assertEquals(listOf(28L, 21L, 14L, 7L, 0L).map { today.minusDays(it) }, state.points.map { it.date })
            assertEquals(GraphRange.ONE_MONTH, viewModel(savedState = savedState).uiState.value.range)
        }

    @Test
    fun `a custom range starts today to today and keeps its chosen dates`() =
        runTest {
            addWeeks()
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)

            viewModel.onRangeChange(GraphRange.CUSTOM)
            assertEquals(today, viewModel.uiState.value.customStart)
            assertEquals(today, viewModel.uiState.value.customEnd)
            assertEquals(
                listOf(today),
                viewModel.uiState.value.points
                    .map { it.date },
            )

            viewModel.onStartChange(today.minusWeeks(2))
            viewModel.onEndChange(today.minusWeeks(1))

            val restored = viewModel(savedState = savedState).uiState.value
            assertEquals(listOf(today.minusWeeks(2), today.minusWeeks(1)), restored.points.map { it.date })
        }

    @Test
    fun `an inverted custom range draws nothing and says so`() =
        runTest {
            addWeeks()
            val viewModel = viewModel()

            viewModel.onRangeChange(GraphRange.CUSTOM)
            viewModel.onStartChange(today)
            viewModel.onEndChange(today.minusWeeks(1))

            assertTrue(viewModel.uiState.value.isRangeInverted)
            assertTrue(
                viewModel.uiState.value.points
                    .isEmpty(),
            )
        }

    @Test
    fun `the options are the stored graph settings, so a change here changes them everywhere`() =
        runTest {
            val viewModel = viewModel()
            val changed = GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true)

            viewModel.onOptionsChange(changed)

            assertEquals(changed, settings.graphOptions.first())
            assertEquals(changed, viewModel.uiState.value.options)
        }

    @Test
    fun `body weight is drawn in pounds when the unit system is imperial`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            add(daysAgo = 0, value = 90.718474)

            val state = viewModel().uiState.value

            assertEquals(ShownUnit(MeasurementUnit.POUNDS), state.unit)
            assertEquals(200.0, state.points.single().value, 0.0)
        }

    @Test
    fun `a tapped point stays selected after the ViewModel is made again and clears on a new range`() =
        runTest {
            addWeeks()
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState = savedState)

            viewModel.onPointSelect(2)
            assertEquals(2, viewModel(savedState = savedState).uiState.value.selectedIndex)

            viewModel.onRangeChange(GraphRange.THREE_MONTHS)
            assertNull(viewModel.uiState.value.selectedIndex)
        }

    @Test
    fun `a specific-value goal gives the goal line and what is left to go`() =
        runTest {
            add(daysAgo = 7, value = 82.0)
            add(daysAgo = 0, value = 81.5)
            repository.setGoal(1, MeasurementGoal.SpecificValue(79.2))

            val state = viewModel().uiState.value

            assertEquals(GoalSummary(MeasurementGoalKind.SPECIFIC_VALUE, 79.2), state.goal)
            assertEquals(79.2, state.goalLine!!, 0.0)
            val remaining = state.status.remaining as GoalRemaining.ToGo
            assertEquals(2.3, remaining.amount, 1e-9)
            assertEquals(ValueDirection.DOWN, remaining.direction)
        }

    @Test
    fun `an increase or decrease goal draws no line`() =
        runTest {
            add(daysAgo = 0, value = 81.5)
            repository.setGoal(1, MeasurementGoal.Increase)

            assertNull(viewModel().uiState.value.goalLine)
        }

    @Test
    fun `a measurement without entries says there is nothing to draw`() =
        runTest {
            val empty = viewModel().uiState.value
            assertFalse(empty.hasEntries)
            assertEquals("Body Weight", empty.name)
        }

    @Test
    fun `the first shown measurement is drawn until another is chosen, and the dropdown offers the shown ones`() =
        runTest {
            addWeeks()
            val viewModel = viewModel()

            assertEquals(1L, viewModel.uiState.value.measurementId)
            assertEquals(
                listOf("Body Weight", "Body Fat"),
                viewModel.uiState.value.measurements
                    .map { it.name },
            )

            viewModel.onMeasurementChange(2)

            val state = viewModel.uiState.value
            assertEquals("Body Fat", state.name)
            assertEquals(ShownUnit(MeasurementUnit.PERCENT), state.unit)
            assertEquals(listOf(18.0), state.points.map { it.value })
        }

    @Test
    fun `the chosen measurement survives a new ViewModel and clears the tapped point`() =
        runTest {
            addWeeks()
            add(daysAgo = 3, value = 17.0, measurementId = 2)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onPointSelect(1)

            viewModel.onMeasurementChange(2)

            assertNull(viewModel.uiState.value.selectedIndex)
            assertEquals(2L, viewModel(savedState).uiState.value.measurementId)
        }

    @Test
    fun `a hidden measurement that is chosen stays in the dropdown, and an unknown choice falls back to the first`() =
        runTest {
            add(daysAgo = 0, value = 50.0, measurementId = 3)
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)

            viewModel.onMeasurementChange(3)
            assertEquals(
                listOf(1L, 2L, 3L),
                viewModel.uiState.value.measurements
                    .map { it.id },
            )

            viewModel.onMeasurementChange(99)
            assertEquals(1L, viewModel.uiState.value.measurementId)
            assertEquals(
                listOf(1L, 2L),
                viewModel.uiState.value.measurements
                    .map { it.id },
            )
        }

    @Test
    fun `with no measurement shown there is nothing to draw`() =
        runTest {
            repository.setMeasurementEnabled(1, false)
            repository.setMeasurementEnabled(2, false)

            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertNull(state.unit)
            assertNull(state.measurementId)
        }
}
