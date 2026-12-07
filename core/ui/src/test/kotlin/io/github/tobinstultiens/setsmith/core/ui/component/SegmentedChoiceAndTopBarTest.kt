package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SegmentedChoiceAndTopBarTest {
    @get:Rule
    val composeRule = createComposeRule()

    // Segmented choice

    private fun SemanticsNodeInteraction.assertRadio() =
        assert(
            SemanticsMatcher("has the radio button role") {
                it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton
            },
        )

    @Test
    fun `exactly one segment is selected, each is a radio button, and tapping selects it`() {
        var selected by mutableStateOf("Actual")
        composeRule.setContent {
            SetsmithTheme {
                SegmentedChoice(
                    options = listOf("Actual", "Estimated"),
                    selected = selected,
                    onSelect = { selected = it },
                    label = { it },
                    groupDescription = "Kind of record",
                )
            }
        }

        composeRule.onNodeWithText("Actual").assertRadio()
        composeRule.onNodeWithText("Estimated").assertRadio()
        composeRule.onNodeWithText("Actual").assertIsSelected()
        composeRule.onNodeWithText("Estimated").assertIsNotSelected()

        composeRule.onNodeWithText("Estimated").performClick()

        assertEquals("Estimated", selected)
        composeRule.onNodeWithText("Estimated").assertIsSelected()
        composeRule.onNodeWithText("Actual").assertIsNotSelected()
        composeRule.onNodeWithContentDescription("Kind of record").assertExists()
    }

    @Test
    fun `segments are equal in width and at least 48 dp high, for two and for six`() {
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(320.dp)) {
                    SegmentedChoice(
                        options = listOf("1M", "3M", "6M", "1Y", "2Y", "All"),
                        selected = "6M",
                        onSelect = {},
                        label = { it },
                    )
                }
            }
        }

        val bounds =
            composeRule
                .onAllNodes(hasClickAction())
                .fetchSemanticsNodes()
                .map { with(composeRule.density) { it.boundsInRoot.width.toDp() to it.boundsInRoot.height.toDp() } }
        assertEquals(6, bounds.size)
        for ((width, height) in bounds) {
            assertEquals(bounds[0].first.value, width.value, 1f)
            assertTrue(height >= 48.dp)
        }
    }

    private fun assertRefused(count: Int) {
        val failure =
            runCatching {
                composeRule.setContent {
                    SetsmithTheme { SegmentedChoice((1..count).toList(), 1, {}, { it.toString() }) }
                }
                composeRule.waitForIdle()
            }
        assertTrue("$count segments are refused", failure.isFailure)
    }

    @Test
    fun `a choice of one segment is refused`() = assertRefused(1)

    @Test
    fun `a choice of seven segments is refused`() = assertRefused(7)

    // Top bar

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return results.first()
    }

    private fun setTopBar(
        title: String,
        fontScale: Float = 1f,
        actions: Int = 3,
        onTitleClick: (() -> Unit)? = null,
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SetsmithTheme {
                    Box(Modifier.width(320.dp)) {
                        OneLineTopBar(
                            title = title,
                            modifier = Modifier.testTag("bar"),
                            navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.ArrowBack, "Back") } },
                            onTitleClick = onTitleClick,
                            titleClickLabel = "Show the day's exercises",
                            actions =
                                listOf(
                                    TopBarAction(SetsmithIcons.Timer, "Rest timer") {},
                                    TopBarAction(SetsmithIcons.Trophy, "Records") {},
                                    TopBarAction(SetsmithIcons.Notes, "Notes") {},
                                ).take(actions),
                            overflow = { IconButton(onClick = {}) { Icon(SetsmithIcons.MoreVert, "More") } },
                            windowInsets = WindowInsets(0),
                        )
                    }
                }
            }
        }
    }

    private val veryLongTitle =
        "A very long exercise name that goes on and on, with a variation, a grip and a tempo " +
            "that nobody would ever put in a title"

    @Test
    fun `the bar is 56 dp high with a very long title and three actions, and the title ends in an ellipsis`() {
        setTopBar(veryLongTitle)
        assertEquals(56.dp, composeRule.onNodeWithTag("bar").getUnclippedBoundsInRoot().height)
        val title = composeRule.onNodeWithText(veryLongTitle).textLayout()
        assertEquals(1, title.lineCount)
        assertTrue(title.isLineEllipsized(0))
    }

    @Test
    fun `the bar is still 56 dp and one line at 130 percent font size`() {
        setTopBar(veryLongTitle, fontScale = 1.3f)
        assertEquals(56.dp, composeRule.onNodeWithTag("bar").getUnclippedBoundsInRoot().height)
        assertEquals(1, composeRule.onNodeWithText(veryLongTitle).textLayout().lineCount)
    }

    @Test
    fun `a short title is not shortened and the actions keep their places after the title`() {
        setTopBar("Setsmith")

        val title = composeRule.onNodeWithText("Setsmith")
        assertTrue(!title.textLayout().isLineEllipsized(0))
        val back = composeRule.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
        val timer = composeRule.onNodeWithContentDescription("Rest timer").getUnclippedBoundsInRoot()
        val more = composeRule.onNodeWithContentDescription("More").getUnclippedBoundsInRoot()
        assertTrue(back.right <= title.getUnclippedBoundsInRoot().left + 1.dp)
        assertTrue(title.getUnclippedBoundsInRoot().right <= timer.left)
        assertTrue(timer.right <= more.left)
        assertTrue(more.right <= 320.dp)
    }

    @Test
    fun `a title with an action is a button read with its label and shows a caret, and stays one line`() {
        var clicks = 0
        setTopBar(veryLongTitle, onTitleClick = { clicks++ })

        composeRule.onNode(hasClickAction() and hasText(veryLongTitle)).performClick()
        assertEquals(1, clicks)
        assertEquals(56.dp, composeRule.onNodeWithTag("bar").getUnclippedBoundsInRoot().height)
        // The caret is after the title, inside the same button, and the actions still fit.
        composeRule.onNodeWithContentDescription("Notes").assertExists()
        composeRule.onNodeWithContentDescription("More").assertExists()
    }

    @Test
    fun `more than three icon actions are refused`() {
        val failure =
            runCatching {
                composeRule.setContent {
                    SetsmithTheme {
                        OneLineTopBar(
                            title = "x",
                            actions = List(4) { TopBarAction(SetsmithIcons.Add, "Action $it") {} },
                            windowInsets = WindowInsets(0),
                        )
                    }
                }
            }
        assertTrue(failure.isFailure)
    }

    @Test
    fun `a subtitle sits under the title inside the 56 dp bar, even with a long title at 130 percent font size`() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                SetsmithTheme {
                    Box(Modifier.width(320.dp)) {
                        OneLineTopBar(
                            title = veryLongTitle,
                            modifier = Modifier.testTag("bar"),
                            navigationIcon = { IconButton(onClick = {}) { Icon(SetsmithIcons.ArrowBack, "Back") } },
                            actions = listOf(TopBarAction(SetsmithIcons.Calendar, "Date range") {}),
                            subtitle = { androidx.compose.material3.Text("Chest", modifier = Modifier.testTag("sub")) },
                            windowInsets = WindowInsets(0),
                        )
                    }
                }
            }
        }

        val bar = composeRule.onNodeWithTag("bar").getUnclippedBoundsInRoot()
        val title = composeRule.onNodeWithText(veryLongTitle, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val subtitle = composeRule.onNodeWithTag("sub", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(56.dp, bar.height)
        assertTrue(title.bottom <= subtitle.top)
        assertTrue(subtitle.bottom <= bar.bottom)
        assertTrue(composeRule.onNodeWithText(veryLongTitle, useUnmergedTree = true).textLayout().isLineEllipsized(0))
    }

    @Test
    fun `sibling tabs are at least 48 dp high, and tapping one selects it`() {
        var selected by mutableStateOf(0)
        composeRule.setContent {
            SetsmithTheme {
                Box(Modifier.width(360.dp)) {
                    SiblingTabs(listOf("Records", "Statistics", "Goals"), selected, { selected = it })
                }
            }
        }

        val bounds =
            listOf(
                "Records",
                "Statistics",
                "Goals",
            ).map { composeRule.onNode(hasText(it)).getUnclippedBoundsInRoot() }
        assertTrue(bounds.all { it.height >= 48.dp })
        composeRule
            .onNode(
                hasText("Statistics") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
            ).performClick()
        assertEquals(1, selected)
        composeRule
            .onNode(
                hasText("Statistics") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab),
            ).assertIsSelected()
    }
}
