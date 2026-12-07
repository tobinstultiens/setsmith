package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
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

/** The training screen's notes action and panel, and the stepper's per-exercise increment (EXR-03). */
@OptIn(ExperimentalCoroutinesApi::class)
class TrainingNotesViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat =
        Exercise(
            id = 2,
            name = "Squat",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            notes = "Knees out",
            link = "https://example.com/squat",
        )

    // A metric app.
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        exercise: Exercise = bench,
        savedState: SavedStateHandle = SavedStateHandle(),
        exercises: FakeExerciseRepository = this@TrainingNotesViewModelTest.exercises,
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

    private suspend fun change(updated: Exercise) {
        exercises.updateExercise(ExerciseUpdate(updated, exercises.getExercise(updated.id)!!))
    }

    @Test
    fun `the action is highlighted when the exercise has notes or a link, and the panel opens only from it`() =
        runTest {
            val plain = viewModel(bench).uiState.value
            assertFalse(plain.hasNotesOrLink)
            assertNull(plain.notesPanel)

            // Every visit shows the highlighted action; the panel never opens on its own.
            repeat(2) {
                val state = viewModel(squat).uiState.value
                assertTrue(state.hasNotesOrLink)
                assertNull(state.notesPanel)
                assertEquals("Knees out", state.exerciseNotes)
                assertEquals("https://example.com/squat", state.exerciseLink)
            }

            // A link alone, or notes alone, counts too.
            change(bench.copy(link = "https://example.com/bench"))
            assertTrue(viewModel(bench).uiState.value.hasNotesOrLink)
            change(bench.copy(notes = "Arch"))
            assertTrue(viewModel(bench).uiState.value.hasNotesOrLink)

            val viewModel = viewModel(squat)
            viewModel.onNotesOpen()
            assertEquals(NotesPanelUi(), viewModel.uiState.value.notesPanel)
            viewModel.onNotesClose()
            assertNull(viewModel.uiState.value.notesPanel)
        }

    @Test
    fun `edit changes notes and link in place, a refused link stores nothing, and close drops an edit`() =
        runTest {
            val viewModel = viewModel(squat)
            viewModel.onNotesOpen()
            viewModel.onNotesEdit()
            assertEquals(
                NotesPanelUi(isEditing = true, notes = "Knees out", link = "https://example.com/squat"),
                viewModel.uiState.value.notesPanel,
            )

            viewModel.onNotesDraftChange("Knees out\nbrace")
            viewModel.onLinkDraftChange("www.example.com")
            val refused = viewModel.uiState.value.notesPanel!!
            assertEquals(LinkError.NOT_WEB, refused.linkError)
            assertFalse(refused.canSave)
            viewModel.onNotesSave()
            assertEquals(squat, exercises.getExercise(squat.id))
            assertTrue(
                viewModel.uiState.value.notesPanel!!
                    .isEditing,
            )

            viewModel.onLinkDraftChange(" https://example.com/squat-v2 ")
            viewModel.onNotesSave()
            val state = viewModel.uiState.value
            assertEquals(NotesPanelUi(), state.notesPanel)
            assertEquals("Knees out\nbrace", state.exerciseNotes)
            assertEquals("https://example.com/squat-v2", state.exerciseLink)
            assertEquals(
                squat.copy(notes = "Knees out\nbrace", link = "https://example.com/squat-v2"),
                exercises.getExercise(squat.id),
            )

            // Removing both: the action is no longer highlighted.
            viewModel.onNotesEdit()
            viewModel.onNotesDraftChange("")
            viewModel.onLinkDraftChange("")
            viewModel.onNotesSave()
            assertFalse(viewModel.uiState.value.hasNotesOrLink)

            // Closing while editing drops the edit.
            viewModel.onNotesEdit()
            viewModel.onNotesDraftChange("Not kept")
            viewModel.onNotesClose()
            assertEquals("", exercises.getExercise(squat.id)!!.notes)
            viewModel.onNotesOpen()
            assertEquals(NotesPanelUi(), viewModel.uiState.value.notesPanel)
        }

    @Test
    fun `the state says whether the stored link may be opened, by the domain rule`() =
        runTest {
            // As a restored backup could hold them: put into storage without the field's check.
            val stored =
                mapOf(
                    "javascript:alert(1)" to false,
                    "intent://scan/#Intent;scheme=zxing;end" to false,
                    "content://com.android.contacts/contacts" to false,
                    "file:///sdcard/Download/video.mp4" to false,
                    "HTTPS://Example.COM/Bench" to true,
                    "https://example.com/bench" to true,
                    "" to false,
                )
            for ((link, canOpen) in stored) {
                val state =
                    viewModel(bench, exercises = FakeExerciseRepository(listOf(bench.copy(link = link))))
                        .uiState.value
                assertEquals(link, link, state.exerciseLink)
                assertEquals(link, canOpen, state.canOpenExerciseLink)
            }

            // Corrected through "Edit": the same state now lets it be opened.
            val restored = FakeExerciseRepository(listOf(bench.copy(link = "file:///sdcard/Download/video.mp4")))
            val viewModel = viewModel(bench, exercises = restored)
            viewModel.onNotesOpen()
            viewModel.onNotesEdit()
            assertEquals(
                LinkError.NOT_WEB,
                viewModel.uiState.value.notesPanel!!
                    .linkError,
            )
            viewModel.onLinkDraftChange("https://example.com/bench")
            viewModel.onNotesSave()
            assertEquals("https://example.com/bench", restored.getExercise(bench.id)!!.link)
            assertEquals("https://example.com/bench", viewModel.uiState.value.exerciseLink)
            assertTrue(viewModel.uiState.value.canOpenExerciseLink)
        }

    @Test
    fun `an open panel with an edit in progress survives the app being restored`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(squat, savedState)
            first.onNotesOpen()
            first.onNotesEdit()
            first.onNotesDraftChange("Typed before the process died")
            first.onLinkDraftChange("ftp://x")
            val before = first.uiState.value.notesPanel

            val restored =
                viewModel(squat, SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))
            assertEquals(before, restored.uiState.value.notesPanel)
            assertEquals(
                LinkError.NOT_WEB,
                restored.uiState.value.notesPanel!!
                    .linkError,
            )
        }

    @Test
    fun `the stepper uses the exercise's own increment, in pounds for an lb exercise in a metric app`() =
        runTest {
            // Without one: the app's increment of the exercise's unit.
            assertEquals(2.5, viewModel(bench).uiState.value.weightIncrement, 0.0)
            change(bench.copy(weightUnit = ExerciseWeightUnit.POUNDS))
            assertEquals(5.0, viewModel(bench).uiState.value.weightIncrement, 0.0)

            // 2.5 lb, stored in kilograms, steps by 2.5 in the pound field.
            val viewModel = viewModel(bench)
            change(
                bench.copy(
                    weightUnit = ExerciseWeightUnit.POUNDS,
                    weightIncrementKg = UnitConverter.toStoredKilograms(2.5, UnitSystem.IMPERIAL),
                ),
            )
            val state = viewModel.uiState.value
            assertEquals(UnitSystem.IMPERIAL, state.unitSystem)
            assertEquals(2.5, state.weightIncrement, 1e-9)

            // A kilogram exercise with 1.25 kg.
            change(bench.copy(weightIncrementKg = 1.25))
            assertEquals(UnitSystem.METRIC, viewModel.uiState.value.unitSystem)
            assertEquals(1.25, viewModel.uiState.value.weightIncrement, 0.0)
        }
}
