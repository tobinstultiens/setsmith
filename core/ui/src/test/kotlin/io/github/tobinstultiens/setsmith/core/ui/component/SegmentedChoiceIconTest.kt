package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** A segment can show an icon instead of text, and TalkBack can read another text than the visible one. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SegmentedChoiceIconTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val options = listOf("1m", "3m", "All", "Custom")

    @Test
    fun `an icon segment is a radio button named by its description, and selects like the others`() {
        var selected by mutableStateOf("All")
        composeRule.setContent {
            SetsmithTheme {
                SegmentedChoice(
                    options = options,
                    selected = selected,
                    onSelect = { selected = it },
                    label = { it },
                    icon = { if (it == "Custom") SetsmithIcons.Calendar else null },
                    optionDescription = {
                        when (it) {
                            "Custom" -> "Custom range"
                            "1m" -> "1 month"
                            else -> null
                        }
                    },
                )
            }
        }

        // The icon segment shows no text; the description names it, and a short text keeps its visible label.
        composeRule.onNodeWithText("Custom").assertDoesNotExist()
        val custom = composeRule.onNodeWithContentDescription("Custom range")
        custom.assertIsDisplayed().assertIsNotSelected()
        assertEquals(Role.RadioButton, custom.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertTrue(custom.getUnclippedBoundsInRoot().height >= 48.dp)
        composeRule.onNodeWithContentDescription("1 month").assertIsDisplayed()
        composeRule.onNodeWithText("1m").assertIsDisplayed()

        custom.performClick()
        composeRule.onNodeWithContentDescription("Custom range").assertIsSelected()
        composeRule.onNodeWithText("All").assertIsNotSelected()
    }
}
