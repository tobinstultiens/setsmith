package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.log.picker.categoryMarkerTag
import io.github.tobinstultiens.setsmith.navigation.CategoryEditorKey
import io.github.tobinstultiens.setsmith.navigation.PlaceholderScreen
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.shared.paletteColorNames
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class ManageCategoriesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val categories =
        FakeCategoryRepository(
            listOf(
                Category(id = 1, name = "Chest", color = CategoryRules.palette[0], position = 0),
                Category(id = 2, name = "Legs", color = CategoryRules.palette[11], position = 1),
            ),
        )
    private val exercises = FakeExerciseRepository()
    private val settings = FakeSettingsRepository()
    private val orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings)

    /** Category management's real entries, with ViewModels built from fakes instead of Hilt. */
    private val fakeViewModels =
        object : CategoryViewModels {
            @Composable
            override fun manage() =
                viewModel {
                    ManageCategoriesViewModel(
                        orderedCategories,
                        categories,
                        SetCategoryOrderUseCase(categories, settings),
                    )
                }

            @Composable
            override fun editor(key: CategoryEditorKey) =
                viewModel(key = key.toString()) {
                    CategoryEditorViewModel(key, categories, SaveCategoryUseCase(categories), createSavedStateHandle())
                }
        }

    /** The app's navigation from the home screen, with the real picker and category management on fakes. */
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
                    // The real training screen needs Hilt; these tests never open it.
                    training = { _, onBack, _ -> PlaceholderScreen("Training", onBack) },
                    categories = fakeViewModels,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Add exercise").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
    }

    private fun nameField() = composeRule.onNode(hasSetTextAction() and hasText("Name"))

    @Test
    fun `create a category from the picker, see it there, rename it and delete it after confirming the counts`() {
        openPicker()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()

        // Create: a taken name is refused inline, then a new one with a chosen colour is saved.
        composeRule.onNodeWithContentDescription("Add category").performClick()
        composeRule.onNodeWithText("New category").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()
        nameField().performTextInput("legs")
        composeRule.onNodeWithText("A category with this name already exists.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()
        nameField().performTextReplacement(" Mobility ")
        composeRule.onNodeWithText("A category with this name already exists.").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Blue").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("Mobility").assertIsDisplayed()
        val created = runBlocking { categories.observeCategories().first().single { it.name == "Mobility" } }
        assertEquals(CategoryRules.palette[4], created.color)

        // The picker lists it.
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Mobility").assertIsDisplayed()

        // Rename.
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithText("Mobility").performClick()
        composeRule.onNodeWithText("Edit category").assertIsDisplayed()
        nameField().performTextReplacement("Stretching")
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Stretching").assertIsDisplayed()
        composeRule.onNodeWithText("Mobility").assertDoesNotExist()

        // Delete: the confirmation states what goes with it; cancel keeps it, confirm removes it.
        categories.setContents(created.id, CategoryContents(exerciseCount = 2, setCount = 7))
        composeRule.onNodeWithText("Stretching").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNodeWithText("Delete Stretching?").assertIsDisplayed()
        composeRule
            .onNodeWithText("2 exercises and 7 logged sets are deleted with it. This cannot be undone.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Delete Stretching?").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.onNode(hasText("Delete") and hasAnyAncestor(isDialog())).performClick()

        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        composeRule.onNodeWithText("Stretching").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Chest").assertIsDisplayed()
        composeRule.onNodeWithText("Stretching").assertDoesNotExist()
        assertEquals(listOf("Chest", "Legs"), runBlocking { categories.observeCategories().first().map { it.name } })
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `switching to custom order and dragging a category reorders the picker`() {
        runBlocking { categories.addCategory(Category(name = "Abs", color = CategoryRules.palette[8])) }
        openPicker()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithText("Custom (drag to reorder)").performClick()
        assertEquals(CategoryOrder.MANUAL, runBlocking { settings.categoryOrder.first() })

        // Abs is first (the alphabetical order shown); drag it below Chest and Legs.
        composeRule.onNodeWithTag(dragHandleTag(3), useUnmergedTree = true).performTouchInput {
            down(center)
            repeat(25) { moveBy(Offset(0f, 10f)) }
            up()
        }
        composeRule.waitForIdle()
        assertEquals(
            listOf("Chest", "Legs", "Abs"),
            runBlocking { orderedCategories().first().categories.map { it.name } },
        )

        // TalkBack users move a row with its custom action.
        composeRule.onNodeWithText("Abs").performCustomAccessibilityActionWithLabel("Move Abs up")
        composeRule.waitForIdle()
        assertEquals(
            listOf("Chest", "Abs", "Legs"),
            runBlocking { orderedCategories().first().categories.map { it.name } },
        )

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        val shown =
            composeRule
                .onNodeWithText("Abs")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val chestTop =
            composeRule
                .onNodeWithText("Chest")
                .fetchSemanticsNode()
                .boundsInRoot.top
        val legsTop =
            composeRule
                .onNodeWithText("Legs")
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertEquals(
            "the picker lists Chest, Abs, Legs",
            listOf(chestTop, shown, legsTop),
            listOf(chestTop, shown, legsTop).sorted(),
        )
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `a recolour shows in the colour dot of the category's row in the picker`() {
        openPicker()
        assertCategoryMarker(1, CategoryRules.palette[0])

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithContentDescription("Blue").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertCategoryMarker(1, CategoryRules.palette[4])
    }

    /** The colour dot of the picker's row of category [categoryId] is shown and painted in [color]. */
    private fun assertCategoryMarker(
        categoryId: Long,
        color: Int,
    ) {
        val marker = composeRule.onNodeWithTag(categoryMarkerTag(categoryId), useUnmergedTree = true)
        marker.assertIsDisplayed()
        val pixels = marker.captureToImage().toPixelMap()
        assertEquals(Color(color), pixels[pixels.width / 2, pixels.height / 2])
    }

    @Test
    fun `a row held at the top edge scrolls a list longer than the screen and can be dropped first`() {
        runBlocking {
            for (n in 10..27) {
                categories.addCategory(Category(name = "Group $n", color = CategoryRules.palette[n % 13]))
            }
        }
        openPicker()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Edit categories").performClick()
        composeRule.onNodeWithText("Custom (drag to reorder)").performClick()
        val before = runBlocking { orderedCategories().first().categories.map { it.id } }
        val last = before.last()
        assertEquals("Legs", runBlocking { categories.getCategory(last)?.name })

        val list = composeRule.onNode(hasScrollToKeyAction())
        list.performScrollToKey(last)
        composeRule.onNodeWithText("Chest").assertDoesNotExist()
        val listTop = list.fetchSemanticsNode().boundsInRoot.top
        val handle = composeRule.onNodeWithTag(dragHandleTag(last), useUnmergedTree = true)
        val handleTop = handle.fetchSemanticsNode().boundsInRoot.top

        // Carry the row up to the list's top edge and hold it there while the list scrolls; then let go.
        handle.performTouchInput {
            down(center)
            val step = (listTop + 4f - handleTop - center.y) / 30
            repeat(30) { moveBy(Offset(0f, step)) }
        }
        composeRule.mainClock.advanceTimeBy(10_000)
        composeRule.onNodeWithTag(dragHandleTag(last), useUnmergedTree = true).performTouchInput { up() }
        composeRule.waitForIdle()

        assertEquals(
            listOf(last) + before.dropLast(1),
            runBlocking { orderedCategories().first().categories.map { it.id } },
        )
    }

    @Test
    fun `every palette colour has a name for TalkBack`() {
        assertEquals(CategoryRules.palette.size, paletteColorNames.size)
        assertEquals(paletteColorNames.size, paletteColorNames.toSet().size)
    }
}
