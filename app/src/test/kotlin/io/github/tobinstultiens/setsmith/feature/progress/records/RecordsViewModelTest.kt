package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.RecordsKey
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

/** The records screen's state over the fixture dataset, whose records were worked out by hand. */
@OptIn(ExperimentalCoroutinesApi::class)
class RecordsViewModelTest {
    private val settings = FakeSettingsRepository()
    private val exercises = FakeExerciseRepository(FixtureDataset.exercises, FixtureDataset.sets)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exerciseId: Long = FixtureDataset.benchPress.id,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): RecordsViewModel {
        val viewModel = RecordsViewModel(RecordsKey(exerciseId), savedState, settings, exercises)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun RecordsUiState.actualRows() = actual.map { Triple(it.reps, it.set.id, it.isFaded) }

    @Test
    fun `the actual records of the whole history, with the faded ones`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Bench press", state.exerciseName)
            assertEquals(
                FixtureDataset.benchActualRecords.map { Triple(it.reps, it.setId, it.isFaded) },
                state.actualRows(),
            )
        }

    @Test
    fun `the estimated records are derived from the best estimate and name its set`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(13L, state.estimated!!.source.id)
            assertEquals(
                FixtureDataset.benchEstimatedKg,
                state.estimated!!.byReps.map { UnitConverter.toDisplayWeight(it.weightKg, state.unitSystem) },
            )
        }

    @Test
    fun `the date range limits both views and the end date is included`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onStartChange(LocalDate.of(2026, 9, 1))
            viewModel.onEndChange(LocalDate.of(2026, 9, 21))

            val state = viewModel.uiState.value
            assertEquals(LocalDate.of(2026, 9, 1), state.start)
            assertEquals(LocalDate.of(2026, 9, 21), state.end)
            assertEquals(
                FixtureDataset.benchActualRecordsInSeptember.map { Triple(it.reps, it.setId, it.isFaded) },
                state.actualRows(),
            )
            // 85 x 4 on 09-21 is the best estimate of the range: 85 / 0.9166 = 92.73.
            assertEquals(12L, state.estimated!!.source.id)
            assertEquals(92.73, UnitConverter.toDisplayWeight(state.estimated!!.oneRepMaxKg, state.unitSystem), 0.0)

            viewModel.onEndChange(null)
            assertEquals(
                13L,
                viewModel.uiState.value.estimated!!
                    .source.id,
            )

            viewModel.onStartChange(null)
            assertNull(viewModel.uiState.value.start)
            assertEquals(FixtureDataset.benchActualRecords.size, viewModel.uiState.value.actual.size)
        }

    @Test
    fun `a range that starts after it ends, or holds no sets, shows nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onStartChange(LocalDate.of(2026, 10, 1))
            viewModel.onEndChange(LocalDate.of(2026, 9, 1))

            assertTrue(
                viewModel.uiState.value.actual
                    .isEmpty(),
            )
            assertNull(viewModel.uiState.value.estimated)
        }

    @Test
    fun `the range is kept in the saved state`() =
        runTest {
            val savedState = SavedStateHandle()
            viewModel(savedState = savedState).onStartChange(LocalDate.of(2026, 11, 1))

            val restored = viewModel(savedState = savedState)

            assertEquals(LocalDate.of(2026, 11, 1), restored.uiState.value.start)
            assertEquals(
                FixtureDataset.benchActualRecordsFromNovember.map { Triple(it.reps, it.setId, it.isFaded) },
                restored.uiState.value.actualRows(),
            )
        }

    @Test
    fun `the rep cap setting moves the best estimate`() =
        runTest {
            val viewModel = viewModel()

            settings.setRecordRepCap(3)

            assertEquals(3, viewModel.uiState.value.repCap)
            assertEquals(
                8L,
                viewModel.uiState.value.estimated!!
                    .source.id,
            )
        }

    @Test
    fun `an exercise in pounds is shown in pounds even in a metric app`() =
        runTest {
            settings.setUnitSystem(UnitSystem.METRIC)
            val state = viewModel(FixtureDataset.squat.id).uiState.value

            assertEquals(ExerciseWeightUnit.POUNDS, FixtureDataset.squat.weightUnit)
            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            assertEquals(
                FixtureDataset.squatActualRecords.map { it.shownWeight },
                state.actual.map { UnitConverter.toDisplayWeight(it.set.weightKg, state.unitSystem) },
            )
            assertEquals(
                FixtureDataset.squatEstimatedLb,
                state.estimated!!.byReps.map { UnitConverter.toDisplayWeight(it.weightKg, state.unitSystem) },
            )
        }

    @Test
    fun `an exercise without sets has no records`() =
        runTest {
            val state = viewModel(FixtureDataset.run.id).uiState.value

            assertTrue(state.actual.isEmpty())
            assertNull(state.estimated)
        }
}
