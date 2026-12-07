package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The picker's equipment chips on screen (EQP-03), at 360 dp width: where the row sits, the chips and their numbers,
 * a category's number, TalkBack, the empty state, the routine view, and font scale 1.0 and 1.3 without cut text.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExercisePickerEquipmentScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val order = listOf<EquipmentChoice?>(null) + EquipmentChoice.entries
    private val names = listOf("All", "Dumbbell", "Barbell", "Machine", "Cable", "Bodyweight", "Kettlebell", "Other")

    private fun chips(
        selected: Set<EquipmentChoice?> = setOf(null),
        counts: List<Int> = listOf(168, 47, 30, 25, 20, 35, 8, 6),
    ) = order.mapIndexed { index, choice -> EquipmentChipUi(choice, counts[index], choice in selected) }

    private val categoriesState =
        ExercisePickerUiState(
            isLoading = false,
            categories =
                listOf(
                    PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt(), count = 21),
                    PickerCategoryUi(2, "Legs", 0xFF1976D2.toInt(), count = 1),
                ),
            equipmentChips = chips(),
        )

    private val chosen = mutableListOf<EquipmentChoice?>()

    private fun show(
        state: ExercisePickerUiState,
        fontScale: Float = 1f,
        routine: PickerRoutine? = null,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SetsmithTheme {
                    ExercisePickerScreen(
                        state = state,
                        onBackClick = {},
                        onQueryChange = {},
                        onCategoryClick = {},
                        onExerciseClick = {},
                        onEditCategoriesClick = {},
                        onNewExerciseClick = {},
                        onEditExerciseClick = {},
                        routine = routine,
                        onEquipmentClick = { chosen += it },
                    )
                }
            }
        }
    }

    private fun chip(choice: EquipmentChoice?) = composeRule.onNodeWithTag(equipmentChipTag(choice))

    @Test
    fun `the row of chips sits directly under the search field, above the list`() {
        show(categoriesState)

        val field = composeRule.onNodeWithText("Search exercises").fetchSemanticsNode().boundsInRoot
        val row = composeRule.onNodeWithTag(PICKER_EQUIPMENT_ROW_TAG).fetchSemanticsNode().boundsInRoot
        val header = composeRule.onNodeWithText("Categories").fetchSemanticsNode().boundsInRoot
        // This class runs at the default 160 dpi, where 1 dp is 1 px.
        assertTrue("the row is under the field: ${row.top} >= ${field.bottom}", row.top >= field.bottom)
        assertTrue("nothing between the field and the row", row.top - field.bottom < 16f)
        assertTrue("the list starts under the row", header.top >= row.bottom)
    }

    @Test
    fun `the chips are All, the six kinds and Other in that order, each with its number`() {
        show(categoriesState)

        val counts = listOf(168, 47, 30, 25, 20, 35, 8, 6)
        val starts =
            order.mapIndexed { index, choice ->
                val node = chip(choice).fetchSemanticsNode()
                assertEquals(
                    "${names[index]}, ${counts[index]} exercises",
                    node.config[SemanticsProperties.ContentDescription].single(),
                )
                node.positionInRoot.x
            }
        assertEquals("left to right in the order of the issue", starts.sorted(), starts)
        // The numbers are drawn on the chips.
        composeRule.onNodeWithText("168", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("47", useUnmergedTree = true).assertIsDisplayed()
        // The row is wider than 360 dp and scrolls sideways: Other is reached by scrolling.
        chip(EquipmentChoice.OTHER).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `TalkBack reads a chip as its name, its number and whether it is selected, and each is 48 dp to touch`() {
        show(categoriesState.copy(equipmentChips = chips(selected = setOf(EquipmentChoice.DUMBBELL))))

        chip(EquipmentChoice.DUMBBELL).assertIsSelected()
        chip(null).assertIsNotSelected()
        chip(EquipmentChoice.BARBELL).assertIsNotSelected()
        val dumbbell = chip(EquipmentChoice.DUMBBELL).fetchSemanticsNode()
        assertEquals("Dumbbell, 47 exercises", dumbbell.config[SemanticsProperties.ContentDescription].single())
        // No role: a chosen chip stays a plain selectable item that can be tapped again.
        assertFalse(SemanticsProperties.Role in dumbbell.config)
        // The chip's own size is its touch target (1 dp is 1 px here); chips off the screen's edge count too.
        order.forEach { choice ->
            val size = chip(choice).fetchSemanticsNode().size
            assertTrue("$choice is 48 dp high: ${size.height}", size.height >= 48)
            assertTrue("$choice is 48 dp wide: ${size.width}", size.width >= 48)
        }
    }

    @Test
    fun `a tap on a chip reports its equipment and a tap on All reports none`() {
        show(categoriesState)

        chip(EquipmentChoice.KETTLEBELL).performScrollTo().performClick()
        chip(null).performScrollTo().performClick()

        assertEquals(listOf(EquipmentChoice.KETTLEBELL, null), chosen)
    }

    @Test
    fun `a category row ends in its number, which TalkBack reads with the name`() {
        show(categoriesState)

        val row = composeRule.onNodeWithTag(categoryRowTag(1)).fetchSemanticsNode()
        assertEquals(listOf("Chest", "21 exercises"), row.config[SemanticsProperties.Text].map { it.text })
        val legs = composeRule.onNodeWithTag(categoryRowTag(2)).fetchSemanticsNode()
        assertEquals(listOf("Legs", "1 exercise"), legs.config[SemanticsProperties.Text].map { it.text })
        val number = composeRule.onNodeWithText("21 exercises", useUnmergedTree = true).fetchSemanticsNode()
        assertTrue("the number ends the row", number.boundsInRoot.right > row.boundsInRoot.right - 40f)
    }

    @Test
    fun `inside a category the chips stay, with no search field`() {
        show(
            ExercisePickerUiState(
                mode = PickerMode.CATEGORY_EXERCISES,
                isLoading = false,
                category = PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt(), count = 1),
                exercises = listOf(PickerExerciseUi(1, "Dumbbell Fly", null, null)),
                equipmentChips = chips(setOf(EquipmentChoice.DUMBBELL), listOf(21, 9, 5, 3, 4, 3, 0, 0)),
            ),
        )

        composeRule.onNodeWithText("Search exercises").assertDoesNotExist()
        composeRule.onNodeWithTag(PICKER_EQUIPMENT_ROW_TAG).assertIsDisplayed()
        assertEquals(
            "Dumbbell, 9 exercises",
            chip(EquipmentChoice.DUMBBELL).fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single(),
        )
        composeRule.onNodeWithText("Dumbbell Fly").assertIsDisplayed()
    }

    @Test
    fun `when the chips leave nothing the list says so in one line, with an action that shows all equipment`() {
        show(
            ExercisePickerUiState(
                mode = PickerMode.CATEGORY_EXERCISES,
                isLoading = false,
                category = PickerCategoryUi(1, "Chest", 0xFFD32F2F.toInt()),
                equipmentChips = chips(setOf(EquipmentChoice.KETTLEBELL), listOf(21, 9, 5, 3, 4, 3, 0, 0)),
                isEmptyForEquipment = true,
            ),
        )

        composeRule.onNodeWithText("Nothing here has the chosen equipment.").assertIsDisplayed()
        composeRule.onNodeWithText("No exercises in this category.").assertDoesNotExist()
        composeRule.onNodeWithText("Show all equipment").assertIsDisplayed().performClick()
        assertEquals(listOf<EquipmentChoice?>(null), chosen)
        assertEquals(1, lines("Nothing here has the chosen equipment.").lineCount)
    }

    @Test
    fun `no chips while a routine is listed, and they are back with All exercises`() {
        val routine =
            PickerRoutine(
                PickerRoutineUiState(
                    isLoading = false,
                    routines = listOf(PickerRoutineChoice(1, "Upper Lower")),
                    routineId = 1,
                ),
            )
        show(categoriesState, routine = routine)
        composeRule.onNodeWithTag(PICKER_EQUIPMENT_ROW_TAG).assertDoesNotExist()
        composeRule.onNodeWithText("Search exercises").assertIsDisplayed()
    }

    @Test
    fun `with All exercises listed in the routine picker the chips are there`() {
        val routine =
            PickerRoutine(PickerRoutineUiState(isLoading = false, routines = listOf(PickerRoutineChoice(1, "A"))))
        show(categoriesState, routine = routine)
        composeRule.onNodeWithTag(PICKER_EQUIPMENT_ROW_TAG).assertIsDisplayed()
    }

    @Test
    fun `at font scale 1_0 no chip text and no category number is cut`() = assertNothingCut(1f)

    @Test
    fun `at font scale 1_3 no chip text and no category number is cut`() = assertNothingCut(1.3f)

    private fun assertNothingCut(scale: Float) {
        val counts = listOf(168, 47, 30, 25, 20, 135, 8, 6)
        show(
            categoriesState.copy(
                categories =
                    listOf(
                        PickerCategoryUi(
                            1,
                            "Shoulders and upper back with a long name",
                            0xFFD32F2F.toInt(),
                            count = 168,
                        ),
                    ),
                equipmentChips = chips(setOf(EquipmentChoice.BODYWEIGHT), counts),
            ),
            fontScale = scale,
        )
        // The row scrolls, so a chip's texts get all the width they want; a text is cut when it is laid out smaller
        // than it needs, on more than one line, or outside its chip.
        order.forEachIndexed { index, choice ->
            val chipNode = chip(choice).performScrollTo().fetchSemanticsNode()
            val chipBox = chipNode.boundsInRoot
            assertTrue("the chip $choice is 48 dp high at $scale", chipNode.size.height >= 48)
            listOf(names[index], counts[index].toString()).forEach { text ->
                val node =
                    composeRule
                        .onAllNodesWithText(text, useUnmergedTree = true)
                        .fetchSemanticsNodes()
                        .first { chipBox.contains(it.boundsInRoot.center) }
                val layout = layoutOf(node)
                assertEquals("$text is one line at $scale", 1, layout.lineCount)
                assertTrue(
                    "$text is laid out at its full width at $scale",
                    layout.size.width >= layout.multiParagraph.maxIntrinsicWidth - 0.5f,
                )
                assertTrue(
                    "$text is laid out at its full height at $scale",
                    layout.size.height >= layout.multiParagraph.height - 0.5f,
                )
                val box = node.boundsInRoot
                assertTrue(
                    "$text lies inside its chip at $scale: $box in $chipBox",
                    box.left >= chipBox.left && box.right <= chipBox.right && box.top >= chipBox.top &&
                        box.bottom <= chipBox.bottom,
                )
            }
        }
        val row = composeRule.onNodeWithTag(categoryRowTag(1)).fetchSemanticsNode().boundsInRoot
        val number =
            composeRule
                .onNodeWithText(
                    "168 exercises",
                    useUnmergedTree = true,
                ).fetchSemanticsNode()
                .boundsInRoot
        assertTrue(
            "the category number is inside its row at $scale",
            number.right <= row.right && number.left > row.left,
        )
        assertTrue("the category number keeps its width at $scale", number.width >= 20f)
    }

    private fun lines(text: String): TextLayoutResult =
        layoutOf(composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode())

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }
}

/**
 * The chips with the real ViewModel (EQP-03): choosing hides the categories without a match, a category keeps the
 * chips with its own numbers, and the remembered choice comes back in a new picker.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class ExercisePickerEquipmentFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val categories = FakeCategoryRepository(listOf(chest, legs))
    private val settings = FakeSettingsRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(
                Exercise(1, "Dumbbell Fly", 1, ExerciseType.WEIGHT_AND_REPS, equipment = setOf(Equipment.DUMBBELL)),
                Exercise(
                    2,
                    "Barbell Bench Press",
                    1,
                    ExerciseType.WEIGHT_AND_REPS,
                    equipment = setOf(Equipment.BARBELL),
                ),
                Exercise(3, "Barbell Squat", 2, ExerciseType.WEIGHT_AND_REPS, equipment = setOf(Equipment.BARBELL)),
            ),
        )

    private fun viewModel() =
        ExercisePickerViewModel(
            SavedStateHandle(),
            ObserveCategoriesInOrderUseCase(categories, settings),
            exercises,
            settings,
        )

    private fun description(choice: EquipmentChoice?) =
        composeRule
            .onNodeWithTag(equipmentChipTag(choice))
            .fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription]
            .single()

    @Test
    fun `choosing Dumbbell hides Legs, Chest keeps the chips with its numbers and lists only the dumbbell exercise`() {
        val viewModel = viewModel()
        composeRule.setContent {
            SetsmithTheme {
                ExercisePickerRoute(
                    onExercisePicked = {},
                    onNavigate = {},
                    onBack = {},
                    viewModel = viewModel,
                )
            }
        }
        composeRule.onNodeWithText("Legs").assertIsDisplayed()

        composeRule.onNodeWithTag(equipmentChipTag(EquipmentChoice.DUMBBELL)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Legs").assertDoesNotExist()
        composeRule.onNodeWithTag(equipmentChipTag(EquipmentChoice.DUMBBELL)).assertIsSelected()
        assertEquals("Barbell, 2 exercises", description(EquipmentChoice.BARBELL))

        composeRule.onNodeWithText("Chest").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dumbbell Fly").assertIsDisplayed()
        composeRule.onNodeWithText("Barbell Bench Press").assertDoesNotExist()
        assertEquals("Barbell, 1 exercise", description(EquipmentChoice.BARBELL))
        assertEquals("All, 2 exercises", description(null))
    }
}
