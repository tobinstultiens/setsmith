package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** GAP-05: the "New category" entry and dialog of the exercise editor, on fakes. */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorNewCategoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Chest", color = 0, position = 0),
                Category(id = 2, name = "Legs", color = 0, position = 1),
            ),
        )
    private val settings = FakeSettingsRepository(initialCategoryOrder = CategoryOrder.MANUAL)
    private val exercises = FakeExerciseRepository()
    private val restoration = StateRestorationTester(composeRule)

    private fun show() {
        val viewModel =
            ExerciseEditorViewModel(
                key = ExerciseEditorKey(),
                exercises = exercises,
                orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = SavedStateHandle(),
            )
        restoration.setContent { SetsmithTheme { ExerciseEditorRoute(viewModel, onBack = {}) } }
    }

    private fun inDialog(text: String) = hasText(text) and hasAnyAncestor(isDialog())

    private fun dialogField() = composeRule.onNode(hasSetTextAction() and inDialog("Name"))

    private fun formField() = composeRule.onNode(hasSetTextAction() and hasText("Name") and !hasAnyAncestor(isDialog()))

    private fun openDialog() {
        composeRule.onNodeWithContentDescription("New category").performClick()
    }

    private fun storedNames() = runBlocking { categories.observeCategories().first().map { it.name } }

    @Test
    fun `Create stores the category, selects it and keeps what was typed`() {
        show()
        formField().performTextReplacement("Bench")
        openDialog()
        composeRule.onNode(inDialog("Create")).assertIsNotEnabled()

        dialogField().performTextReplacement("Core")
        composeRule.onNode(inDialog("Create")).assertIsEnabled().performClick()

        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("Core").assertIsDisplayed()
        composeRule.onNodeWithText("Bench").assertIsDisplayed()
        assertEquals(listOf("Chest", "Core", "Legs"), storedNames())

        // It is the chosen chip, in the user's order, and "New" stays the last chip.
        composeRule.onNodeWithText("Core").assertIsSelected()
        composeRule.onNodeWithText("Chest").assertIsNotSelected()
        composeRule.onNodeWithContentDescription("New category").assertIsDisplayed()
    }

    @Test
    fun `a name that exists shows the category editor's message and cannot be created`() {
        show()
        openDialog()
        dialogField().performTextReplacement("chest")

        composeRule.onNode(inDialog("A category with this name already exists.")).assertIsDisplayed()
        composeRule.onNode(inDialog("Create")).assertIsNotEnabled()
        assertEquals(2, storedNames().size)
    }

    @Test
    fun `Cancel creates nothing and leaves the previous choice and the typed name`() {
        show()
        formField().performTextReplacement("Bench")
        openDialog()
        dialogField().performTextReplacement("Core")
        composeRule.onNode(inDialog("Cancel")).performClick()

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chest").assertIsSelected()
        composeRule.onNodeWithText("Bench").assertIsDisplayed()
        assertEquals(2, storedNames().size)
    }

    @Test
    fun `the open dialog keeps its text and the form keeps its values across a rotation`() {
        show()
        formField().performTextReplacement("Bench")
        openDialog()
        dialogField().performTextReplacement("Core")

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNode(inDialog("Core")).assertIsDisplayed()
        composeRule.onNode(inDialog("Create")).assertIsEnabled().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bench").assertIsDisplayed()
        assertEquals(listOf("Chest", "Core", "Legs"), storedNames())
    }
}
