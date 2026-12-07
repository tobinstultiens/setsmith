package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The effort chip on a stepper's label line (EFF-07) on its own: the label note after the label, the chip at the end
 * (mirrored right to left), a "Try" chip before it, and its pop-up of the shared [EffortChoices].
 */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class EffortChipTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var selected by mutableStateOf<Effort?>(null)
    private val calls = mutableListOf<Effort?>()

    private fun show(
        direction: LayoutDirection = LayoutDirection.Ltr,
        tryChip: Boolean = false,
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                SetsmithTheme {
                    Box(Modifier.width(360.dp)) {
                        LargeNumberStepper(
                            value = 10.0,
                            onValueChange = {},
                            increment = 1.0,
                            label = "Reps",
                            labelNote = "target 8–12",
                            chip = if (tryChip) LabelChip("Try 62.5 kg", "Suggested weight 62.5 kg", {}) else null,
                            effortChip =
                                EffortChip(
                                    text = selected?.let { "Effort ${it.value}" } ?: "Effort",
                                    description = "Effort chip",
                                    openLabel = "open the choices",
                                    selected = selected,
                                    target = Effort.of(8),
                                    groupDescription = GROUP,
                                    onSelect = {
                                        calls += it
                                        selected = it
                                    },
                                ),
                        )
                    }
                }
            }
        }
    }

    private fun SemanticsNodeInteraction.bounds(): DpRect = getBoundsInRoot()

    private fun chip() = composeRule.onNodeWithContentDescription("Effort chip")

    @Test
    fun `the label note follows the label and the chip ends the line`() {
        show()
        val label = composeRule.onNodeWithText("Reps").bounds()
        val note = composeRule.onNodeWithText("target 8–12").bounds()
        val chip = chip().bounds()
        assertEquals("note 8 dp after the label", 8f, (note.left - label.right).value, 1f)
        assertEquals("label at the start", 16f, label.left.value, 1f)
        assertEquals("chip at the end", 344f, chip.right.value, 1f)
    }

    @Test
    fun `right to left the label stands at the right and the chip at the left`() {
        show(LayoutDirection.Rtl)
        val label = composeRule.onNodeWithText("Reps").bounds()
        val note = composeRule.onNodeWithText("target 8–12").bounds()
        assertEquals("label at the start", 344f, label.right.value, 1f)
        assertTrue("note after the label", note.right <= label.left)
        assertEquals("chip at the end", 16f, chip().bounds().left.value, 1f)
    }

    @Test
    fun `a Try chip stands before the effort chip`() {
        show(tryChip = true)
        val tryChip = composeRule.onNodeWithContentDescription("Suggested weight 62.5 kg").bounds()
        assertTrue("Try before the effort chip", tryChip.right <= chip().bounds().left)
    }

    @Test
    fun `the pop-up holds the shared choices, a choice is reported and closes it`() {
        show()
        chip().performClick()
        composeRule.onNodeWithContentDescription(GROUP).assertExists()
        composeRule.onNode(hasText("7") and hasAnyAncestor(hasContentDescription(GROUP))).performClick()
        assertEquals(listOf(Effort.of(7)), calls)
        composeRule.onNodeWithContentDescription(GROUP).assertDoesNotExist()
        composeRule.onNodeWithText("Effort 7", useUnmergedTree = true).assertExists()

        chip().performClick()
        composeRule.onNode(hasText("7") and hasAnyAncestor(hasContentDescription(GROUP))).performClick()
        assertEquals(listOf(Effort.of(7), null), calls)
    }

    private companion object {
        const val GROUP = "Effort, 6 to 10"
    }
}
