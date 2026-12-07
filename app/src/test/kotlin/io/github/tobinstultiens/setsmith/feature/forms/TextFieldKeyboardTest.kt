package io.github.tobinstultiens.setsmith.feature.forms

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.TextInputProbe
import io.github.tobinstultiens.setsmith.core.domain.fixture.StarterLibrary
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.component.CommentDialog
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.body.AddMeasurementDialog
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorActions
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorScreen
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorUiState
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.routines.DAY_NAME_TAG
import io.github.tobinstultiens.setsmith.feature.routines.DayDraftUi
import io.github.tobinstultiens.setsmith.feature.routines.DayNameDialog
import io.github.tobinstultiens.setsmith.feature.routines.ROUTINE_NAME_TAG
import io.github.tobinstultiens.setsmith.feature.routines.ROUTINE_NOTES_TAG
import io.github.tobinstultiens.setsmith.feature.routines.RoutineDraftUi
import io.github.tobinstultiens.setsmith.feature.routines.RoutineEditorDialog
import io.github.tobinstultiens.setsmith.navigation.ExerciseListMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the app's free-text fields ask of the keyboard (#192): the first letter of every word for an exercise name
 * (see `ExerciseEditorKeyboardTest`), the first letter of each sentence for every other free text, nothing for the
 * search field. Each field is focused and the `EditorInfo` it sends to the keyboard is read.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class TextFieldKeyboardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent { SetsmithTheme { content() } }
        composeRule.waitForIdle()
        TextInputProbe.focusAllWindows()
        composeRule.waitForIdle()
    }

    private fun focusByTag(tag: String) {
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    private fun focusOnlyField() {
        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `a category name capitalises the first word`() {
        val state = CategoryEditorUiState(isLoading = false, isNew = true, storedName = "", name = "", canSave = false)
        show { CategoryEditorScreen(state, CategoryEditorActions({}, {}, {}, {}, {}, {}, {})) }
        focusOnlyField()
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `a routine name and its notes capitalise the first word`() {
        show { RoutineEditorDialog(RoutineDraftUi(true, "", "", null, false), {}, {}, {}, {}) }
        focusByTag(ROUTINE_NAME_TAG)
        assertTrue(TextInputProbe.capitalisesSentences())
        focusByTag(ROUTINE_NOTES_TAG)
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `a routine day name capitalises the first word`() {
        show { DayNameDialog("Add day", DayDraftUi("", false), {}, {}, {}) }
        focusByTag(DAY_NAME_TAG)
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `a comment capitalises sentences`() {
        show { CommentDialog("Comment", "Comment", "", 500, "Save", "Cancel", {}, {}, {}) }
        focusOnlyField()
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `a new measurement's name capitalises the first word`() {
        show { AddMeasurementDialog(onAdd = { _, _, _ -> }, onDismiss = {}) }
        focusOnlyField()
        assertTrue(TextInputProbe.capitalisesSentences())
    }

    @Test
    fun `the exercise search capitalises nothing`() {
        val settings = FakeSettingsRepository()
        val categories = FakeCategoryRepository(StarterLibrary.categories())
        val viewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, settings),
                FakeExerciseRepository(StarterLibrary.exercises()),
                settings,
            )
        show {
            ExercisePickerRoute(
                date = "2026-12-06",
                onExerciseChosen = {},
                onNavigate = {},
                onBack = {},
                mode = ExerciseListMode.ADD_TO_DAY,
                viewModel = viewModel,
            )
        }
        composeRule.onNodeWithText("Search exercises").performClick()
        composeRule.waitForIdle()
        assertTrue(TextInputProbe.capitalisesNothing())
    }
}
