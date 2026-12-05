package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.navigation.openFromDrawer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val workouts = FakeWorkoutRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)),
        )
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())))

    private var pickerDate: String? = null

    private fun setContent() {
        val viewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                FakeSettingsRepository(),
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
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
                    home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = viewModel) },
                    picker = { key, onChoose, onBack, onNavigate ->
                        pickerDate = key.date
                        ExercisePickerRoute(
                            date = key.date,
                            onExerciseChosen = onChoose,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel = pickerViewModel,
                        )
                    },
                    // The real training screen needs Hilt; these tests only check that it is opened.
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                    calendar = { _, _, _, _, onBack -> PlaceholderScreen("Calendar", onBack) },
                    // The real analysis screen needs Hilt too; the menu test only checks that it is opened.
                    analysis = { onBack -> PlaceholderScreen("Analysis", onBack) },
                )
            }
        }
    }

    @Test
    fun `an empty day offers to start a workout, which opens the exercise picker`() {
        setContent()

        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()
        composeRule.onNodeWithText("Start new workout").performClick()

        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
    }

    @Test
    fun `logged sets are listed, update live, and tapping an exercise opens its training placeholder`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 80.0, reps = 8)) }
        setContent()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithText("Start new workout").assertDoesNotExist()

        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 82.5, reps = 6)) }
        composeRule.onNodeWithContentDescription("82.5 kg, 6 reps").assertIsDisplayed()

        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("Training").assertIsDisplayed()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps").performClick()
        composeRule.onNodeWithText("Training").assertIsDisplayed()
    }

    @Test
    fun `the drawer opens a placeholder and back returns to the home screen`() {
        setContent()
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        composeRule.openFromDrawer("Analysis")

        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
        composeRule.onNodeWithText("Today").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `calendar opens a placeholder and the add exercise action opens the picker`() {
        setContent()

        composeRule.onNodeWithContentDescription("Calendar").performClick()
        composeRule.onNodeWithText("Coming soon.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
    }

    @Test
    fun `settings are in the drawer, the overflow menu has no areas and no theme entry of its own`() {
        setContent()

        composeRule.onNodeWithContentDescription("More options").performClick()

        composeRule.onNodeWithText("Settings").assertIsNotDisplayed()
        composeRule.onNodeWithText("Theme: Follow system").assertDoesNotExist()
        composeRule.onNodeWithText("Comment workout").assertIsDisplayed()
    }

    @Test
    fun `arrows and swipes move between days and tapping the date returns to today`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = today.plusDays(1), weightKg = 90.0, reps = 5))
        }
        setContent()
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Next day").performClick()
        composeRule.onNodeWithText("Tomorrow").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("90 kg, 5 reps").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Previous day").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.onNodeWithText("Tomorrow").assertIsDisplayed()
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.onNodeWithText("Friday, December 4, 2026").assertIsDisplayed()

        composeRule.onRoot().performTouchInput { swipeRight() }
        composeRule.onNodeWithText("Tomorrow").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Next day").performClick()
        composeRule.onNodeWithText("Friday, December 4, 2026").assertIsDisplayed()
        composeRule.onNodeWithText("Friday, December 4, 2026").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `the picker is opened for the day the user navigated to`() {
        setContent()

        composeRule.onNodeWithContentDescription("Previous day").performClick()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        composeRule.onNodeWithContentDescription("Add exercise").performClick()

        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        assertEquals("2026-11-30", pickerDate)
    }

    @Test
    fun `top bar actions have content descriptions and touch targets of at least 48 dp`() {
        setContent()

        for (description in listOf("Calendar", "Add exercise", "More options", "Previous day", "Next day")) {
            composeRule
                .onNodeWithContentDescription(description)
                .assertContentDescriptionEquals(description)
                .assertHasClickAction()
            // Material keeps a 40 dp button visually and extends its touch area to 48 dp.
            val touch = composeRule.onNodeWithContentDescription(description).fetchSemanticsNode().touchBoundsInRoot
            val density = composeRule.density.density
            assertTrue("$description touch width", touch.width / density >= 48f - 0.5f)
            assertTrue("$description touch height", touch.height / density >= 48f - 0.5f)
        }
    }

    private fun commentField() = composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))

    private fun inDialog(text: String) = composeRule.onAllNodesWithText(text).filterToOne(hasAnyAncestor(isDialog()))

    private fun openCommentDialog() {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Comment workout").performClick()
    }

    @Test
    fun `comment the workout from the menu, see it on the day, change it and delete it`() {
        runBlocking { workouts.addSet(WorkoutSet(exerciseId = 1, date = today, weightKg = 80.0, reps = 8)) }
        setContent()
        composeRule.onNodeWithText("Short on time", substring = true).assertDoesNotExist()

        // Add: the dialog opens empty, without Delete.
        openCommentDialog()
        composeRule.onNodeWithText("Workout comment").assertIsDisplayed()
        composeRule.onAllNodesWithText("Delete").assertCountEquals(0)
        commentField().performTextInput("Short on time\nskipped accessories")
        inDialog("Save").performClick()

        composeRule.onNodeWithText("Workout comment").assertDoesNotExist()
        composeRule.onNodeWithText("Short on time\nskipped accessories").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("80 kg, 8 reps").assertIsDisplayed()
        assertEquals(
            "Short on time\nskipped accessories",
            runBlocking { workouts.observeWorkoutComment(today).first()?.text },
        )

        // The comment belongs to that day only.
        composeRule.onNodeWithContentDescription("Next day").performClick()
        composeRule.onNodeWithText("Short on time", substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Previous day").performClick()
        composeRule.onNodeWithText("Short on time\nskipped accessories").assertIsDisplayed()

        // Change: from the menu again (the dialog starts with the stored text), or by tapping the comment.
        openCommentDialog()
        commentField().assertTextContains("Short on time\nskipped accessories")
        commentField().performTextReplacement("Felt strong")
        inDialog("Save").performClick()
        composeRule.onNodeWithText("Felt strong").assertIsDisplayed()
        composeRule.onNodeWithText("Short on time", substring = true).assertDoesNotExist()

        composeRule.onNodeWithText("Felt strong").performClick()
        commentField().assertTextContains("Felt strong")
        inDialog("Cancel").performClick()
        composeRule.onNodeWithText("Felt strong").assertIsDisplayed()

        // Delete.
        openCommentDialog()
        inDialog("Delete").performClick()
        composeRule.onNodeWithText("Felt strong").assertDoesNotExist()
        assertNull(runBlocking { workouts.observeWorkoutComment(today).first() })
    }

    @Test
    fun `a day without sets can have a workout comment`() {
        setContent()

        openCommentDialog()
        commentField().performTextInput("Rest day, walked 10 km")
        inDialog("Save").performClick()

        composeRule.onNodeWithText("Rest day, walked 10 km").assertIsDisplayed()
        composeRule.onNodeWithText("No workout logged for this day.").assertIsDisplayed()
    }

    @Test
    fun `saving a blank workout comment stores nothing`() {
        setContent()

        openCommentDialog()
        commentField().performTextInput("  \n ")
        inDialog("Save").performClick()

        assertNull(runBlocking { workouts.observeWorkoutComment(today).first() })
    }
}
