package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/**
 * "Jump between exercises" (LOG-11) on the training screen: after a new set of a superset member is saved the state
 * names the next member, once per save and not again after the process is killed; updates, deletes and ticks never
 * jump; a record notice travels with the jump. Also the superset blocks of the "Exercises" panel and its moves.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelSupersetTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 2, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val curl = Exercise(id = 3, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 4, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val all = listOf(bench, row, curl, squat)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(all)
    private val supersets = FakeSupersetRepository(workouts)
    private val rebuild =
        RebuildPersonalRecordsUseCase(
            FakeRecordMarkRepository(workouts) { id -> all.firstOrNull { it.id == id }?.type },
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise,
        savedState: SavedStateHandle = SavedStateHandle(),
        recordNoticeOf: Exercise? = null,
    ): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = TrainingKey(exercise.id, today.toString(), recordNoticeExerciseId = recordNoticeOf?.id),
                savedState = savedState,
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, rebuild, FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, rebuild),
                deleteSet = DeleteSetUseCase(workouts, rebuild),
                reorderSets = ReorderSetsUseCase(workouts, rebuild),
                supersets = supersets,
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

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = today, weightKg = weightKg, reps = 5))

    private suspend fun group(
        vararg members: Exercise,
        jump: Boolean = true,
    ) = supersets.createSuperset(
        today,
        members.map { it.id },
        SupersetSettings("Trio", CategoryRules.palette[0], jump),
    )

    private fun TrainingViewModel.save(weight: Double) {
        onWeightChange(weight)
        onRepsChange(5.0)
        onSaveClick()
    }

    private fun TrainingViewModel.jump() = uiState.value.jump

    /** Bench, row and curl in a superset, then squat; every exercise has one set (records already set at 100 kg). */
    private suspend fun logTrio(jump: Boolean = true) {
        log(bench, 100.0)
        log(row, 100.0)
        log(curl, 100.0)
        log(squat, 100.0)
        group(bench, row, curl, jump = jump)
    }

    @Test
    fun `saving a new set names the next member, and the last one names the first`() =
        runTest {
            logTrio()
            val atBench = viewModel(bench)
            atBench.save(50.0)
            assertEquals(row.id, atBench.jump()?.exerciseId)
            assertFalse(atBench.jump()!!.carriesRecordNotice)

            atBench.onJumpDone()
            assertNull("once per save", atBench.jump())

            val atCurl = viewModel(curl)
            atCurl.save(50.0)
            assertEquals("round to the first again", bench.id, atCurl.jump()?.exerciseId)
        }

    @Test
    fun `a member without sets yet is jumped to, and a superset of two goes back and forth`() =
        runTest {
            log(bench, 100.0)
            log(row, 100.0)
            log(squat, 100.0)
            group(bench, row)
            val atRow = viewModel(row)
            atRow.save(50.0)
            assertEquals(bench.id, atRow.jump()?.exerciseId)
            val atBench = viewModel(bench)
            atBench.save(50.0)
            assertEquals(row.id, atBench.jump()?.exerciseId)
        }

    @Test
    fun `the jump happens once per save, and not again after the process is killed`() =
        runTest {
            logTrio()
            val savedState = SavedStateHandle()
            val first = viewModel(row, savedState)
            first.save(50.0)
            assertEquals(curl.id, first.jump()?.exerciseId)

            // Killed before the screen acted: the restored state still asks for that one jump.
            val restored = viewModel(row, savedState)
            assertEquals(curl.id, restored.jump()?.exerciseId)
            restored.onJumpDone()

            // Killed after it: nothing jumps again.
            val again = viewModel(row, savedState)
            assertNull(again.jump())
        }

    @Test
    fun `update, delete and tick never jump, nor a member of a superset with the option off, nor a free exercise`() =
        runTest {
            logTrio()
            settings.setMarkSetsComplete(true)
            val atBench = viewModel(bench)
            val set = workouts.allSets.first { it.exerciseId == bench.id }

            atBench.onSetClick(set.id)
            atBench.onWeightChange(90.0)
            atBench.onUpdateClick()
            assertNull("update", atBench.jump())
            atBench.onSetCompletedChange(set.id, true)
            assertNull("tick", atBench.jump())
            atBench.onSetClick(set.id)
            atBench.onDeleteClick()
            atBench.onDeleteConfirm()
            assertNull("delete", atBench.jump())

            val atSquat = viewModel(squat)
            atSquat.save(50.0)
            assertNull("not in a superset", atSquat.jump())
        }

    @Test
    fun `with the option off saving stays on the exercise`() =
        runTest {
            logTrio(jump = false)
            val atBench = viewModel(bench)
            atBench.save(50.0)
            assertNull(atBench.jump())
            assertEquals(2, atBench.uiState.value.sets.size)
        }

    @Test
    fun `a record set travels with the jump and its notice is shown on the next member once`() =
        runTest {
            logTrio()
            val atBench = viewModel(bench)
            atBench.save(120.0)
            val jump = atBench.jump()!!
            assertTrue(jump.carriesRecordNotice)
            assertFalse("the notice is not shown on the screen being left", atBench.uiState.value.recordNotice)

            val savedState = SavedStateHandle()
            val atRow = viewModel(row, savedState, recordNoticeOf = bench)
            assertTrue(atRow.uiState.value.recordNotice)
            assertEquals("Bench Press", atRow.uiState.value.recordNoticeExerciseName)
            atRow.onRecordNoticeShown()
            assertFalse(atRow.uiState.value.recordNotice)

            val restored = viewModel(row, savedState, recordNoticeOf = bench)
            assertFalse("not again after the process is killed", restored.uiState.value.recordNotice)
        }

    @Test
    fun `the exercises panel shows the superset and moves it as one block`() =
        runTest {
            logTrio()
            val atSquat = viewModel(squat)
            val listed = atSquat.uiState.value.dayExercises
            assertEquals(listOf(bench.id, row.id, curl.id, squat.id), listed.map { it.exerciseId })
            assertEquals(listOf("Trio", "Trio", "Trio", null), listed.map { it.superset?.name })

            atSquat.onExerciseMove(squat.id, -1)
            assertEquals(
                "past the whole superset",
                listOf(squat.id, bench.id, row.id, curl.id),
                atSquat.uiState.value.dayExercises
                    .map { it.exerciseId },
            )
            atSquat.onExerciseMove(curl.id, -1)
            assertEquals(
                "a member within it",
                listOf(squat.id, bench.id, curl.id, row.id),
                atSquat.uiState.value.dayExercises
                    .map { it.exerciseId },
            )
            atSquat.onSupersetMove(row.id, -1)
            assertEquals(
                listOf(bench.id, curl.id, row.id, squat.id),
                atSquat.uiState.value.dayExercises
                    .map { it.exerciseId },
            )
        }
}
