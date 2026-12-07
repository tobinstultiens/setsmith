package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CommentText
import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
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

@OptIn(ExperimentalCoroutinesApi::class)
class TrainingViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running))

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
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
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

    private suspend fun log(
        weightKg: Double,
        reps: Int,
        date: LocalDate = today,
    ) = workouts.addSet(WorkoutSet(exerciseId = bench.id, date = date, weightKg = weightKg, reps = reps))

    private fun TestScope.viewModelWithKey(key: TrainingKey): TrainingViewModel {
        val viewModel =
            TrainingViewModel(
                key = key,
                savedState = SavedStateHandle(),
                settings = settings,
                workouts = workouts,
                exercises = exercises,
                getInitialValues = GetInitialSetValuesUseCase(workouts),
                saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
                deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
                reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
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

    private suspend fun storedSets() = workouts.observeSetsOn(today, bench.id).first()

    @Test
    fun `with no history the fields start empty`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals("Bench Press", state.exerciseName)
            assertEquals(0.0, state.weight, 0.0)
            assertEquals(0, state.reps)
            assertFalse(state.canSave)
            assertTrue(state.sets.isEmpty())
        }

    @Test
    fun `with no sets today the fields take the first set of the most recent earlier workout`() =
        runTest {
            log(50.0, 10, today.minusDays(9))
            log(80.0, 8, today.minusDays(3))
            log(90.0, 3, today.minusDays(3))

            val state = viewModel().uiState.value

            assertEquals(80.0, state.weight, 0.0)
            assertEquals(8, state.reps)
            assertTrue(state.canSave)
        }

    @Test
    fun `typing sets the fields and save adds a set that keeps the values`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onWeightChange(82.5)
            viewModel.onRepsChange(6.0)
            viewModel.onSaveClick()

            val state = viewModel.uiState.value
            assertEquals(listOf(1), state.sets.map { it.number })
            assertEquals(82.5, storedSets().single().weightKg, 0.0)
            assertEquals(6, storedSets().single().reps)
            assertEquals(82.5, state.weight, 0.0)
            assertEquals(6, state.reps)
        }

    @Test
    fun `saving twice with the same values gives two sets`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightChange(80.0)
            viewModel.onRepsChange(8.0)

            viewModel.onSaveClick()
            viewModel.onSaveClick()

            assertEquals(
                listOf(1, 2),
                viewModel.uiState.value.sets
                    .map { it.number },
            )
            assertEquals(listOf(80.0, 80.0), storedSets().map { it.weightKg })
        }

    @Test
    fun `an empty entry cannot be saved but zero weight with reps can`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onSaveClick()
            assertTrue(storedSets().isEmpty())
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onRepsChange(12.0)
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.onSaveClick()
            assertEquals(0.0, storedSets().single().weightKg, 0.0)
        }

    @Test
    fun `reps are whole numbers`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRepsChange(8.4)
            assertEquals(8, viewModel.uiState.value.reps)
            viewModel.onRepsChange(-3.0)
            assertEquals(0, viewModel.uiState.value.reps)
        }

    @Test
    fun `the increment follows the unit system`() =
        runTest {
            assertEquals(2.5, viewModel().uiState.value.weightIncrement, 0.0)

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(5.0, viewModel().uiState.value.weightIncrement, 0.0)

            settings.setWeightIncrement(UnitSystem.IMPERIAL, 10.0)
            assertEquals(10.0, viewModel().uiState.value.weightIncrement, 0.0)
        }

    @Test
    fun `selecting a set loads its values and tapping it again deselects it`() =
        runTest {
            val first = log(80.0, 8)
            log(85.0, 5)
            val viewModel = viewModel()

            viewModel.onSetClick(first.id)
            val selected = viewModel.uiState.value
            assertEquals(first.id, selected.selectedSetId)
            assertTrue(selected.isEditing)
            assertEquals(80.0, selected.weight, 0.0)
            assertEquals(8, selected.reps)

            viewModel.onSetClick(first.id)
            val deselected = viewModel.uiState.value
            assertNull(deselected.selectedSetId)
            assertFalse(deselected.isEditing)
        }

    @Test
    fun `update rewrites the selected set, keeps its number and deselects`() =
        runTest {
            val first = log(80.0, 8)
            log(85.0, 5)
            val viewModel = viewModel()
            viewModel.onSetClick(first.id)

            viewModel.onWeightChange(82.5)
            viewModel.onRepsChange(6.0)
            viewModel.onUpdateClick()

            val state = viewModel.uiState.value
            assertNull(state.selectedSetId)
            assertEquals(listOf(82.5, 85.0), storedSets().map { it.weightKg })
            assertEquals(listOf(6, 5), storedSets().map { it.reps })
            assertEquals(listOf(first.id), storedSets().take(1).map { it.id })
            assertEquals(2, state.sets.size)
        }

    @Test
    fun `delete asks first, then removes the selected set and keeps the fields`() =
        runTest {
            val first = log(80.0, 8)
            val second = log(85.0, 5)
            val viewModel = viewModel()
            viewModel.onSetClick(first.id)

            viewModel.onDeleteClick()
            assertTrue(viewModel.uiState.value.isConfirmingDelete)
            viewModel.onDeleteDismiss()
            assertFalse(viewModel.uiState.value.isConfirmingDelete)
            assertEquals(2, storedSets().size)

            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            val state = viewModel.uiState.value
            assertEquals(listOf(second.id), storedSets().map { it.id })
            assertEquals(listOf(second.id), state.sets.map { it.set.id })
            assertEquals(listOf(1), state.sets.map { it.number })
            assertNull(state.selectedSetId)
            assertFalse(state.isConfirmingDelete)
            assertEquals(80.0, state.weight, 0.0)
        }

    @Test
    fun `deleting the last set removes the exercise from the day`() =
        runTest {
            val only = log(80.0, 8)
            val viewModel = viewModel()
            viewModel.onSetClick(only.id)

            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            assertTrue(
                viewModel.uiState.value.sets
                    .isEmpty(),
            )
            assertTrue(workouts.observeSetsOn(today).first().isEmpty())
        }

    @Test
    fun `clear empties the fields`() =
        runTest {
            log(80.0, 8, today.minusDays(1))
            val viewModel = viewModel()
            assertEquals(80.0, viewModel.uiState.value.weight, 0.0)

            viewModel.onClearClick()

            val state = viewModel.uiState.value
            assertEquals(0.0, state.weight, 0.0)
            assertEquals(0, state.reps)
            assertFalse(state.canSave)
        }

    @Test
    fun `imperial shows pounds and a weight typed in pounds comes back as the same number`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel()

            for (pounds in listOf(225.0, 132.5, 2.5)) {
                viewModel.onWeightChange(pounds)
                viewModel.onRepsChange(5.0)
                viewModel.onSaveClick()
            }

            // Reload the way a new screen would: select each stored set and read the weight the field shows.
            val shown =
                storedSets().map { set ->
                    val reloaded = viewModel()
                    reloaded.onSetClick(set.id)
                    reloaded.uiState.value.weight
                }
            assertEquals(listOf(225.0, 132.5, 2.5), shown)
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.unitSystem)
        }

    @Test
    fun `updating only the reps of a set shown in pounds does not move its stored kilograms`() =
        runTest {
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val set = log(102.058331, 8)
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)

            viewModel.onRepsChange(9.0)
            viewModel.onUpdateClick()

            assertEquals(102.058331, workouts.getSet(set.id)!!.weightKg, 0.0)
            assertEquals(9, workouts.getSet(set.id)!!.reps)
        }

    @Test
    fun `typed values and the selected set survive the screen being recreated`() =
        runTest {
            val first = log(80.0, 8)
            val savedState = SavedStateHandle()
            val before = viewModel(savedState = savedState)
            before.onSetClick(first.id)
            before.onWeightChange(97.5)
            before.onRepsChange(3.0)

            val after = viewModel(savedState = savedState).uiState.value

            assertEquals(first.id, after.selectedSetId)
            assertEquals(97.5, after.weight, 0.0)
            assertEquals(3, after.reps)
        }

    @Test
    fun `the delete dialog and the selected set survive the screen being recreated`() =
        runTest {
            val first = log(80.0, 8)
            val savedState = SavedStateHandle()
            val before = viewModel(savedState = savedState)
            before.onSetClick(first.id)
            before.onDeleteClick()

            val after = viewModel(savedState = savedState).uiState.value

            assertTrue(after.isConfirmingDelete)
            assertEquals(first.id, after.selectedSetId)
        }

    @Test
    fun `opening a set comment shows its dialog with the stored comment and does not select the set`() =
        runTest {
            val set = log(80.0, 8)
            workouts.updateSetComment(set.id, "felt easy")
            val viewModel = viewModel()
            assertNull(viewModel.uiState.value.commentDialog)

            viewModel.onCommentClick(set.id)

            assertEquals(
                SetCommentDialogUi(set.id, "felt easy", canDelete = true),
                viewModel.uiState.value.commentDialog,
            )
            assertNull(viewModel.uiState.value.selectedSetId)
            assertFalse(viewModel.uiState.value.isEditing)
        }

    @Test
    fun `a set without a comment opens an empty dialog that cannot delete`() =
        runTest {
            val set = log(80.0, 8)
            val viewModel = viewModel()

            viewModel.onCommentClick(set.id)

            assertEquals(SetCommentDialogUi(set.id, "", canDelete = false), viewModel.uiState.value.commentDialog)
        }

    @Test
    fun `saving stores the trimmed comment, keeps line breaks and closes the dialog`() =
        runTest {
            val set = log(80.0, 8)
            val viewModel = viewModel()
            viewModel.onCommentClick(set.id)

            viewModel.onCommentSave("  felt easy\nleft shoulder sore \n")

            assertEquals("felt easy\nleft shoulder sore", workouts.getSet(set.id)?.comment)
            assertEquals(
                "felt easy\nleft shoulder sore",
                viewModel.uiState.value.sets
                    .single()
                    .set.comment,
            )
            assertNull(viewModel.uiState.value.commentDialog)
        }

    @Test
    fun `saving a blank text removes the comment instead of storing blank text`() =
        runTest {
            val set = log(80.0, 8)
            workouts.updateSetComment(set.id, "felt easy")
            val viewModel = viewModel()
            viewModel.onCommentClick(set.id)

            viewModel.onCommentSave("   \n ")

            assertEquals("", workouts.getSet(set.id)?.comment)
        }

    @Test
    fun `changing a comment replaces it, and delete removes it`() =
        runTest {
            val set = log(80.0, 8)
            val viewModel = viewModel()
            viewModel.onCommentClick(set.id)
            viewModel.onCommentSave("felt easy")
            viewModel.onCommentClick(set.id)
            viewModel.onCommentSave("felt heavy")
            assertEquals("felt heavy", workouts.getSet(set.id)?.comment)

            viewModel.onCommentClick(set.id)
            viewModel.onCommentDelete()

            assertEquals("", workouts.getSet(set.id)?.comment)
            assertNull(viewModel.uiState.value.commentDialog)
        }

    @Test
    fun `cancel leaves the stored comment as it was and forgets the draft`() =
        runTest {
            val set = log(80.0, 8)
            workouts.updateSetComment(set.id, "felt easy")
            val viewModel = viewModel()
            viewModel.onCommentClick(set.id)
            viewModel.onCommentChange("something else")

            viewModel.onCommentDismiss()

            assertEquals("felt easy", workouts.getSet(set.id)?.comment)
            assertNull(viewModel.uiState.value.commentDialog)
            viewModel.onCommentClick(set.id)
            assertEquals(
                "felt easy",
                viewModel.uiState.value.commentDialog
                    ?.text,
            )
        }

    @Test
    fun `typed comment text is limited to the maximum length`() =
        runTest {
            val set = log(80.0, 8)
            val viewModel = viewModel()
            viewModel.onCommentClick(set.id)

            viewModel.onCommentChange("a".repeat(CommentText.MAX_LENGTH + 20))

            assertEquals(
                CommentText.MAX_LENGTH,
                viewModel.uiState.value.commentDialog
                    ?.text
                    ?.length,
            )
        }

    @Test
    fun `updating a set's values keeps its comment, and deleting the set deletes it`() =
        runTest {
            val set = log(80.0, 8)
            workouts.updateSetComment(set.id, "felt easy")
            val viewModel = viewModel()
            viewModel.onSetClick(set.id)
            viewModel.onWeightChange(85.0)
            viewModel.onUpdateClick()

            assertEquals(85.0, workouts.getSet(set.id)?.weightKg ?: 0.0, 0.0)
            assertEquals("felt easy", workouts.getSet(set.id)?.comment)

            viewModel.onSetClick(set.id)
            viewModel.onDeleteClick()
            viewModel.onDeleteConfirm()

            assertNull(workouts.getSet(set.id))
            assertTrue(
                viewModel.uiState.value.sets
                    .isEmpty(),
            )
        }

    @Test
    fun `the comment dialog and the text typed in it survive the screen being recreated`() =
        runTest {
            val set = log(80.0, 8)
            workouts.updateSetComment(set.id, "felt easy")
            val savedState = SavedStateHandle()
            val before = viewModel(savedState = savedState)
            before.onCommentClick(set.id)
            before.onCommentChange("felt easy, but\nthe left shoulder")

            val after = viewModel(savedState = savedState).uiState.value

            assertEquals(
                SetCommentDialogUi(set.id, "felt easy, but\nthe left shoulder", canDelete = true),
                after.commentDialog,
            )
        }

    @Test
    fun `a restored dialog of a set that no longer exists is not shown`() =
        runTest {
            val set = log(80.0, 8)
            val savedState = SavedStateHandle()
            viewModel(savedState = savedState).onCommentClick(set.id)
            workouts.deleteSet(set.id)

            assertNull(viewModel(savedState = savedState).uiState.value.commentDialog)
        }

    @Test
    fun `an exercise of another type shows its own fields and name`() =
        runTest {
            val state = viewModel(running).uiState.value

            assertEquals(ExerciseType.DISTANCE_AND_TIME, state.exerciseType)
            assertEquals("Running", state.exerciseName)
        }

    private suspend fun logRun(
        metres: Double,
        unit: DistanceUnit,
        seconds: Long = 1500,
        date: LocalDate = today,
    ) = workouts.addSet(
        WorkoutSet(
            exerciseId = running.id,
            date = date,
            distanceMetres = metres,
            distanceUnit = unit,
            durationSeconds = seconds,
        ),
    )

    private suspend fun storedRuns() = workouts.observeSetsOn(today, running.id).first()

    @Test
    fun `a new distance exercise offers kilometres in metric and miles in imperial`() =
        runTest {
            assertEquals(DistanceUnit.KILOMETRES, viewModel(running).uiState.value.distanceUnit)

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(DistanceUnit.MILES, viewModel(running).uiState.value.distanceUnit)
        }

    @Test
    fun `a pre-filled distance is shown in the unit it was entered in`() =
        runTest {
            logRun(3.048, DistanceUnit.FEET, date = today.minusDays(5))
            logRun(5000.0, DistanceUnit.KILOMETRES, date = today.minusDays(2))
            logRun(1609.344, DistanceUnit.MILES, date = today.minusDays(2))

            val state = viewModel(running).uiState.value

            // The first set of that workout was 5 km, so it comes back as 5 km although a later set used miles.
            assertEquals(DistanceUnit.KILOMETRES, state.distanceUnit)
            assertEquals(5.0, state.distance, 0.0)
            assertEquals(1500L, state.durationSeconds)
        }

    @Test
    fun `saving an untouched pre-fill stores the same metres in the same unit`() =
        runTest {
            logRun(8046.7213, DistanceUnit.MILES, date = today.minusDays(1))
            val viewModel = viewModel(running)

            assertEquals(DistanceUnit.MILES, viewModel.uiState.value.distanceUnit)
            viewModel.onSaveClick()

            assertEquals(8046.7213, storedRuns().single().distanceMetres, 0.0)
            assertEquals(DistanceUnit.MILES, storedRuns().single().distanceUnit)
        }

    @Test
    fun `a distance typed in miles comes back as the same number after saving and reloading`() =
        runTest {
            val viewModel = viewModel(running)
            viewModel.onDistanceUnitChange(DistanceUnit.MILES)

            for (miles in listOf(3.1, 26.22, 0.01, 13.11, 100.0)) {
                viewModel.onDistanceChange(miles)
                viewModel.onDurationChange(1800)
                viewModel.onSaveClick()
            }

            val shown =
                storedRuns().map { set ->
                    val reloaded = viewModel(running)
                    reloaded.onSetClick(set.id)
                    reloaded.uiState.value.let { it.distance to it.distanceUnit }
                }
            assertEquals(listOf(3.1, 26.22, 0.01, 13.11, 100.0), shown.map { it.first })
            assertTrue(shown.all { it.second == DistanceUnit.MILES })
            assertEquals(DistanceUnit.MILES, storedRuns().first().distanceUnit)
        }

    @Test
    fun `updating only the time of a set leaves its stored metres bit for bit`() =
        runTest {
            val set = logRun(8046.7213, DistanceUnit.MILES)
            val viewModel = viewModel(running)
            viewModel.onSetClick(set.id)

            viewModel.onDurationChange(1700)
            viewModel.onUpdateClick()

            assertEquals(8046.7213, workouts.getSet(set.id)!!.distanceMetres, 0.0)
            assertEquals(1700L, workouts.getSet(set.id)!!.durationSeconds)
            assertEquals(DistanceUnit.MILES, workouts.getSet(set.id)!!.distanceUnit)
        }

    @Test
    fun `changing the unit keeps the number in the field and stores it in the new unit`() =
        runTest {
            val viewModel = viewModel(running)
            viewModel.onDistanceChange(5.0)
            assertEquals(5000.0, storedFieldMetres(viewModel), 0.0)

            viewModel.onDistanceUnitChange(DistanceUnit.MILES)
            viewModel.onDurationChange(1500)
            viewModel.onSaveClick()

            assertEquals(5.0, viewModel.uiState.value.distance, 0.0)
            assertEquals(8046.72, storedRuns().single().distanceMetres, 0.0)
            assertEquals(DistanceUnit.MILES, storedRuns().single().distanceUnit)
        }

    private fun storedFieldMetres(viewModel: TrainingViewModel): Double =
        DistanceConversion.toStoredMetres(viewModel.uiState.value.distance, viewModel.uiState.value.distanceUnit)

    @Test
    fun `a distance and time exercise saves with either field alone but not with both empty`() =
        runTest {
            val viewModel = viewModel(running)
            viewModel.onSaveClick()
            assertTrue(storedRuns().isEmpty())
            assertEquals(SetError.EMPTY, viewModel.uiState.value.saveError)

            viewModel.onDurationChange(600)
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.onSaveClick()

            assertEquals(0.0, storedRuns().single().distanceMetres, 0.0)
            assertEquals(600L, storedRuns().single().durationSeconds)
        }

    @Test
    fun `a time-only and a reps-only exercise keep the other fields at zero`() =
        runTest {
            val plank = Exercise(id = 3, name = "Plank", categoryId = 3, type = ExerciseType.TIME)
            val pullUps = Exercise(id = 4, name = "Pull-up", categoryId = 1, type = ExerciseType.REPS)
            exercises.addExercise(plank)
            exercises.addExercise(pullUps)

            val plankModel = viewModel(plank)
            plankModel.onDurationChange(90)
            plankModel.onSaveClick()
            val pullUpModel = viewModel(pullUps)
            pullUpModel.onRepsChange(12.0)
            pullUpModel.onSaveClick()

            val plankSet = workouts.observeSetsOn(today, plank.id).first().single()
            val pullUpSet = workouts.observeSetsOn(today, pullUps.id).first().single()
            assertEquals(90L, plankSet.durationSeconds)
            assertEquals(0, plankSet.reps)
            assertEquals(12, pullUpSet.reps)
            assertEquals(0L, pullUpSet.durationSeconds)
        }

    @Test
    fun `a key with a selected set opens the screen with that set selected and its values in the fields`() =
        runTest {
            log(50.0, 10)
            val chosen = log(90.0, 3)

            val state = viewModelWithKey(TrainingKey(bench.id, today.toString(), chosen.id)).uiState.value

            assertEquals(chosen.id, state.selectedSetId)
            assertEquals(90.0, state.weight, 0.0)
            assertEquals(3, state.reps)
            assertTrue(state.isEditing)
        }

    @Test
    fun `a selected set that is not on the day of the key is ignored`() =
        runTest {
            val other = log(90.0, 3, today.minusDays(1))

            val state = viewModelWithKey(TrainingKey(bench.id, today.toString(), other.id)).uiState.value

            assertNull(state.selectedSetId)
        }

    @Test
    fun `editing a set from the history selects it and tapping it again in the history keeps it selected`() =
        runTest {
            val first = log(50.0, 10)
            log(60.0, 8)
            val viewModel = viewModel()

            viewModel.onEditSet(first.id)
            viewModel.onEditSet(first.id)

            assertEquals(first.id, viewModel.uiState.value.selectedSetId)
            assertEquals(50.0, viewModel.uiState.value.weight, 0.0)
        }
}
