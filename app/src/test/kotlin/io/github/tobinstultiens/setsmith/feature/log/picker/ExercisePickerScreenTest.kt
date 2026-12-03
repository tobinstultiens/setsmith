package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExercisePickerScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt()),
                Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt()),
            ),
        )
    private val exercises =
        FakeExerciseRepository(
            listOf(
                Exercise(1, "Fly", 1, ExerciseType.WEIGHT_AND_REPS),
                Exercise(2, "Barbell Bench Press", 1, ExerciseType.WEIGHT_AND_REPS),
                Exercise(3, "Squat", 2, ExerciseType.WEIGHT_AND_REPS),
            ),
        )

    private val chosen = mutableListOf<NavKey>()

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                FakeSettingsRepository(),
                FakeWorkoutRepository(),
                exercises,
                categories,
                replaceExerciseIn(),
                deleteExercisesIn(),
                workoutTransfersIn(),
            )
        val pickerViewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, FakeSettingsRepository()),
                exercises,
                FakeSettingsRepository(),
            )
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    picker = { key, onChoose, onBack, onNavigate ->
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = {
                                chosen += it
                                onChoose(it)
                            },
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel = pickerViewModel,
                        )
                    },
                    // The real training screen needs Hilt; these tests only check that it is opened.
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                )
            }
        }
    }

    @Test
    fun `browse a category, choose an exercise and back from training returns to the home screen`() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()

        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNodeWithText("Legs").assertIsDisplayed()

        composeRule.onNodeWithText("Chest").performClick()
        // The category name is the title; exercises are listed alphabetically.
        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Fly").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertDoesNotExist()

        composeRule.onNodeWithText("Fly").performClick()
        assertEquals(listOf<NavKey>(TrainingKey(exerciseId = 1, date = "2026-12-02")), chosen)
        composeRule.onNodeWithText("Training").assertIsDisplayed()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Choose exercise").assertDoesNotExist()
    }

    @Test
    fun `back inside the picker steps up from a category to the category list before leaving`() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Legs").performClick()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `search finds partial words in any order across categories and opens training`() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()

        composeRule.onNodeWithText("Search exercises").performTextInput("pre bar")

        composeRule.onNodeWithText("Search results").assertIsDisplayed()
        composeRule.onNodeWithText("Barbell Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertDoesNotExist()

        composeRule.onNodeWithText("Barbell Bench Press").performClick()
        composeRule.onNodeWithText("Training").assertIsDisplayed()
    }

    @Test
    fun `a search without a match says so and back clears the search`() {
        setContent()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()

        composeRule.onNodeWithText("Search exercises").performTextInput("zzz")
        composeRule.onNodeWithText("No exercises found.").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
    }
}
