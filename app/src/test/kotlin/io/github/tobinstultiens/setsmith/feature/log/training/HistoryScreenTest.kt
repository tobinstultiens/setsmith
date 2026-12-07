package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

// A tall screen so the lists are composed without scrolling.
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class HistoryScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.of(2026, 12, 2)
    private val earlier = LocalDate.of(2026, 11, 28)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val running = Exercise(id = 2, name = "Running", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val pounds = bench.copy(id = 3, name = "Pounds Press", weightUnit = ExerciseWeightUnit.POUNDS)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, running, pounds))
    private val navigated = mutableListOf<Any>()
    private val settings = FakeSettingsRepository()

    private fun setContent(exercise: Exercise = bench) {
        val key = TrainingKey(exercise.id, today.toString())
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
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = { navigated += it },
                    viewModel = viewModel,
                    historyViewModel = {
                        remember {
                            HistoryViewModel(
                                key = key,
                                savedState = SavedStateHandle(),
                                settings = settings,
                                history = FakeExerciseHistoryRepository(workouts),
                                exercises = exercises,
                                copySets =
                                    CopySetsUseCase(
                                        SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                    ),
                                currentDate = CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                            )
                        }
                    },
                )
            }
        }
    }

    private fun logBench() =
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8))
            workouts.addSet(
                WorkoutSet(exerciseId = 1, date = earlier, weightKg = 82.5, reps = 6, comment = "Felt easy"),
            )
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.minusDays(30), weightKg = 60.0, reps = 10))
        }

    /** The row of a set, found by what TalkBack reads: "1, 80 kg, 8 reps". */
    private fun row(description: String) = composeRule.onNodeWithContentDescription(description, substring = true)

    private fun pressBack() = composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

    private fun selectLabelAction(description: String) =
        row(description)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            ?.firstOrNull { it.label == "Select" }

    @Test
    fun `main flow - days with sets and a comment, totals, details, then copy two sets to the open day`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Saturday, November 28").assertIsDisplayed()
        composeRule.onNodeWithText("Monday, November 2").assertIsDisplayed()
        row("1, 80 kg, 8 reps").assertIsDisplayed()
        row("2, 82.5 kg, 6 reps, Felt easy").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertIsDisplayed()

        // The header opens all the totals: 80 x 8 + 82.5 x 6 = 1135.
        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("Volume: 1,135 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Reps: 14").assertIsDisplayed()
        composeRule.onNodeWithText("Sets: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Volume: 1,135 kg").assertDoesNotExist()

        // A set opens its details: 82.5 x 6 = 495.
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("Volume: 495 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Weight: 82.5 kg").assertIsDisplayed()
        composeRule.onNodeWithText("Edit set").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Volume: 495 kg").assertDoesNotExist()

        // There is no permanent "Select sets" row; pressing and holding a set starts the selection.
        composeRule.onNodeWithText("Select sets").assertDoesNotExist()
        composeRule.onNodeWithText("Copy").assertDoesNotExist()
        row("1, 80 kg, 8 reps").performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        row("1, 80 kg, 8 reps").assertIsSelected()
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertIsEnabled()
        composeRule.onNodeWithContentDescription("Copy 2 sets to Dec 2, 2026").performClick()

        // The Track tab shows the copies, without the comment.
        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertDoesNotExist()
        row("80 kg, 8 reps").assertIsDisplayed()
        row("82.5 kg, 6 reps").assertIsDisplayed()
        val copies = runBlocking { workouts.observeSetsOn(today, bench.id).first() }
        assertEquals(listOf(80.0, 82.5), copies.map { it.weightKg })
        assertEquals(listOf("", ""), copies.map { it.comment })
    }

    @Test
    fun `every day has a header with the weekday and date and its totals in one line`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()

        // 80 x 8 + 82.5 x 6 = 1135 kg; 60 x 10 = 600 kg.
        composeRule.onNodeWithText("2 sets · 1,135 kg").assertIsDisplayed()
        composeRule.onNodeWithText("1 set · 600 kg").assertIsDisplayed()
        // One heading per day, read with its totals and as a button.
        composeRule
            .onNode(
                SemanticsMatcher("heading with the date and totals") {
                    it.config.getOrNull(SemanticsProperties.Heading) != null &&
                        it.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull() ==
                        "Saturday, November 28, 2 sets · 1,135 kg"
                },
            ).assertIsDisplayed()
    }

    @Test
    fun `a day of an earlier year has the year in its header, a day of this year has none`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = LocalDate.of(2025, 11, 28), weightKg = 70.0, reps = 8))
        }
        setContent()

        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("Saturday, November 28").assertIsDisplayed()
        composeRule.onNodeWithText("Friday, November 28, 2025").assertIsDisplayed()
    }

    @Test
    fun `a set shows its columns and its comment under it, a set without a comment shows none`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()

        // Number, both values with their units and the comment in one row; the comment text is also drawn.
        row("1, 80 kg, 8 reps").assertIsDisplayed()
        row("2, 82.5 kg, 6 reps, Felt easy").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertIsDisplayed()
        assertEquals(1, composeRule.onAllNodesWithText("Felt easy").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Select sets").assertDoesNotExist()
    }

    @Test
    fun `pressing and holding a set selects it, a tap toggles, the count follows and Cancel ends the selection`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        row("1, 80 kg, 8 reps").performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertIsEnabled()
        // While selecting, a tap toggles instead of opening the details.
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Volume: 495 kg").assertDoesNotExist()
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        row("2, 82.5 kg, 6 reps").assertIsNotSelected()

        composeRule.onNodeWithContentDescription("Cancel selection").performClick()

        composeRule.onNodeWithText("1 selected").assertDoesNotExist()
        composeRule.onNodeWithText("Copy").assertDoesNotExist()
        row("1, 80 kg, 8 reps").assertIsNotSelected()
        assertEquals(emptyList<Any>(), runBlocking { workouts.observeSetsOn(today, bench.id).first() })
    }

    @Test
    fun `Back cancels the selection first and leaves the screen's tab alone`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()
        row("1, 80 kg, 8 reps").performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()

        pressBack()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("1 selected").assertDoesNotExist()
        row("1, 80 kg, 8 reps").assertIsNotSelected()
        composeRule.onNodeWithText("Saturday, November 28").assertIsDisplayed()
    }

    @Test
    fun `TalkBack gets a custom action Select on a set that starts the selection`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        val action = checkNotNull(selectLabelAction("1, 80 kg, 8 reps"))
        composeRule.runOnUiThread { action.action() }

        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        row("1, 80 kg, 8 reps").assertIsSelected()
    }

    @Test
    fun `a record set has a record mark of its own that opens the record history and does not select the set`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8))
            workouts.rebuildRecords()(1)
        }
        setContent()
        composeRule.onNodeWithText("History").performClick()

        row("1, 80 kg, 8 reps, Personal record").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Record history for 8 reps").performClick()

        composeRule.onNodeWithText("Record history: 8 reps").assertIsDisplayed()
        row("1, 80 kg, 8 reps").assertIsNotSelected()
        composeRule.onNodeWithText("Volume: 640 kg").assertDoesNotExist()
    }

    @Test
    fun `a set of the open day is edited in the Track tab`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 90.0, reps = 3)) }
        setContent()

        composeRule.onNodeWithText("History").performClick()
        row("1, 90 kg, 3 reps").performClick()
        composeRule.onNodeWithText("Edit set").performClick()

        composeRule.onNodeWithText("Update").assertIsDisplayed()
        composeRule.onNodeWithText("Delete").assertIsDisplayed()
        assertEquals(emptyList<Any>(), navigated)
    }

    @Test
    fun `a set of another day opens that day's training screen with the set selected`() {
        logBench()
        setContent()

        composeRule.onNodeWithText("History").performClick()
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("Edit set").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf<Any>(TrainingKey(1, earlier.toString(), selectedSetId = 2)), navigated)
    }

    @Test
    fun `a run shows speed and pace in its details and distance and time in its totals`() {
        runBlocking {
            workouts.addSet(
                WorkoutSet(
                    exerciseId = 2,
                    date = earlier,
                    distanceMetres = 5_000.0,
                    durationSeconds = 1_500,
                    distanceUnit = DistanceUnit.KILOMETRES,
                ),
            )
        }
        setContent(running)

        composeRule.onNodeWithText("History").performClick()
        // The header: the set count and the distance, then all totals in the dialog.
        composeRule.onNodeWithText("1 set · 5 km").assertIsDisplayed()
        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("Distance: 5 km").assertIsDisplayed()
        composeRule.onNodeWithText("Duration: 25:00").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()

        row("1, 5 km, 25:00").performClick()
        composeRule.onNodeWithText("Speed: 12 km/h").assertIsDisplayed()
        composeRule.onNodeWithText("Pace: 5:00 min/km").assertIsDisplayed()
    }

    @Test
    fun `an exercise without history shows the empty state`() {
        setContent()

        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("No history yet").assertIsDisplayed()
        composeRule.onNodeWithText("Sets you log for this exercise show up here.").assertIsDisplayed()
        composeRule.onNodeWithText("Select sets").assertDoesNotExist()
        composeRule.onNodeWithText("Copy").assertDoesNotExist()
    }

    @Test
    fun `an exercise set to pounds in a metric app shows rows, totals and details in pounds`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 3, date = earlier, weightKg = 80.0, reps = 8)) }
        setContent(pounds)

        composeRule.onNodeWithText("History").performClick()
        // 80 kg = 176.37 lb; volume 640 kg = 1410.96 lb.
        row("1, 176.37 lb, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithText("1 set · 1,410.96 lb").assertIsDisplayed()
        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("Volume: 1,410.96 lb").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        row("1, 176.37 lb, 8 reps").performClick()
        composeRule.onNodeWithText("Weight: 176.37 lb").assertIsDisplayed()
    }

    private fun trainingViewModel(
        key: TrainingKey,
        savedState: SavedStateHandle,
    ) = TrainingViewModel(
        key = key,
        savedState = savedState,
        settings = FakeSettingsRepository(),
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
        addDrop = AddDropUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
        markDone = MarkPlannedSetDoneUseCase(workouts, FakeSettingsRepository(), FakeSetAutomation()),
        finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
        history = FakeExerciseHistoryRepository(workouts),
    )

    private fun historyViewModel(
        key: TrainingKey,
        savedState: SavedStateHandle,
    ) = HistoryViewModel(
        key = key,
        savedState = savedState,
        settings = FakeSettingsRepository(),
        history = FakeExerciseHistoryRepository(workouts),
        exercises = exercises,
        copySets = CopySetsUseCase(SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation())),
        currentDate = CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
    )

    @Test
    fun `the selection and the open totals dialog survive the screen being recreated`() {
        logBench()
        val key = TrainingKey(bench.id, today.toString())
        val trainingState = SavedStateHandle()
        val historyState = SavedStateHandle()
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            SetsmithTheme {
                // New ViewModels on the same saved state, like the activity coming back after rotation.
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = remember { trainingViewModel(key, trainingState) },
                    historyViewModel = { remember { historyViewModel(key, historyState) } },
                )
            }
        }
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("Close").performClick()
        row("1, 80 kg, 8 reps").performTouchInput { longClick() }
        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("Saturday, November 28").performClick()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Volume: 1,135 kg").assertIsDisplayed()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Copy 2 sets to Dec 2, 2026").assertIsEnabled()
    }

    @Test
    fun `drops sit under their set with an arrow in the History tab and count with it once (EFF-03)`() {
        runBlocking {
            val first = workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8))
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 82.5, reps = 6))
            workouts.addDrop(first.id, WorkoutSet(exerciseId = 1, date = earlier, weightKg = 60.0, reps = 10))
            workouts.addDrop(first.id, WorkoutSet(exerciseId = 1, date = earlier, weightKg = 40.0, reps = 10))
        }
        setContent()
        composeRule.onNodeWithText("History").performClick()

        val set = row("1, 80 kg, 8 reps").getUnclippedBoundsInRoot()
        val firstDrop = composeRule.onNodeWithContentDescription("drop of set 1, 60 kg, 10 reps")
        val secondDrop = composeRule.onNodeWithContentDescription("drop of set 1, 40 kg, 10 reps")
        val next = row("2, 82.5 kg, 6 reps").getUnclippedBoundsInRoot()
        firstDrop.assertIsDisplayed()
        assertTrue(set.bottom <= firstDrop.getUnclippedBoundsInRoot().top)
        assertTrue(secondDrop.getUnclippedBoundsInRoot().bottom <= next.top)
        assertEquals(2, composeRule.onAllNodesWithText("↳", useUnmergedTree = true).fetchSemanticsNodes().size)
        // 80 x 8 + 60 x 10 + 40 x 10 + 82.5 x 6 = 2135 kg in two sets.
        composeRule.onNodeWithText("2 sets · 2,135 kg").assertIsDisplayed()

        // Pressing and holding a drop selects its set; the drops are shown selected with it.
        firstDrop.performTouchInput { longClick() }
        assertTrue(firstDrop.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true)
        assertTrue(row("1, 80 kg, 8 reps").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true)
    }

    @Test
    fun `a set with an effort shows @8 in the History tab and its day panel, and none with Track effort off`() {
        runBlocking {
            workouts.addSet(
                WorkoutSet(exerciseId = 1, date = earlier, weightKg = 80.0, reps = 8, effort = Effort.of(8)),
            )
            workouts.addSet(WorkoutSet(exerciseId = 1, date = earlier, weightKg = 82.5, reps = 6))
        }
        setContent()
        composeRule.onNodeWithText("History").performClick()

        row("1, 80 kg, 8 reps, effort 8").assertIsDisplayed()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("2, 82.5 kg, 6 reps").assertIsDisplayed()

        // The day panel opens above the same rows; the marks stay.
        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("View workout").assertIsDisplayed()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertIsDisplayed()

        runBlocking { settings.setTrackEffort(false) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("1, 80 kg, 8 reps").assertIsDisplayed()
    }

    @Test
    fun `a day header opens its totals with View workout, Edit sets and Copy sets of at least 48 dp`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("Saturday, November 28").performClick()

        composeRule.onNodeWithText("Volume: 1,135 kg").assertIsDisplayed()
        listOf("View workout", "Edit sets", "Copy sets").forEach { label ->
            composeRule.onNodeWithText(label).assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        }
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("View workout").assertDoesNotExist()
    }

    @Test
    fun `View workout opens Home on that day and Edit sets opens that day's training screen`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("View workout").performClick()
        composeRule.onNodeWithText("Edit sets").performClick()

        assertEquals(listOf<Any>(HomeKey(date = "2026-11-28"), TrainingKey(1, "2026-11-28")), navigated)
    }

    @Test
    fun `Copy sets copies the day to the open day without comments and shows the Track tab`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        composeRule.onNodeWithText("Saturday, November 28").performClick()
        composeRule.onNodeWithText("Copy sets").performClick()

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Felt easy").assertDoesNotExist()
        val copies = runBlocking { workouts.observeSetsOn(today, bench.id).first() }
        assertEquals(listOf(80.0, 82.5), copies.map { it.weightKg })
        assertEquals(listOf("", ""), copies.map { it.comment })
    }

    @Test
    fun `Copy in a set's details copies that one set next to Edit set`() {
        logBench()
        setContent()
        composeRule.onNodeWithText("History").performClick()

        row("2, 82.5 kg, 6 reps").performClick()
        composeRule.onNodeWithText("Edit set").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Copy").performClick()

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        val copies = runBlocking { workouts.observeSetsOn(today, bench.id).first() }
        assertEquals(listOf(82.5), copies.map { it.weightKg })
        assertEquals(listOf(""), copies.map { it.comment })
    }
}
