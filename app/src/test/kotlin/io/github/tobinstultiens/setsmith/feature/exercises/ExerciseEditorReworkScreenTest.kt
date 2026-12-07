package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseMeasures
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The reworked exercise editor (UI-14) on a 360 x 640 dp screen. */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorReworkScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val harness = ExerciseEditorHarness(composeRule)

    private fun top(text: String) =
        composeRule
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    private fun toggle(text: String) = composeRule.onNode(hasText(text) and isToggleable())

    private fun isToggleable() = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)

    private fun stateDescription(text: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    // The new page

    @Test
    fun `the new page shows name, category, equipment, what you log and a closed More options in that order`() {
        harness.show()

        val name =
            harness
                .nameField()
                .fetchSemanticsNode()
                .boundsInRoot.top
        assertTrue(name < top("Category"))
        assertTrue(top("Category") < top("Equipment"))
        assertTrue(top("Equipment") < top("What you log"))
        // The Equipment section (EQP-02) lengthens the page past the screen: the rest is reached by scrolling.
        composeRule.onNodeWithText("More options").performScrollTo()
        assertTrue(top("What you log") < top("More options"))
        // "More options" is closed: it says what it holds, and nothing of it is shown.
        composeRule.onNodeWithText("Notes, link, weight unit, rest time").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction() and hasText("Notes")).assertDoesNotExist()
        composeRule.onNodeWithText("Rest time").assertDoesNotExist()
        composeRule.onNodeWithText("Pick one or two").performScrollTo().assertIsDisplayed()
        // The three settings that only matter once it is trained are not on the page.
        composeRule.onNodeWithText("Weight step").assertDoesNotExist()
        composeRule.onNodeWithText("Graph opens on").assertDoesNotExist()
        composeRule.onNodeWithText("Favourite").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Favourite").assertDoesNotExist()
        composeRule.onNodeWithText("Defaults").assertDoesNotExist()
    }

    @Test
    fun `category chips follow the user's order, mark the chosen one and choose on a tap`() {
        harness.show()

        for (name in DEFAULT_CATEGORY_NAMES) composeRule.onNodeWithText(name).assertIsDisplayed()
        assertEquals(
            DEFAULT_CATEGORY_NAMES,
            DEFAULT_CATEGORY_NAMES.sortedBy {
                composeRule.onNodeWithText(it).fetchSemanticsNode().boundsInRoot.let { b ->
                    b.top *
                        1000 +
                        b.left
                }
            },
        )
        composeRule.onNodeWithText("Abs").assertIsSelected()
        composeRule.onNodeWithText("Legs").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Legs").assertIsSelected()
        composeRule.onNodeWithText("Abs").assertIsNotSelected()
        // "New" is the last chip.
        val last = composeRule.onNodeWithContentDescription("New category").fetchSemanticsNode().boundsInRoot
        val triceps = composeRule.onNodeWithText("Triceps").fetchSemanticsNode().boundsInRoot
        assertTrue(last.top > triceps.top || last.left > triceps.left)
    }

    @Test
    fun `the New chip opens the new-category dialog and selects the category it creates`() {
        harness.show()

        composeRule.onNodeWithContentDescription("New category").performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule
            .onNode(
                hasSetTextAction() and hasText("Name") and hasAnyAncestor(isDialog()),
            ).performTextReplacement("Core")
        composeRule.onNode(hasText("Create") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()

        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("Core").assertIsSelected()
        assertEquals(
            DEFAULT_CATEGORY_NAMES.size + 1,
            runBlocking {
                harness.categories
                    .observeCategories()
                    .first()
                    .size
            },
        )
    }

    @Test
    fun `without a category only the New chip is shown, with the add a category first text`() {
        val empty = ExerciseEditorHarness(composeRule, categoryNames = emptyList())
        empty.show()

        composeRule.onNodeWithText("There are no categories. Add a category first.").assertIsDisplayed()
        composeRule.onNodeWithText("New").assertIsDisplayed()
        composeRule.onNodeWithText("Abs").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()
    }

    @Test
    fun `the toggles are checkboxes with a state, 48 dp high, and follow the rule of one or two`() {
        harness.show()

        for (name in listOf("Weight", "Reps", "Distance", "Time")) toggle(name).assertHeightIsAtLeast(48.dp)
        toggle("Weight").assertIsOn().assert(stateDescription("On"))
        toggle("Reps").assertIsOn()
        toggle("Distance").assertIsOff().assert(stateDescription("Off"))
        toggle("Time").assertIsOff()
        toggle("Weight").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))

        // A third turns off the one chosen earlier of the two: weight, reps, then distance leaves reps and distance.
        toggle("Distance").performClick()
        toggle("Weight").assertIsOff()
        toggle("Reps").assertIsOn()
        toggle("Distance").assertIsOn()
        composeRule.onNodeWithText("8 × 5 km").performScrollTo().assertIsDisplayed()

        // The last one on cannot be turned off.
        toggle("Reps").performClick()
        toggle("Distance").performClick()
        toggle("Reps").assertIsOff()
        toggle("Distance").assertIsOn()
    }

    @Test
    fun `the sample set shows the choice in the app's set format`() {
        harness.show()
        composeRule.onNodeWithText("A set will look like").assertIsDisplayed()
        composeRule.onNodeWithText("60 kg × 8").performScrollTo().assertIsDisplayed()

        toggle("Reps").performClick()
        composeRule.onNodeWithText("60 kg").performScrollTo().assertIsDisplayed()
        toggle("Distance").performClick()
        toggle("Weight").performClick()
        composeRule.onNodeWithText("5 km").performScrollTo().assertIsDisplayed()
        toggle("Time").performClick()
        composeRule.onNodeWithText("5 km · 25:00").performScrollTo().assertIsDisplayed()
        toggle("Distance").performClick()
        composeRule.onNodeWithText("25:00").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the sample set is in pounds when the form's weights are`() {
        harness.show()
        // The exercise's own unit, chosen in More options, decides, not the app's.
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNodeWithText("lb").performScrollTo().performClick()
        composeRule.onNodeWithText("135 lb × 8").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("kg").performScrollTo().performClick()
        composeRule.onNodeWithText("60 kg × 8").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `More options opens to notes, link, weight unit and rest time and closes again`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()

        composeRule.onNode(hasSetTextAction() and hasText("Notes")).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction() and hasText("Link")).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight unit").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("App (kg)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rest time").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("App default (2:00)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Notes, link, weight unit, rest time").assertDoesNotExist()

        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNodeWithText("Rest time").assertDoesNotExist()
        composeRule.onNodeWithText("Notes, link, weight unit, rest time").assertIsDisplayed()
    }

    @Test
    fun `the weight unit is only offered while weight is logged`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNodeWithText("Weight unit").performScrollTo().assertIsDisplayed()

        toggle("Weight").performClick()
        composeRule.onNodeWithText("Weight unit").assertDoesNotExist()
        composeRule.onNodeWithText("Rest time").performScrollTo().assertIsDisplayed()
        toggle("Weight").performClick()
        composeRule.onNodeWithText("Weight unit").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `More options opens by itself on a link that is refused`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Link")).performTextReplacement("javascript:alert(1)")
        composeRule.onNodeWithText("More options").performScrollTo().performClick()

        // Closing is refused while the link is wrong: the message stays in view.
        composeRule
            .onNodeWithText("Only web addresses starting with http:// or https:// can be linked.")
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()
    }

    @Test
    fun `the rest time row opens a dialog that sets the time and clears it back to the app default`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNodeWithText("Rest time").performScrollTo().performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        composeRule.onNode(hasContentDescription("Minutes")).performTextReplacement("3")
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertIsEnabled().performClick()
        composeRule.onNodeWithText("3:00").assertIsDisplayed()

        composeRule.onNodeWithText("Rest time").performClick()
        composeRule.onNode(hasContentDescription("Minutes")).performTextReplacement("0")
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).performClick()
        composeRule.onNodeWithText("App default (2:00)").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Rest time").performClick()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        composeRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `a rest time above 30 minutes is refused in its dialog`() {
        harness.show()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNodeWithText("Rest time").performScrollTo().performClick()
        composeRule.onNode(hasContentDescription("Minutes")).performTextReplacement("45")

        composeRule.onNodeWithText("At most 30 minutes.").assertIsDisplayed()
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertIsNotEnabled()
    }

    @Test
    fun `save stores the new exercise with the app's defaults for the three hidden settings`() {
        harness.show()
        harness.nameField().performTextReplacement("Cable Crunch")
        composeRule.onNodeWithText("Legs").performClick()
        toggle("Reps").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.waitForIdle()

        val stored = runBlocking { harness.exercises.getExercise(2) }!!
        assertEquals("Cable Crunch", stored.name)
        assertEquals(6L, stored.categoryId)
        assertEquals(ExerciseType.WEIGHT, stored.type)
        assertNull(stored.weightIncrementKg)
        assertNull(stored.defaultGraph)
        assertFalse(stored.isFavourite)
        assertEquals(ExerciseWeightUnit.APP_DEFAULT, stored.weightUnit)
        assertTrue(harness.finished)
    }

    @Test
    fun `a rotation keeps the toggles, the chip, More options and the typed name`() {
        harness.show()
        harness.nameField().performTextReplacement("Cable Crunch")
        composeRule.onNodeWithText("Legs").performClick()
        toggle("Distance").performClick()
        composeRule.onNodeWithText("More options").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Notes")).performTextReplacement("Exhale")

        harness.restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        harness.nameField().assertTextEquals("Name", "Cable Crunch")
        composeRule.onNodeWithText("Legs").assertIsSelected()
        toggle("Weight").assertIsOff()
        toggle("Reps").assertIsOn()
        toggle("Distance").assertIsOn()
        composeRule.onNode(hasSetTextAction() and hasText("Notes")).assertTextEquals("Notes", "Exhale")
        composeRule.onNodeWithText("Rest time").performScrollTo().assertIsDisplayed()
    }

    // Stateless: the sample in both units

    private fun sample(
        type: ExerciseType,
        unit: UnitSystem,
        expected: String,
    ) {
        composeRule.setContent {
            SetsmithTheme {
                ExerciseEditorScreen(
                    state =
                        ExerciseEditorUiState(
                            isLoading = false,
                            type = type,
                            incrementUnit = unit,
                            measures = ExerciseMeasures.measuresOf(type),
                            categoryId = 1,
                            categories = listOf(EditorCategoryUi(1, "Chest", 0)),
                        ),
                    actions = previewActions,
                )
            }
        }
        composeRule.onNodeWithText(expected).assertIsDisplayed()
    }

    @Test
    fun `the sample of weight and reps in pounds`() =
        sample(ExerciseType.WEIGHT_AND_REPS, UnitSystem.IMPERIAL, "135 lb × 8")

    @Test
    fun `the sample of weight and time in pounds`() =
        sample(ExerciseType.WEIGHT_AND_TIME, UnitSystem.IMPERIAL, "135 lb × 25:00")

    @Test
    fun `the sample of distance and time in kilograms`() =
        sample(ExerciseType.DISTANCE_AND_TIME, UnitSystem.METRIC, "5 km · 25:00")

    @Test
    fun `the sample of reps alone says reps`() = sample(ExerciseType.REPS, UnitSystem.METRIC, "8 reps")

    // The edit page

    @Test
    fun `the edit page shows name, category, what you log, notes, link and Defaults, and the star in the top bar`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))

        harness.nameField().assertTextEquals("Name", "Barbell Squat")
        composeRule.onNodeWithText("Abs").assertIsSelected()
        toggle("Weight").assertIsOn()
        composeRule
            .onNodeWithText(
                "2 sets are logged as Weight and reps. Changing this asks first.",
            ).assertIsDisplayed()
        composeRule.onNodeWithText("A set will look like").assertDoesNotExist()
        composeRule.onNodeWithText("More options").assertDoesNotExist()
        composeRule.onNode(hasSetTextAction() and hasText("Notes")).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction() and hasText("Link")).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Defaults").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight unit").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("App default (kg)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight step").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("App default (2.5 kg)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Rest time").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("App default (2:00)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Graph opens on").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight increment").assertDoesNotExist()
        composeRule.onNodeWithText("Default graph").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Favourite").assertIsDisplayed()
    }

    @Test
    fun `without weight the edit page has no weight unit and no weight step`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))
        toggle("Weight").performClick()
        // Reps alone: the question about the type comes at Save, the rows are already gone.
        composeRule.onNodeWithText("Defaults").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight unit").assertDoesNotExist()
        composeRule.onNodeWithText("Weight step").assertDoesNotExist()
        composeRule.onNodeWithText("Rest time").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the star is filled and says its state, and a tap switches it`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))

        composeRule
            .onNodeWithContentDescription(
                "Favourite",
            ).assert(stateDescription("Off"))
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithContentDescription("Favourite").performClick()
        composeRule.onNodeWithContentDescription("Favourite").assert(stateDescription("On"))
        composeRule.onNodeWithContentDescription("Save").performClick()
        assertTrue(runBlocking { harness.exercises.getExercise(1) }!!.isFavourite)
    }

    @Test
    fun `the weight step dialog sets a step, clears it back to the app's and refuses zero`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))
        composeRule.onNodeWithText("Weight step").performScrollTo().performClick()
        val field = hasSetTextAction() and hasContentDescription("Weight step")
        composeRule.onNode(field).performTextReplacement("0")
        composeRule.onNodeWithText("The step must be above zero.").assertIsDisplayed()
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertIsNotEnabled()

        composeRule.onNode(field).performTextReplacement("1.25")
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).assertIsEnabled().performClick()
        composeRule.onNodeWithText("1.25 kg").assertIsDisplayed()

        composeRule.onNodeWithText("Weight step").performClick()
        composeRule.onNode(field).performTextReplacement("")
        composeRule.onNodeWithText("Empty uses the app's step, 2.5 kg.").assertIsDisplayed()
        composeRule.onNode(hasText("OK") and hasAnyAncestor(isDialog())).performClick()
        composeRule.onNodeWithText("App default (2.5 kg)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the weight unit dialog offers three choices and the question about the logged weights follows at save`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))
        composeRule.onNodeWithText("Weight unit").performScrollTo().performClick()
        composeRule.onNode(isDialog()).assertIsDisplayed()
        val inDialog = hasAnyAncestor(isDialog())
        composeRule.onNode(hasText("App default (kg)") and inDialog).assertIsDisplayed()
        composeRule.onNode(hasText("kg") and inDialog).assertIsDisplayed()
        composeRule.onNode(hasText("lb") and inDialog).performClick()
        composeRule.onNode(isDialog()).assertDoesNotExist()
        composeRule.onNodeWithText("lb").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithText("Show weights in lb?").assertIsDisplayed()
    }

    @Test
    fun `the graph row offers the choices of the type and keeps the chosen one`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))
        composeRule.onNodeWithText("Graph opens on").performScrollTo().performClick()
        composeRule.onNodeWithText("Max weight").performClick()
        composeRule.onNodeWithText("Max weight").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").performClick()
        assertEquals(
            GraphMetric.MAX_WEIGHT,
            runBlocking { harness.exercises.getExercise(1) }!!.defaultGraph,
        )
    }

    @Test
    fun `changing the type of an exercise with sets still asks first, with the same question as before`() {
        harness.show(ExerciseEditorKey(exerciseId = 1))
        toggle("Weight").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithText("Change the type to Reps?").assertIsDisplayed()
        composeRule.onNodeWithText("Weight will be removed from 2 logged sets.", substring = true).assertIsDisplayed()
        composeRule.onNode(hasText("Cancel") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(ExerciseType.WEIGHT_AND_REPS, runBlocking { harness.exercises.getExercise(1) }!!.type)
    }
}
