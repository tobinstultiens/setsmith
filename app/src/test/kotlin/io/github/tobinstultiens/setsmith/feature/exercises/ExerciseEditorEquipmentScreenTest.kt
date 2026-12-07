package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.navigation.ExerciseEditorKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val KINDS = listOf("Dumbbell", "Barbell", "Machine", "Cable", "Bodyweight", "Kettlebell")
private const val HINT = "Choose every one it can be done with. None chosen: listed under Other."

/** The Equipment section of the exercise editor (EQP-02) on a 360 x 640 dp screen. */
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseEditorEquipmentScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val harness = ExerciseEditorHarness(composeRule)

    private fun chip(name: String) =
        composeRule.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState))

    private fun top(text: String) =
        composeRule
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun `the section sits between Category and What you log`() {
        harness.show()

        composeRule.onNodeWithText("Equipment").assertIsDisplayed()
        assertTrue(top("Category") < top("Equipment"))
        assertTrue(top("Equipment") < top("What you log"))
    }

    @Test
    fun `the six chips are in order, none is chosen and the line stands under them`() {
        harness.show()

        val tops =
            KINDS.map {
                chip(it)
                    .assertIsDisplayed()
                    .assertIsOff()
                    .fetchSemanticsNode()
                    .boundsInRoot
            }
        for ((before, after) in tops.zipWithNext()) {
            assertTrue(
                "in reading order",
                after.top > before.top || (after.top == before.top && after.left > before.right),
            )
        }
        val hint =
            composeRule
                .onNodeWithText(HINT)
                .assertIsDisplayed()
                .fetchSemanticsNode()
                .boundsInRoot
        assertTrue(hint.top >= tops.maxOf { it.bottom })
        assertTrue(hint.bottom <= top("What you log"))
    }

    @Test
    fun `two kinds chosen and saved are stored`() {
        harness.show()

        harness.nameField().performTextInput("Goblet Squat")
        chip("Kettlebell").performClick().assertIsOn()
        chip("Dumbbell").performClick().assertIsOn()
        composeRule.onNodeWithContentDescription("Save").performClick()

        assertEquals(
            setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL),
            runBlocking { harness.exercises.getExercise(2) }!!.equipment,
        )
    }

    @Test
    fun `a stored choice is shown when editing and a changed one survives a rotation`() {
        val id =
            runBlocking {
                harness.exercises.addExercise(
                    harness.squat.copy(id = 0, name = "Row", equipment = setOf(Equipment.BARBELL)),
                )
            }
        harness.show(ExerciseEditorKey(exerciseId = id))

        chip("Barbell").assertIsOn()
        chip("Cable").performClick().assertIsOn()

        harness.restoration.emulateSavedInstanceStateRestore()

        chip("Barbell").assertIsOn()
        chip("Cable").assertIsOn()
        chip("Dumbbell").assertIsOff()
    }

    @Test
    fun `TalkBack reads the group as Equipment and each chip with its name and state`() {
        harness.show()
        chip("Cable").performClick()

        composeRule.onNode(hasContentDescription("Equipment")).assertIsDisplayed()
        chip("Cable").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
        chip("Machine").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not selected"))
        for (kind in KINDS) chip(kind).assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp", fontScale = 1.3f)
    fun `at font scale 1_3 the chips wrap and no name is cut`() {
        harness.show()

        for (kind in KINDS) {
            val node = chip(kind).performScrollTo().assertIsDisplayed()
            val bounds = node.fetchSemanticsNode().boundsInRoot
            assertTrue("$kind starts at ${bounds.left}", bounds.left >= 0f)
            assertTrue("$kind ends at ${bounds.right}", bounds.right <= 360 * composeRule.density.density)
            val results = mutableListOf<TextLayoutResult>()
            val action = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action
            check(action != null && action(results)) { "no text layout" }
            assertEquals(kind, 1, results.first().lineCount)
        }
        composeRule.onNodeWithText(HINT).performScrollTo().assertIsDisplayed()
    }
}
