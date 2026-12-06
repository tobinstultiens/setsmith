package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Planned sets on the home screen (EFF-06), on the real ViewModel: planned rows in their place, read as "planned", the
 * foot line, "2 sets, 1 planned" in the block, a day of planned sets only shown and not taken for an empty day, and
 * "Remove planned sets" with its question naming the number.
 */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class HomePlannedScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 2)
    private val workouts = FakeWorkoutRepository()
    private val settings = FakeSettingsRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(
                Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS),
                Exercise(id = 2, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS),
            ),
        )
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())))

    private val foot = "Grey rows are planned by the routine. They count once you save them."

    private fun add(
        exerciseId: Long,
        kg: Double,
        planned: Boolean,
    ) = runBlocking {
        workouts.addSet(WorkoutSet(exerciseId = exerciseId, date = today, weightKg = kg, reps = 8, isPlanned = planned))
    }

    private fun setContent() {
        val viewModel =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts, exercises),
            )
        composeRule.setContent {
            SetsmithTheme { HomeRoute(onNavigate = {}, viewModel = viewModel) }
        }
    }

    private fun openMenu() = composeRule.onNodeWithContentDescription("More options").performClick()

    @Test
    fun `planned rows read as planned, the block counts done sets and names the planned, the foot shows`() {
        add(1, 60.0, planned = false)
        add(1, 62.5, planned = false)
        add(1, 65.0, planned = true)
        setContent()

        composeRule.onNodeWithContentDescription("60 kg, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("planned, 65 kg, 8 reps").assertIsDisplayed()
        composeRule.onNodeWithText("2 sets, 1 planned").assertIsDisplayed()
        composeRule.onNodeWithText(foot).assertIsDisplayed()
    }

    @Test
    fun `with Mark sets complete the block says how many are done and how many are planned`() {
        runBlocking { settings.setMarkSetsComplete(true) }
        add(1, 60.0, planned = false)
        add(1, 62.5, planned = true)
        add(2, 40.0, planned = true)
        add(2, 42.5, planned = true)
        setContent()

        composeRule.onNodeWithText("0/1, 1 planned").assertIsDisplayed()
        // Nothing done yet: only the planned sets, not "0/0, 2 planned".
        composeRule.onNodeWithText("2 planned").assertIsDisplayed()
        composeRule.onNodeWithText("0/0", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a day of planned sets only is shown with its blocks and not as an empty day`() {
        add(1, 60.0, planned = true)
        add(1, 62.5, planned = true)
        add(2, 40.0, planned = true)
        setContent()

        composeRule.onNodeWithText("Bench Press").assertIsDisplayed()
        composeRule.onNodeWithText("Row").assertIsDisplayed()
        composeRule.onNodeWithText("2 planned").assertIsDisplayed()
        composeRule.onNodeWithText("1 planned").assertIsDisplayed()
        composeRule.onNodeWithText("Start new workout").assertDoesNotExist()
        for (row in listOf("planned, 60 kg, 8 reps", "planned, 62.5 kg, 8 reps", "planned, 40 kg, 8 reps")) {
            composeRule.onNodeWithContentDescription(row).assertIsDisplayed()
        }
        composeRule.onNodeWithText(foot).assertIsDisplayed()
    }

    @Test
    fun `a day without planned sets has no foot, no planned count and no Remove planned sets`() {
        add(1, 60.0, planned = false)
        setContent()

        composeRule.onNodeWithText(foot).assertDoesNotExist()
        composeRule.onNodeWithText("1 set, 0 planned").assertDoesNotExist()
        openMenu()
        composeRule.onNodeWithText("Remove planned sets").assertDoesNotExist()
    }

    @Test
    fun `Remove planned sets asks naming the number and removes only the planned sets`() {
        add(1, 60.0, planned = false)
        add(1, 62.5, planned = true)
        add(2, 40.0, planned = true)
        setContent()

        openMenu()
        composeRule.onNodeWithText("Remove planned sets").performClick()
        composeRule.onNodeWithText("Remove planned sets?").assertIsDisplayed()
        composeRule
            .onNodeWithText("The 2 planned sets of this day will be removed. Done sets stay.")
            .assertIsDisplayed()

        // Cancel keeps them.
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(3, workouts.allSets.size)

        openMenu()
        composeRule.onNodeWithText("Remove planned sets").performClick()
        composeRule.onNode(hasText("Remove") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(60.0), workouts.allSets.map { it.weightKg })
        composeRule.onNodeWithText(foot).assertDoesNotExist()
        composeRule.onNodeWithText("Row").assertDoesNotExist()
        openMenu()
        composeRule.onNodeWithText("Remove planned sets").assertDoesNotExist()
    }
}
