package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorViewModel
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseViewModels
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The two modes of the exercise list (UI-02b) through the real shell: the drawer's "Exercises" manages (title
 * "Exercises", a tap opens the editor, nothing reaches a day); Home's add button still chooses an exercise for the
 * day and opens its training screen. The mode is part of the key, so it survives the activity being recreated.
 */
@RunWith(RobolectricTestRunner::class)
class ExerciseListModeFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val exercises = FakeExerciseRepository(listOf(bench), sharedWorkouts = workouts)
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())))
    private var trainingKey: TrainingKey? = null
    private val restoration = StateRestorationTester(composeRule)

    private val editors =
        object : ExerciseViewModels {
            @Composable
            override fun editor(key: ExerciseEditorKey) =
                remember {
                    ExerciseEditorViewModel(
                        key = key,
                        exercises = exercises,
                        orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                        settings = settings,
                        saveExercise =
                            SaveExerciseUseCase(
                                exercises,
                                categories,
                                settings,
                                FakeGoalRepository(exercises),
                            ),
                        saveCategory = SaveCategoryUseCase(categories),
                        savedState = SavedStateHandle(),
                    )
                }
        }

    private fun setContent() {
        restoration.setContent {
            val home =
                remember {
                    HomeViewModel(
                        SavedStateHandle(),
                        CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                        settings,
                        workouts,
                        exercises,
                        categories,
                        replaceExerciseIn(workouts, exercises),
                        deleteExercisesIn(workouts),
                        workoutTransfersIn(workouts),
                    )
                }
            val picker =
                remember {
                    ExercisePickerViewModel(
                        SavedStateHandle(),
                        ObserveCategoriesInOrderUseCase(categories, settings),
                        exercises,
                        settings,
                    )
                }
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    picker = { key, onChoose, onBack, onNavigate ->
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = onChoose,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            mode = key.mode,
                            viewModel = picker,
                        )
                    },
                    training = { key, onBack, _ ->
                        trainingKey = key
                        PlaceholderScreen("Training screen", onBack)
                    },
                    exercises = editors,
                )
            }
        }
    }

    @Test
    fun `from the drawer the list is titled Exercises and a tap opens the editor without adding to the day`() {
        setContent()
        composeRule.openFromDrawer("Exercises")

        composeRule.onNodeWithText("Choose exercise").assertDoesNotExist()
        composeRule
            .onNode(
                hasText("Exercises") and hasAnyAncestor(isHeading()),
                useUnmergedTree = true,
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.onNodeWithText("Training screen").assertDoesNotExist()
        assertEquals(null, trainingKey)
        assertTrue(workouts.allSets.isEmpty())
        // The editor of that exercise is open, with its name in the field.
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Edit exercise").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        assertTrue(workouts.allSets.isEmpty())
    }

    @Test
    fun `from the add button a tap opens the training screen of the exercise as before`() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()

        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.onNodeWithText("Training screen").assertIsDisplayed()
        assertEquals(TrainingKey(1, "2026-12-02"), trainingKey)
    }

    @Test
    fun `the manage mode survives the activity being recreated`() {
        setContent()
        composeRule.openFromDrawer("Exercises")

        restoration.emulateSavedInstanceStateRestore()

        composeRule
            .onNode(
                hasText("Exercises") and hasAnyAncestor(isHeading()),
                useUnmergedTree = true,
            ).assertIsDisplayed()
        composeRule.onNodeWithText("Choose exercise").assertDoesNotExist()
    }
}
