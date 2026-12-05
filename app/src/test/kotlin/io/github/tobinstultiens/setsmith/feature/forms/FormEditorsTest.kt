package io.github.tobinstultiens.setsmith.feature.forms

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.body.EntryEditorActions
import io.github.tobinstultiens.setsmith.feature.body.EntryEditorScreen
import io.github.tobinstultiens.setsmith.feature.body.EntryEditorUiState
import io.github.tobinstultiens.setsmith.feature.body.ShownUnit
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorActions
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorScreen
import io.github.tobinstultiens.setsmith.feature.exercises.CategoryEditorUiState
import io.github.tobinstultiens.setsmith.feature.exercises.EditorCategoryUi
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorActions
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorScreen
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorUiState
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalFormActions
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalFormDialog
import io.github.tobinstultiens.setsmith.feature.progress.goals.GoalFormState
import io.github.tobinstultiens.setsmith.feature.routines.PredefinedSetEntryUi
import io.github.tobinstultiens.setsmith.feature.routines.PredefinedSetsActions
import io.github.tobinstultiens.setsmith.feature.routines.PredefinedSetsScreen
import io.github.tobinstultiens.setsmith.feature.routines.PredefinedSetsUiState
import io.github.tobinstultiens.setsmith.feature.routines.RoutineDraftUi
import io.github.tobinstultiens.setsmith.feature.routines.RoutineEditorDialog
import io.github.tobinstultiens.setsmith.feature.tools.PlateEditorActions
import io.github.tobinstultiens.setsmith.feature.tools.PlateEditorDialog
import io.github.tobinstultiens.setsmith.feature.tools.PlateEditorUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

/**
 * Every form editor saves from the top bar (the check, named "Save") and deletes from the overflow menu, and only
 * while it changes an existing item. Each editor is shown on its own with a state, and what it reports is counted.
 */
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class FormEditorsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent { SetsmithTheme { content() } }
    }

    private fun save() = composeRule.onNodeWithContentDescription("Save")

    private fun openMenu() = composeRule.onNodeWithContentDescription("More options").performClick()

    private fun assertNoSaveButton() {
        composeRule.onAllNodesWithText("Save").assertCountEquals(0)
    }

    private fun assertNoMenu() {
        composeRule.onAllNodesWithContentDescription("More options").assertCountEquals(0)
    }

    private fun assertMenuLacks(item: String) {
        openMenu()
        composeRule.onAllNodesWithText(item).assertCountEquals(0)
    }

    // Exercise

    private fun exerciseState(isNew: Boolean) =
        ExerciseEditorUiState(
            isLoading = false,
            isNew = isNew,
            storedName = "Squat",
            name = "Squat",
            categoryId = 1,
            categories = listOf(EditorCategoryUi(1, "Legs", 0xFF6D4C41.toInt())),
            canSave = true,
        )

    private fun exerciseActions() =
        ExerciseEditorActions(
            onBack = { calls += "back" },
            onNameChange = {},
            onNotesChange = {},
            onCategoryChange = {},
            onTypeChange = {},
            onWeightUnitChange = {},
            onSave = { calls += "save" },
            onSaveAndNew = { calls += "saveAndNew" },
            onConfirmTypeChange = {},
            onDismissTypeChange = {},
            onChooseWeightUnitMode = {},
            onDismissWeightUnitChange = {},
            onDelete = { calls += "delete" },
            onConfirmDelete = {},
            onDismissDelete = {},
        )

    @Test
    fun `exercise, a new exercise saves from the top bar and Save and new is in the overflow, with no Delete`() {
        show { ExerciseEditorScreen(exerciseState(isNew = true), exerciseActions()) }
        assertNoSaveButton()

        save().assertIsEnabled().performClick()
        assertMenuLacks("Delete")
        composeRule.onNodeWithText("Save and new").performClick()

        assertEquals(listOf("save", "saveAndNew"), calls)
    }

    @Test
    fun `exercise, an existing exercise deletes from the overflow and has no Save and new`() {
        show { ExerciseEditorScreen(exerciseState(isNew = false), exerciseActions()) }

        save().performClick()
        assertMenuLacks("Save and new")
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("save", "delete"), calls)
    }

    @Test
    fun `exercise, Save is disabled while the form cannot be saved`() {
        show { ExerciseEditorScreen(exerciseState(isNew = true).copy(canSave = false), exerciseActions()) }

        save().assertIsNotEnabled()
    }

    // Category

    private fun categoryState(isNew: Boolean) =
        CategoryEditorUiState(isLoading = false, isNew = isNew, storedName = "Chest", name = "Chest", canSave = true)

    private fun categoryActions() =
        CategoryEditorActions(
            onBack = {},
            onNameChange = {},
            onColorChange = {},
            onSave = { calls += "save" },
            onDelete = { calls += "delete" },
            onConfirmDelete = {},
            onDismissDelete = {},
        )

    @Test
    fun `category, a new category saves from the top bar and has no overflow`() {
        show { CategoryEditorScreen(categoryState(isNew = true), categoryActions()) }
        assertNoSaveButton()

        save().performClick()
        assertNoMenu()

        assertEquals(listOf("save"), calls)
    }

    @Test
    fun `category, an existing category deletes from the overflow`() {
        show { CategoryEditorScreen(categoryState(isNew = false), categoryActions()) }

        openMenu()
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("delete"), calls)
    }

    // Measurement entry

    private fun entryState(isNew: Boolean) =
        EntryEditorUiState(
            isLoading = false,
            isNew = isNew,
            measurementName = "Body Weight",
            unit = ShownUnit(MeasurementUnit.KILOGRAMS),
            value = 81.5,
            dateTime = LocalDateTime.of(2026, 12, 2, 7, 30),
            canSave = true,
        )

    private fun entryActions() =
        EntryEditorActions(
            onBack = {},
            onValueChange = {},
            onDateChange = {},
            onTimeChange = {},
            onCommentChange = {},
            onSave = { calls += "save" },
            onDelete = { calls += "delete" },
        )

    @Test
    fun `measurement, a new entry saves from the top bar and has no Delete`() {
        show { EntryEditorScreen(entryState(isNew = true), entryActions()) }
        assertNoSaveButton()

        save().performClick()
        assertNoMenu()

        assertEquals(listOf("save"), calls)
    }

    @Test
    fun `measurement, an existing entry deletes from the overflow after the confirmation`() {
        show { EntryEditorScreen(entryState(isNew = false), entryActions()) }

        openMenu()
        composeRule.onNodeWithText("Delete").performClick()
        assertEquals(emptyList<String>(), calls)
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()

        assertEquals(listOf("delete"), calls)
    }

    // Goal of an exercise

    private fun goalState(isNew: Boolean) =
        GoalFormState(
            isNew = isNew,
            exerciseId = 1,
            exerciseName = "Bench press",
            types = GoalType.forType(ExerciseType.WEIGHT_AND_REPS),
            type = GoalType.MAX_WEIGHT,
            target = 100.0,
        )

    private fun goalActions() =
        GoalFormActions.None.copy(onSave = { calls += "save" }, onDelete = { calls += "delete" })

    @Test
    fun `goal, a new goal saves from the top bar and has no Delete`() {
        show { GoalFormDialog(goalState(isNew = true), goalActions()) }
        assertNoSaveButton()

        save().performClick()
        assertNoMenu()

        assertEquals(listOf("save"), calls)
    }

    @Test
    fun `goal, a changed goal deletes from the overflow`() {
        show { GoalFormDialog(goalState(isNew = false), goalActions()) }

        openMenu()
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("delete"), calls)
    }

    // Plate

    @Test
    fun `plate, a new plate saves from the top bar and has no Delete`() {
        show { PlateEditorDialog(PlateEditorUi(), UnitSystem.METRIC, PlateEditorActions(onSave = { calls += "save" })) }
        assertNoSaveButton()

        save().performClick()
        assertNoMenu()

        assertEquals(listOf("save"), calls)
    }

    @Test
    fun `plate, an own plate deletes from the overflow`() {
        val editor = PlateEditorUi(plateId = 4, weight = 40.0, quantity = 2, canDelete = true)
        show { PlateEditorDialog(editor, UnitSystem.METRIC, PlateEditorActions(onDelete = { calls += "delete" })) }

        openMenu()
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("delete"), calls)
    }

    // Routine name and notes

    @Test
    fun `routine, Save is in the top bar and disabled while the name is not valid`() {
        var draft by mutableStateOf(RoutineDraftUi(true, "", "", null, canSave = false))
        show { RoutineEditorDialog(draft, {}, {}, onSave = { calls += "save" }, onDismiss = {}) }
        assertNoSaveButton()
        save().assertIsNotEnabled()

        draft = draft.copy(name = "Push", canSave = true)
        composeRule.waitForIdle()
        save().assertIsEnabled().performClick()

        assertEquals(listOf("save"), calls)
    }

    // Predefined sets

    private fun predefinedState(selected: Long?) =
        PredefinedSetsUiState(
            isLoading = false,
            exerciseName = "Bench Press",
            weightIncrement = 2.5,
            sets = listOf(PredefinedSet(1, 1, 0, PredefinedSetValues(weightKg = 60.0, reps = 10))),
            entry = PredefinedSetEntryUi(reps = 5),
            selectedId = selected,
        )

    private fun predefinedActions() =
        PredefinedSetsActions(
            onAdd = { calls += "add" },
            onUpdate = { calls += "update" },
            onClear = { calls += "clear" },
            onDelete = { calls += "delete" },
        )

    @Test
    fun `predefined sets, Save adds the typed set and Clear is in the overflow, with no Delete`() {
        show { PredefinedSetsScreen(predefinedState(selected = null), predefinedActions()) }
        assertNoSaveButton()

        save().performClick()
        assertMenuLacks("Delete")
        composeRule.onNodeWithText("Clear").performClick()

        assertEquals(listOf("add", "clear"), calls)
    }

    @Test
    fun `predefined sets, Save updates the selected set and Delete is in the overflow`() {
        show { PredefinedSetsScreen(predefinedState(selected = 1), predefinedActions()) }

        save().performClick()
        openMenu()
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("update", "delete"), calls)
    }
}
