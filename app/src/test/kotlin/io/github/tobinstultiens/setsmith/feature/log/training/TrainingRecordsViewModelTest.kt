package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The personal record trophy and notice of the Track tab (PRG-02), with the fakes and real use cases. */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingRecordsViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(id = 2, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val pushUps = Exercise(id = 3, name = "Push-ups", categoryId = 1, type = ExerciseType.REPS)
    private val all = listOf(bench, plank, pushUps)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(all)
    private val rebuild =
        RebuildPersonalRecordsUseCase(
            FakeRecordMarkRepository(workouts) { id ->
                all
                    .firstOrNull {
                        it.id ==
                            id
                    }?.type
            },
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString()),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, rebuild, FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, rebuild),
                deleteSet = DeleteSetUseCase(workouts, rebuild),
                reorderSets = ReorderSetsUseCase(workouts, rebuild),
                supersets = FakeSupersetRepository(workouts),
                completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
                restTimerTools = restTimerTools(),
                addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
                markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
                finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
                history = FakeExerciseHistoryRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun TrainingViewModel.save(
        weight: Double,
        reps: Int,
    ) {
        onWeightChange(weight)
        onRepsChange(reps.toDouble())
        onSaveClick()
    }

    @Test
    fun `saving a record set shows the notice once and the set carries the trophy`() =
        runTest {
            val viewModel = viewModel()

            viewModel.save(80.0, 5)

            assertTrue(viewModel.uiState.value.recordNotice)
            assertTrue(
                viewModel.uiState.value.sets
                    .single()
                    .set.isPersonalRecord,
            )

            viewModel.onRecordNoticeShown()

            assertFalse(viewModel.uiState.value.recordNotice)
            assertTrue(
                viewModel.uiState.value.sets
                    .single()
                    .set.isPersonalRecord,
            )
        }

    @Test
    fun `a set that only ties the record gets neither trophy nor notice`() =
        runTest {
            val viewModel = viewModel()
            viewModel.save(80.0, 5)
            viewModel.onRecordNoticeShown()

            viewModel.onSaveClick()

            assertFalse(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `a heavier set takes the trophy from the old record and shows the notice again`() =
        runTest {
            val viewModel = viewModel()
            viewModel.save(80.0, 5)
            viewModel.onRecordNoticeShown()

            viewModel.save(85.0, 5)

            assertTrue(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(false, true),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `the notice is cleared once and a new view model of the same state does not show it again`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(savedState = savedState)
            first.save(80.0, 5)
            first.onRecordNoticeShown()

            val rotated = viewModel(savedState = savedState)

            assertFalse(rotated.uiState.value.recordNotice)
        }

    @Test
    fun `with the setting off there is no notice and no trophy shown but the mark is kept`() =
        runTest {
            settings.setTrackPersonalRecords(false)
            val viewModel = viewModel()

            viewModel.save(80.0, 5)

            assertFalse(viewModel.uiState.value.recordNotice)
            assertFalse(viewModel.uiState.value.showRecords)
            // The mark is stored all the same, so switching the setting on shows the trophy at once.
            assertTrue(
                viewModel.uiState.value.sets
                    .single()
                    .set.isPersonalRecord,
            )
            settings.setTrackPersonalRecords(true)
            assertTrue(viewModel.uiState.value.showRecords)
            assertFalse(viewModel.uiState.value.recordNotice)
        }

    @Test
    fun `updating a set to a record weight shows the notice`() =
        runTest {
            val viewModel = viewModel()
            viewModel.save(80.0, 5)
            viewModel.save(70.0, 5)
            viewModel.onRecordNoticeShown()

            viewModel.onSetClick(
                viewModel.uiState.value.sets[1]
                    .set.id,
            )
            viewModel.onWeightChange(90.0)
            viewModel.onUpdateClick()

            assertTrue(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(false, true),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `updating a record to a lower weight moves the trophy`() =
        runTest {
            val viewModel = viewModel()
            viewModel.save(80.0, 5)
            viewModel.save(90.0, 5)
            viewModel.onRecordNoticeShown()

            viewModel.onSetClick(
                viewModel.uiState.value.sets[1]
                    .set.id,
            )
            viewModel.onWeightChange(70.0)
            viewModel.onUpdateClick()

            assertFalse(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `deleting the record set moves the trophy to the next best set`() =
        runTest {
            val viewModel = viewModel()
            viewModel.save(80.0, 5)
            viewModel.save(90.0, 5)

            viewModel.onSetClick(
                viewModel.uiState.value.sets[1]
                    .set.id,
            )
            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            assertEquals(
                listOf(true),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `a time only exercise gets the trophy and the notice for its longest time`() =
        runTest {
            val viewModel = viewModel(plank)
            viewModel.onDurationChange(60)
            viewModel.onSaveClick()
            assertTrue(viewModel.uiState.value.recordNotice)
            viewModel.onRecordNoticeShown()

            viewModel.onDurationChange(45)
            viewModel.onSaveClick()
            assertFalse(viewModel.uiState.value.recordNotice)

            viewModel.onDurationChange(90)
            viewModel.onSaveClick()
            assertTrue(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(false, false, true),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }

    @Test
    fun `a reps only exercise gets the trophy for its most reps and a tie gets none`() =
        runTest {
            val viewModel = viewModel(pushUps)
            viewModel.onRepsChange(20.0)
            viewModel.onSaveClick()
            viewModel.onRecordNoticeShown()

            viewModel.onSaveClick()

            assertFalse(viewModel.uiState.value.recordNotice)
            assertEquals(
                listOf(true, false),
                viewModel.uiState.value.sets
                    .map { it.set.isPersonalRecord },
            )
        }
}
