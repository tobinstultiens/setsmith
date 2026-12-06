package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The extra icon actions of a form's top bar (UI-14): before Save, with an optional state for TalkBack. */
@RunWith(RobolectricTestRunner::class)
class FormTopBarExtraActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val calls = mutableListOf<String>()

    private fun show(stateDescription: String?) {
        composeRule.setContent {
            SetsmithTheme {
                FormTopBar(
                    title = "Edit exercise",
                    onBack = {},
                    onSave = { calls += "save" },
                    extraActions =
                        listOf(
                            TopBarAction(
                                icon = SetsmithIcons.StarOutline,
                                description = "Favourite",
                                stateDescription = stateDescription,
                                onClick = { calls += "star" },
                            ),
                        ),
                )
            }
        }
    }

    @Test
    fun `an extra action sits before Save, does its own thing and says its state`() {
        show("Off")

        val star = composeRule.onNodeWithContentDescription("Favourite")
        star
            .assertIsEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off"))
        val save = composeRule.onNodeWithContentDescription("Save")
        assertTrue(
            star.fetchSemanticsNode().boundsInRoot.right <= save.fetchSemanticsNode().boundsInRoot.left,
        )

        star.performClick()
        save.performClick()
        assertEquals(listOf("star", "save"), calls)
    }

    @Test
    fun `an action without a state says none`() {
        show(null)

        composeRule
            .onNodeWithContentDescription("Favourite")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }
}
