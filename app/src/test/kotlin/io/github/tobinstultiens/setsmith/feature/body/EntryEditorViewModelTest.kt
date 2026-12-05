package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDateTime
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class EntryEditorViewModelTest {
    private val now = LocalDateTime.of(2026, 12, 2, 7, 30)
    private val clock = CurrentDateTime(fixedClock("2026-12-02T07:30:45Z"))
    private val repository = FakeMeasurementRepository()
    private val settings = FakeSettingsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: MeasurementEntryKey,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = EntryEditorViewModel(key, repository, settings, savedState, clock).also {
        it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
    }

    @Test
    fun `a new entry starts now, at the latest value, and is saved with its comment`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 82.0))
            val viewModel = viewModel(MeasurementEntryKey(1))
            val start = viewModel.uiState.value
            assertFalse(start.isLoading)
            assertTrue(start.isNew)
            assertEquals("Body Weight", start.measurementName)
            assertEquals(now, start.dateTime)
            assertEquals(82.0, start.value, 0.0)

            viewModel.onValueChange(81.4)
            viewModel.onCommentChange("  after a run ")
            viewModel.save()

            assertTrue(viewModel.uiState.value.isFinished)
            val latest = repository.observeEntries(1).first().first()
            assertEquals(MeasurementEntry(2, 1, now, 81.4, "after a run"), latest)
        }

    @Test
    fun `the first entry of a measurement starts at zero and cannot be saved until a value is given`() =
        runTest {
            val viewModel = viewModel(MeasurementEntryKey(2))
            assertEquals(0.0, viewModel.uiState.value.value, 0.0)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.save()
            assertFalse(viewModel.uiState.value.isFinished)
            assertTrue(repository.observeEntries(2).first().isEmpty())

            viewModel.onValueChange(18.5)
            assertTrue(viewModel.uiState.value.canSave)
        }

    @Test
    fun `clear empties the value and the comment and sets the time to now, and stores nothing`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 82.0))
            val viewModel = viewModel(MeasurementEntryKey(1))
            viewModel.onValueChange(81.4)
            viewModel.onCommentChange("after a run")
            viewModel.onDateChange(LocalDate.of(2026, 11, 28))

            viewModel.clear()

            val state = viewModel.uiState.value
            assertEquals(0.0, state.value, 0.0)
            assertEquals("", state.comment)
            assertEquals(now, state.dateTime)
            assertFalse(state.canSave)
            assertFalse(state.isFinished)
            assertEquals(1, repository.observeEntries(1).first().size)
        }

    @Test
    fun `date and time can be changed separately`() =
        runTest {
            val viewModel = viewModel(MeasurementEntryKey(1))
            viewModel.onValueChange(80.0)

            viewModel.onDateChange(LocalDate.of(2026, 11, 28))
            viewModel.onTimeChange(LocalTime.of(21, 5))
            viewModel.save()

            assertEquals(
                LocalDateTime.of(2026, 11, 28, 21, 5),
                repository
                    .observeEntries(1)
                    .first()
                    .single()
                    .dateTime,
            )
        }

    @Test
    fun `an existing entry is loaded, changed in place and can be deleted`() =
        runTest {
            val id =
                repository.saveEntry(
                    MeasurementEntry(measurementId = 1, dateTime = now.minusDays(3), value = 83.0, comment = "old"),
                )
            val edit = viewModel(MeasurementEntryKey(1, id))
            val loaded = edit.uiState.value
            assertFalse(loaded.isNew)
            assertEquals(83.0, loaded.value, 0.0)
            assertEquals(now.minusDays(3), loaded.dateTime)
            assertEquals("old", loaded.comment)

            edit.onValueChange(82.5)
            edit.save()
            assertEquals(MeasurementEntry(id, 1, now.minusDays(3), 82.5, "old"), repository.getEntry(id))
            assertEquals(1, repository.observeEntries(1).first().size)

            val delete = viewModel(MeasurementEntryKey(1, id))
            delete.delete()
            assertTrue(delete.uiState.value.isFinished)
            assertNull(repository.getEntry(id))
        }

    @Test
    fun `pounds are entered and shown in pounds and stored in kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 81.6466266))
            val viewModel = viewModel(MeasurementEntryKey(1))
            assertEquals(180.0, viewModel.uiState.value.value, 1e-6)

            viewModel.onValueChange(178.5)
            viewModel.save()

            assertEquals(
                80.9662380,
                repository
                    .observeEntries(1)
                    .first()
                    .first()
                    .value,
                1e-6,
            )
        }

    @Test
    fun `changing only the comment in pounds keeps the stored kilograms bit for bit`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val id =
                repository.saveEntry(
                    MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 82.4, comment = "old"),
                )
            val edit = viewModel(MeasurementEntryKey(1, id))
            assertEquals(181.6609, edit.uiState.value.value, 1e-4)

            // What the number field reports back on opening: the shown value rounded to two decimals.
            edit.onValueChange(181.66)
            edit.onCommentChange("new")
            edit.save()

            val saved = repository.getEntry(id)!!
            assertEquals("new", saved.comment)
            assertEquals(82.4.toRawBits(), saved.value.toRawBits())
        }

    @Test
    fun `changing the value in pounds by one step stores the converted value`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val id = repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now, value = 82.4))
            val edit = viewModel(MeasurementEntryKey(1, id))

            edit.onValueChange(181.67)
            edit.save()

            assertEquals(181.67 * 0.45359237, repository.getEntry(id)!!.value, 1e-9)
        }

    @Test
    fun `an entry deleted meanwhile closes the editor and is not written back`() =
        runTest {
            val missing = viewModel(MeasurementEntryKey(1, 99))
            assertTrue(missing.uiState.value.isFinished)

            val id = repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now, value = 82.0))
            val edit = viewModel(MeasurementEntryKey(1, id))
            repository.deleteEntry(id)
            edit.onValueChange(81.0)
            edit.save()

            assertTrue(edit.uiState.value.isFinished)
            assertTrue(repository.observeEntries(1).first().isEmpty())
        }

    @Test
    fun `the draft survives the process being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val before = viewModel(MeasurementEntryKey(1), savedState)
            before.onValueChange(79.9)
            before.onCommentChange("half typed")
            before.onTimeChange(LocalTime.of(6, 15))

            // A new ViewModel restored from the saved state keeps the draft instead of starting over.
            val restored =
                viewModel(
                    MeasurementEntryKey(1),
                    SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }),
                )

            assertEquals(79.9, restored.uiState.value.value, 0.0)
            assertEquals("half typed", restored.uiState.value.comment)
            assertEquals(LocalDateTime.of(2026, 12, 2, 6, 15), restored.uiState.value.dateTime)
        }

    @Test
    fun `saving twice stores the entry once`() =
        runTest {
            val viewModel = viewModel(MeasurementEntryKey(1))
            viewModel.onValueChange(80.0)

            viewModel.save()
            viewModel.save()

            assertEquals(1, repository.observeEntries(1).first().size)
        }

    @Test
    fun `a new entry shows the last value, how long ago it was and the difference while typing`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(3), value = 82.0))
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 81.0))
            repository.setGoal(1, MeasurementGoal.Decrease)
            val viewModel = viewModel(MeasurementEntryKey(1))

            // It starts at the last value, so the difference is none.
            val start = viewModel.uiState.value.context!!
            assertEquals(81.0, start.lastValue, 0.0)
            assertEquals(EntryAge.Yesterday, start.age)
            assertEquals(EntryChange(null, 0.0, GoalEffect.NEUTRAL), start.change)

            viewModel.onValueChange(79.5)
            assertEquals(
                EntryChange(ValueDirection.DOWN, 1.5, GoalEffect.TOWARDS),
                viewModel.uiState.value.context!!
                    .change,
            )
            viewModel.onValueChange(82.0)
            assertEquals(
                EntryChange(ValueDirection.UP, 1.0, GoalEffect.AWAY),
                viewModel.uiState.value.context!!
                    .change,
            )
        }

    @Test
    fun `an edited entry compares with the entry before it`() =
        runTest {
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(10), value = 82.0))
            val edited =
                repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(3), value = 81.0))
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 70.0))
            val viewModel = viewModel(MeasurementEntryKey(1, edited))

            val context = viewModel.uiState.value.context!!
            assertEquals(82.0, context.lastValue, 0.0)
            assertEquals(EntryAge.Days(10), context.age)
            assertEquals(EntryChange(ValueDirection.DOWN, 1.0, GoalEffect.NEUTRAL), context.change)

            // Moving the entry before the first one leaves nothing to compare with.
            viewModel.onDateChange(now.minusDays(20).toLocalDate())
            assertNull(viewModel.uiState.value.context)
        }

    @Test
    fun `the context is in pounds when the unit system is imperial`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            repository.saveEntry(MeasurementEntry(measurementId = 1, dateTime = now.minusDays(1), value = 80.0))
            val viewModel = viewModel(MeasurementEntryKey(1))

            assertEquals(
                176.37,
                viewModel.uiState.value.context!!
                    .lastValue,
                1e-9,
            )
            viewModel.onValueChange(175.0)
            assertEquals(
                1.37,
                viewModel.uiState.value.context!!
                    .change!!
                    .amount,
                1e-9,
            )
        }

    @Test
    fun `the first entry of a measurement has no context`() =
        runTest {
            assertNull(viewModel(MeasurementEntryKey(1)).uiState.value.context)
        }
}
