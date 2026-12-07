package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class FormComponentsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the form top bar saves with the check, and the menu items run their action`() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            SetsmithTheme {
                FormTopBar(
                    title = "Edit exercise",
                    onBack = { calls += "back" },
                    onSave = { calls += "save" },
                    menu = listOf(FormMenuItem("Delete", { calls += "delete" }, destructive = true)),
                )
            }
        }

        composeRule.onNodeWithText("Edit exercise").assertExists()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithContentDescription("Save").performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Delete").performClick()

        assertEquals(listOf("back", "save", "delete"), calls)
    }

    @Test
    fun `a disabled Save and a disabled menu item do nothing`() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            SetsmithTheme {
                FormTopBar(
                    title = "New",
                    onBack = {},
                    onSave = { calls += "save" },
                    saveEnabled = false,
                    menu = listOf(FormMenuItem("Save and new", { calls += "saveAndNew" }, enabled = false)),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled().performClick()
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Save and new").assertIsNotEnabled().performClick()

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `a form dialog has the same top bar and its content`() {
        var saved = false
        var dismissed = false
        composeRule.setContent {
            SetsmithTheme {
                FormDialog(title = "Add plate", onDismiss = { dismissed = true }, onSave = { saved = true }) {
                    Text("Fields")
                }
            }
        }

        composeRule.onNodeWithText("Fields").assertExists()
        composeRule.onNodeWithContentDescription("Save").assertIsEnabled().performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(true, saved)
        assertEquals(true, dismissed)
    }

    @Test
    fun `a number field shows its label above and its unit after the number, and reports what is typed`() {
        var value by mutableStateOf<Double?>(81.5)
        composeRule.setContent {
            SetsmithTheme {
                NumberField(value = value, onValueChange = { value = it }, label = "Value", unit = "kg")
            }
        }

        composeRule.onNodeWithText("Value").assertExists()
        composeRule.onNodeWithText("kg").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.waitForIdle()
        assertNull(value)
        composeRule.onNode(hasSetTextAction()).performTextInput("2.25")
        composeRule.waitForIdle()
        assertEquals(2.25, value!!, 0.0)
    }

    @Test
    fun `a number field that may not be blank reports zero when emptied`() {
        var value by mutableStateOf<Double?>(5.0)
        composeRule.setContent {
            SetsmithTheme {
                NumberField(value = value, onValueChange = { value = it }, label = "Weight", blankAllowed = false)
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.waitForIdle()

        assertEquals(0.0, value!!, 0.0)
    }

    @Test
    fun `a whole number field takes no decimal separator and rewrites nothing`() {
        var value by mutableStateOf<Double?>(null)
        composeRule.setContent {
            SetsmithTheme {
                NumberField(value = value, onValueChange = { value = it }, label = "Quantity", wholeNumber = true)
            }
        }
        composeRule.onNode(hasSetTextAction()).performTextInput("2.5")
        composeRule.waitForIdle()

        assertEquals(25.0, value!!, 0.0)
        composeRule.onNode(hasText("25")).assertExists()
    }

    @Test
    fun `a number field without a label draws none and is announced by its accessibility label`() {
        composeRule.setContent {
            SetsmithTheme {
                NumberField(
                    value = 20.0,
                    onValueChange = {},
                    label = null,
                    accessibilityLabel = "Default bar weight",
                    unit = "kg",
                )
            }
        }

        composeRule.onNodeWithContentDescription("Default bar weight").assertExists()
        composeRule.onNodeWithText("Default bar weight").assertDoesNotExist()
        composeRule.onNodeWithText("kg").assertExists()
    }
}
