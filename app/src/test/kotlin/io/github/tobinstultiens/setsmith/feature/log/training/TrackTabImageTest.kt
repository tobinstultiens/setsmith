package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The colours of the Track tab need real bitmaps, so Robolectric runs this with native graphics. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp")
@RunWith(RobolectricTestRunner::class)
class TrackTabImageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var primaryContainer = 0
    private var surface = 0
    private var error = 0
    private var outlineVariant = 0

    private fun show(
        mode: ThemeMode,
        selected: Long?,
    ) {
        composeRule.setContent {
            SetsmithTheme(themeMode = mode) {
                primaryContainer = MaterialTheme.colorScheme.primaryContainer.toArgb()
                surface = MaterialTheme.colorScheme.surface.toArgb()
                error = MaterialTheme.colorScheme.error.toArgb()
                TrackTabScreen(trackState(ExerciseType.WEIGHT_AND_REPS, benchSets(4), selected))
            }
        }
    }

    /** The colour of the row's own background, in the lower middle where there is no text or icon. */
    private fun backgroundOf(number: Int): Int {
        val set = benchSets(4)[number - 1]
        val weight = if (set.weightKg % 1.0 == 0.0) set.weightKg.toInt().toString() else set.weightKg.toString()
        val image = composeRule.onNodeWithContentDescription("$number, $weight kg, ${set.reps} reps").captureToImage()
        return image.toPixelMap()[image.width / 2, image.height - 2].toArgb()
    }

    @Test
    fun `the selected set is tinted with the accent container in light, the others are not`() =
        checkSelection(ThemeMode.LIGHT)

    @Test
    fun `the selected set is tinted with the accent container in dark, the others are not`() =
        checkSelection(ThemeMode.DARK)

    private fun checkSelection(mode: ThemeMode) {
        show(mode, selected = 2)
        assertNotEquals(surface, primaryContainer)
        assertEquals("selected, $mode", primaryContainer, backgroundOf(2))
        assertEquals("not selected, $mode", surface, backgroundOf(1))
    }

    @Test
    fun `the divider under a set row is drawn in the divider colour in light`() = checkDivider(ThemeMode.LIGHT)

    @Test
    fun `the divider under a set row is drawn in the divider colour in dark`() = checkDivider(ThemeMode.DARK)

    private fun checkDivider(mode: ThemeMode) {
        composeRule.setContent {
            SetsmithTheme(themeMode = mode) {
                outlineVariant = MaterialTheme.colorScheme.outlineVariant.toArgb()
                surface = MaterialTheme.colorScheme.surface.toArgb()
                TrackTabScreen(trackState(ExerciseType.WEIGHT_AND_REPS, benchSets(4)))
            }
        }
        val density = composeRule.density.density
        val first = composeRule.onNodeWithContentDescription("1, 57.5 kg, 9 reps")
        val bottom = first.getUnclippedBoundsInRoot().bottom
        val image = composeRule.onRoot().captureToImage()
        val pixels = image.toPixelMap()
        assertEquals(
            "divider, $mode",
            outlineVariant,
            pixels[image.width / 2, (bottom.value * density).toInt()].toArgb(),
        )
        assertEquals("row, $mode", surface, pixels[image.width / 2, ((bottom.value - 2) * density).toInt()].toArgb())
    }

    @Test
    fun `delete is filled with the error colour while a set is selected`() {
        show(ThemeMode.LIGHT, selected = 2)
        val image = composeRule.onNodeWithText("Delete").captureToImage()
        // Near the button's left edge, inside its rounded shape and clear of the label.
        assertEquals(error, image.toPixelMap()[image.width / 8, image.height / 2].toArgb())
    }
}
