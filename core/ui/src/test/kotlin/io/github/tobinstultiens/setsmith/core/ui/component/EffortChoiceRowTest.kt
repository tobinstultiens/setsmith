package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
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

/** The effort row (EFF-02) on its own: one choice or none, tap to clear, 48 dp choices and its TalkBack semantics. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class EffortChoiceRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var selected by mutableStateOf<Effort?>(null)
    private val calls = mutableListOf<Effort?>()

    private fun show() {
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(360.dp)) {
                    EffortChoiceRow(
                        label = "Effort",
                        selected = selected,
                        onSelect = {
                            calls += it
                            selected = it
                        },
                        groupDescription = GROUP,
                    )
                }
            }
        }
    }

    private fun choice(value: Int) =
        composeRule.onNode(hasText(value.toString()) and hasAnyAncestor(hasContentDescription(GROUP)))

    @Test
    fun `a tap chooses, a tap on another moves the choice, a tap on the chosen one clears it`() {
        show()
        for (value in 6..10) choice(value).assertIsNotSelected()

        choice(7).performClick()
        choice(7).assertIsSelected()
        choice(10).performClick()
        choice(10).assertIsSelected()
        choice(7).assertIsNotSelected()
        choice(10).performClick()

        assertEquals(listOf(Effort.of(7), Effort.of(10), null), calls)
        for (value in 6..10) choice(value).assertIsNotSelected()
    }

    @Test
    fun `five choices of at least 48 dp in order 6 to 10, at the end of the row after the label`() {
        show()

        val label = composeRule.onNodeWithText("Effort").getUnclippedBoundsInRoot()
        val choices = (6..10).map { choice(it).getUnclippedBoundsInRoot() }
        assertEquals(choices.sortedBy { it.left }, choices)
        for (each in choices) assertTrue("choice $each under 48 dp", each.width >= 48.dp && each.height >= 48.dp)
        assertTrue("label $label runs into ${choices.first()}", label.right <= choices.first().left)
        assertEquals(344f, choices.last().right.value, 1f)
    }

    @Test
    fun `TalkBack reads a group named by the description, each choice with its state and a click, the label not`() {
        selected = Effort.of(8)
        show()

        val group = composeRule.onNodeWithContentDescription(GROUP).fetchSemanticsNode().config
        assertTrue(group.contains(SemanticsProperties.SelectableGroup))
        assertTrue(
            composeRule.onNodeWithText("Effort").fetchSemanticsNode().config.contains(
                SemanticsProperties.HideFromAccessibility,
            ),
        )
        for (value in 6..10) {
            choice(value).assertHasClickAction()
            val config = choice(value).fetchSemanticsNode().config
            assertFalse("$value has a role", config.contains(SemanticsProperties.Role))
        }
        choice(8).assertIsSelected()
    }

    private companion object {
        const val GROUP = "Effort, 6 to 10"
    }
}
