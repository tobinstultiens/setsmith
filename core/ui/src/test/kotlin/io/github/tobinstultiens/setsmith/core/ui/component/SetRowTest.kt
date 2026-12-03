package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SetRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the trophy, checkbox and comment icon all fit on a narrow row`() {
        composeRule.setContent {
            SetsmithTheme {
                SetRow(
                    number = 12,
                    summary = "122.5 kg x 10",
                    onClick = {},
                    modifier = Modifier.width(320.dp),
                    isPersonalRecord = true,
                    onCommentClick = {},
                    isCompleted = true,
                    onCompletedChange = {},
                )
            }
        }

        val summary = composeRule.onNodeWithText("122.5 kg x 10", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val trophy =
            composeRule
                .onNodeWithContentDescription(
                    "Personal record",
                    useUnmergedTree = true,
                ).getUnclippedBoundsInRoot()
        val checkbox = composeRule.onNodeWithContentDescription("Mark set 12 complete").getUnclippedBoundsInRoot()
        val comment = composeRule.onNodeWithContentDescription("Add comment").getUnclippedBoundsInRoot()

        // Side by side without overlapping, inside the row.
        assertTrue(summary.right <= trophy.left)
        assertTrue(trophy.right <= checkbox.left)
        assertTrue(checkbox.right <= comment.left)
        assertTrue(comment.right <= 320.dp)
    }
}
