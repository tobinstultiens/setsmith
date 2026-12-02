package io.github.tobinstultiens.setsmith.feature.body

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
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
}
