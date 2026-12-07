package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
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
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.training.DAY_ADD_EXERCISE_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.DAY_ADD_TO_SUPERSET_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.DAY_HOME_TAG
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.openExerciseList
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The three actions under the training screen's exercise list (GAP-03) in the app's navigation, with the real home
 * and training screens on shared fakes and the exercise picker replaced by a stub that records its key: "Add exercise"
 * opens the picker for the day and the chosen exercise opens on top of the training screen, "Add to superset" starts
 * the superset flow of the home screen with the current exercise selected (also when it already is in a superset), and
 * "Home" shows the day on the home screen.
 */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseListActionsFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val today = LocalDate.of(2026, 12, 2)
    private val settings = FakeSettingsRepository()
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Strength", color = 0, position = 0)))
    private val squat = Exercise(id = 1, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val bench = Exercise(id = 2, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val all = listOf(squat, bench, row)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(all, sharedWorkouts = workouts)
    private val typeOf = { id: Long -> all.firstOrNull { it.id == id }?.type }
    private val supersets = FakeSupersetRepository(workouts, typeOf)
    private val transfers = FakeWorkoutTransferRepository(workouts, typeOf)
    private val pickerKeys = mutableListOf<AddExerciseKey>()

    private fun log(exercise: Exercise) =
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = today, weightKg = 60.0, reps = 5))
        }

    private fun trainingViewModel(
        key: TrainingKey,
        rebuild: RebuildPersonalRecordsUseCase,
    ) = TrainingViewModel(
        key = key,
        savedState = SavedStateHandle(),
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

    private fun setContent() {
        val rebuild = workouts.rebuildRecords()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate ->
                        // One home screen per request, as in the app: Home after "Go to day" is a new one.
                        val viewModel =
                            remember(key) {
                                HomeViewModel(
                                    SavedStateHandle(),
                                    CurrentDate(clock),
                                    settings,
                                    workouts,
                                    exercises,
                                    categories,
                                    replaceExerciseIn(workouts, exercises),
                                    deleteExercisesIn(workouts),
                                    workoutTransfersIn(workouts, exercises, transfers, supersets),
                                    key,
                                )
                            }
                        HomeRoute(onNavigate = onNavigate, key = key, viewModel = viewModel)
                    },
                    picker = { key, onChoose, _, _ ->
                        pickerKeys += key
                        Text("Picker for ${key.date}")
                        Button(onClick = { onChoose(TrainingKey(row.id, key.date)) }) { Text("Choose Row") }
                    },
                    training = { key, onBack, onNavigate ->
                        TrainingRoute(
                            key = key,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember(key) { trainingViewModel(key, rebuild) },
                        )
                    },
                )
            }
        }
    }

    private fun openTrainingOf(exercise: Exercise) {
        composeRule.onNodeWithText(exercise.name).performClick()
        composeRule.onNodeWithText("Track").assertIsDisplayed()
    }

    @Test
    fun `add exercise opens the picker for the day and the chosen exercise opens on top`() {
        log(squat)
        setContent()
        openTrainingOf(squat)
        composeRule.openExerciseList()

        composeRule.onNodeWithTag(DAY_ADD_EXERCISE_TAG).performClick()

        composeRule.onNodeWithText("Picker for 2026-12-02").assertIsDisplayed()
        assertEquals(listOf(AddExerciseKey("2026-12-02", ExerciseListMode.ADD_TO_DAY)), pickerKeys)
        composeRule.onNodeWithText("Choose Row").performClick()
        composeRule.onNodeWithText("Row").assertIsDisplayed()
        composeRule.onNodeWithText("Track").assertIsDisplayed()
    }

    @Test
    fun `add to superset opens home on the day with the current exercise selected and a second one groups them`() {
        log(squat)
        log(bench)
        setContent()
        openTrainingOf(squat)
        composeRule.openExerciseList()

        composeRule.onNodeWithTag(DAY_ADD_TO_SUPERSET_TAG).performClick()

        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Superset").performClick()
        composeRule.onNode(hasText("Create") and hasAnyAncestor(isDialog())).performClick()

        assertEquals(listOf(listOf(squat.id, bench.id)), workouts.allSupersets.map { it.exerciseIds })
    }

    @Test
    fun `add to superset of an exercise that is in a superset adds another exercise to it`() {
        log(squat)
        log(bench)
        log(row)
        runBlocking {
            supersets.createSuperset(
                today,
                listOf(squat.id, bench.id),
                SupersetSettings("Duo", CategoryRules.palette[4]),
            )
        }
        setContent()
        openTrainingOf(squat)
        composeRule.openExerciseList()

        composeRule.onNodeWithTag(DAY_ADD_TO_SUPERSET_TAG).performClick()
        composeRule.onNodeWithText("Row").performClick()
        composeRule.onNodeWithText("Add to superset").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(listOf(squat.id, bench.id, row.id)), workouts.allSupersets.map { it.exerciseIds })
    }

    @Test
    fun `home shows the day and Back from there does not return to the training screen`() {
        log(squat)
        setContent()
        openTrainingOf(squat)
        composeRule.openExerciseList()

        composeRule.onNodeWithTag(DAY_HOME_TAG).performClick()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Add exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Track").assertDoesNotExist()
    }
}
