package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SectionHeaderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `an action sits on the heading's line, centred on the title and inside the header`() {
        composeRule.setContent {
            SetsmithTheme {
                SectionHeader(
                    title = "Sets",
                    modifier = Modifier.testTag("header"),
                    action = { TextButton(onClick = {}) { Text("Reorder") } },
                )
            }
        }

        val header = composeRule.onNodeWithTag("header").getUnclippedBoundsInRoot()
        val title = composeRule.onNodeWithText("Sets").getUnclippedBoundsInRoot()
        val action = composeRule.onNodeWithText("Reorder", useUnmergedTree = true).getUnclippedBoundsInRoot()

        // Same vertical centre (within a pixel's worth), the action after the title, both above the divider line.
        val titleCentre = (title.top + title.bottom) / 2
        val actionCentre = (action.top + action.bottom) / 2
        assertEquals(titleCentre.value, actionCentre.value, 1f)
        assertTrue(title.right <= action.left)
        assertTrue(action.bottom < header.bottom - 0.5.dp)
        composeRule.onNodeWithText("Sets").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
