package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The main flow of exercise management, through the app's navigation from the picker, on fakes. The screen is tall
 * so the editor's buttons are composed without scrolling.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 1)
    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Chest", color = 0, position = 0),
                Category(id = 2, name = "Legs", color = 0, position = 1),
            ),
        )
    private val squat = Exercise(id = 1, name = "Barbell Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val exercises =
        FakeExerciseRepository(
            initial = listOf(squat),
            initialSets =
                listOf(
                    WorkoutSet(id = 1, exerciseId = 1, date = day, order = 1, weightKg = 100.0, reps = 5),
                    WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, weightKg = 60.0, comment = "Deep"),
                ),
        )
    private val settings = FakeSettingsRepository(initialCategoryOrder = CategoryOrder.MANUAL)

    // A goal (PRG-07) the change to reps deletes.
    private val goals =
        FakeGoalRepository(exercises, listOf(Goal(id = 1, exerciseId = 1, type = GoalType.MAX_WEIGHT, target = 150.0)))
    private val orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings)

    private val fakeViewModels =
        object : ExerciseViewModels {
            @Composable
            override fun editor(key: ExerciseEditorKey) =
                viewModel(key = key.toString()) {
                    ExerciseEditorViewModel(
                        key,
                        exercises,
                        orderedCategories,
                        settings,
                        SaveExerciseUseCase(exercises, categories, settings, goals),
                        SaveCategoryUseCase(categories),
                        createSavedStateHandle(),
                    )
                }
        }

    private fun openPicker() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                settings,
                FakeWorkoutRepository(),
                exercises,
                categories,
                replaceExerciseIn(),
                deleteExercisesIn(),
                workoutTransfersIn(),
            )
        val picker = ExercisePickerViewModel(SavedStateHandle(), orderedCategories, exercises, settings)
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                    picker = { key, onChoose, onBack, onNavigate ->
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = onChoose,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel = picker,
                        )
                    },
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                    exercises = fakeViewModels,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
    }

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    /** Taps the "What you log" toggles in this order. */
    private fun log(vararg measures: String) = measures.forEach { composeRule.onNodeWithText(it).performClick() }

    private fun stored(name: String): Exercise? =
        runBlocking { exercises.observeExercises().first().firstOrNull { it.name == name } }

    /** Changes the squat to reps and saves: the question lists the field, sets, comments and goals that go. */
    private fun changeToRepsAndCheckTheQuestion() {
        // Weight off leaves reps only.
        log("Weight")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNodeWithText("Change the type to Reps?").assertIsDisplayed()
        composeRule
            .onNodeWithText("Weight will be removed from 2 logged sets.", substring = true)
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("1 set will have no value left and will be deleted.", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("1 set comment will be deleted with them.", substring = true).assertIsDisplayed()
        composeRule
            .onNodeWithText("1 goal of this exercise does not fit the new type and will be deleted.", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `create with save and new, refuse a taken name, edit, change the type and delete after confirming`() {
        openPicker()

        // New exercise: a taken name in other capitals is refused inline and cannot be saved.
        composeRule.onNodeWithContentDescription("New exercise").performClick()
        composeRule.onNodeWithText("New exercise").assertIsDisplayed()
        field("Name").performTextReplacement("barbell squat")
        composeRule.onNodeWithText("An exercise with this name already exists.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()

        // Save and new: the form stays open with the same category and type and an empty name.
        field("Name").performTextReplacement("Goblet Squat")
        composeRule.onNodeWithText("Legs").performClick()
        log("Reps")
        // Notes and the weight unit are behind "More options".
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        field("Notes").performTextReplacement("Heels raised")
        composeRule.onNodeWithText("lb").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Save and new").performClick()
        // The form is longer than the screen since EXR-03: the message is below the buttons.
        composeRule.onNodeWithText("Saved Goblet Squat.").performScrollTo().assertIsDisplayed()
        field("Name").assertTextEquals("Name", "")
        composeRule.onNodeWithText("Legs").performScrollTo().assertIsSelected()
        composeRule.onNodeWithText("Weight").performScrollTo().assertIsOn()
        assertEquals(
            Exercise(2, "Goblet Squat", 2, ExerciseType.WEIGHT, "Heels raised", ExerciseWeightUnit.POUNDS),
            stored("Goblet Squat"),
        )

        // A type the starter exercises lack, saved with Save: back to the picker.
        field("Name").performTextReplacement("Walking Lunge")
        log("Reps", "Distance")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        assertEquals(ExerciseType.REPS_AND_DISTANCE, stored("Walking Lunge")?.type)

        // Edit from the row's menu (press and hold): the row itself still chooses the exercise.
        composeRule.onNodeWithText("Legs").performClick()
        composeRule.onNodeWithText("Barbell Squat").performTouchInput { longClick() }
        composeRule.onNodeWithText("Edit exercise").performClick()
        field("Name").assertTextEquals("Name", "Barbell Squat")

        // Changing the type lists what goes, with the counts, and asks.
        changeToRepsAndCheckTheQuestion()
        composeRule.onNodeWithText("Change type").performClick()
        // Back on the picker's list of the category.
        composeRule.onNodeWithText("Barbell Squat").assertIsDisplayed()
        assertEquals(ExerciseType.REPS, stored("Barbell Squat")?.type)
        assertEquals(emptyList<Goal>(), goals.all)
        assertEquals(listOf(5), runBlocking { exercises.getLoggedSets(squat.id) }.map { it.reps })

        // Delete states how many logged sets go and asks.
        composeRule.onNodeWithText("Barbell Squat").performTouchInput { longClick() }
        composeRule.onNodeWithText("Edit exercise").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete Barbell Squat?").assertIsDisplayed()
        composeRule.onNodeWithText("1 logged set will be deleted with it", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("Delete").filterToOne(hasAnyAncestor(isDialog())).performClick()
        composeRule.onNodeWithText("Goblet Squat").assertIsDisplayed()
        composeRule.onNodeWithText("Barbell Squat").assertDoesNotExist()
        assertNull(stored("Barbell Squat"))
        assertEquals(emptyList<WorkoutSet>(), runBlocking { exercises.getLoggedSets(squat.id) })
    }
}
