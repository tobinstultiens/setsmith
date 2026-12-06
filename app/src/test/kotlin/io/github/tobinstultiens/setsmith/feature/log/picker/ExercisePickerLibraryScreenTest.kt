package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.fixture.StarterLibrary
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import io.github.tobinstultiens.setsmith.navigation.ExerciseListMode
import io.github.tobinstultiens.setsmith.navigation.TrainingKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The picker and the drawer's exercise list (the same screen in [ExerciseListMode.MANAGE]) with the whole built-in
 * library of a new installation (LIB-01): the long lists scroll to their end, and search finds the new names.
 */
@RunWith(RobolectricTestRunner::class)
class ExercisePickerLibraryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val chosen = mutableListOf<NavKey>()
    private val opened = mutableListOf<NavKey>()

    private fun setContent(mode: ExerciseListMode) {
        val settings = FakeSettingsRepository()
        val categories = FakeCategoryRepository(StarterLibrary.categories())
        val viewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, settings),
                FakeExerciseRepository(StarterLibrary.exercises()),
                settings,
            )
        composeRule.setContent {
            SetsmithTheme {
                ExercisePickerRoute(
                    date = "2026-12-06",
                    onExerciseChosen = { chosen += it },
                    onNavigate = { opened += it },
                    onBack = {},
                    mode = mode,
                    viewModel = viewModel,
                )
            }
        }
    }

    private fun idOf(name: String) = StarterLibrary.exercises().single { it.name == name }.id

    private fun scrollTo(text: String) {
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
        composeRule.onNodeWithText(text).assertIsDisplayed()
    }

    @Test
    fun `the picker scrolls the 29 exercises of Legs to the last and adds it to the day`() {
        setContent(ExerciseListMode.ADD_TO_DAY)

        // The ten categories; the last ones are below the fold on a small screen.
        scrollTo("Triceps")
        scrollTo("Forearms")
        scrollTo("Legs")
        composeRule.onNodeWithText("Legs").performClick()

        composeRule.onNodeWithText("Barbell Squat").assertIsDisplayed()
        composeRule.onNodeWithText("Wall Sit").assertDoesNotExist()
        scrollTo("Wall Sit")
        composeRule.onNodeWithText("Wall Sit").performClick()

        assertEquals(listOf<NavKey>(TrainingKey(idOf("Wall Sit"), "2026-12-06")), chosen)
    }

    @Test
    fun `the picker's search finds the new names across categories`() {
        setContent(ExerciseListMode.ADD_TO_DAY)

        composeRule.onNodeWithText("Search exercises").performTextInput("kettle")
        composeRule.onNodeWithText("Kettlebell Swing").assertIsDisplayed()
        composeRule.onNodeWithText("Glutes").assertIsDisplayed()

        composeRule.onNodeWithText("Kettlebell Swing").performClick()
        assertEquals(listOf<NavKey>(TrainingKey(idOf("Kettlebell Swing"), "2026-12-06")), chosen)
    }

    @Test
    fun `the exercise list of the drawer opens Forearms and Glutes and their exercises' editors`() {
        setContent(ExerciseListMode.MANAGE)

        scrollTo("Glutes")
        composeRule.onNodeWithText("Glutes").performClick()
        composeRule.onNodeWithText("Cable Glute Kickback").assertIsDisplayed()
        scrollTo("Single-Leg Glute Bridge")
        composeRule.onNodeWithText("Single-Leg Glute Bridge").performClick()

        assertEquals(listOf<NavKey>(ExerciseEditorKey(exerciseId = idOf("Single-Leg Glute Bridge"))), opened)
        assertEquals(emptyList<NavKey>(), chosen)
    }

    @Test
    fun `the exercise list's search lists every dumbbell exercise to the end`() {
        setContent(ExerciseListMode.MANAGE)

        composeRule.onNodeWithText("Search exercises").performTextInput("dumbbell")
        composeRule.onNodeWithText("Alternating Dumbbell Curl").assertIsDisplayed()
        // The last of the 33, alphabetically.
        scrollTo("Single-Arm Dumbbell Triceps Extension")
    }
}
