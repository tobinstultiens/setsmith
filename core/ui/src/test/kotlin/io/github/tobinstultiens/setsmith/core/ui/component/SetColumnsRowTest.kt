package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.format.RangeFormats
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnFormatter
import io.github.tobinstultiens.setsmith.core.ui.format.SetValueFormat
import io.github.tobinstultiens.setsmith.core.ui.format.UnitLabels
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

/** Native graphics, so text has the width and height of a real font and the width tests mean something. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SetColumnsRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val formatter =
        SetColumnFormatter(
            SetValueFormat(UnitSystem.METRIC, Locale.US, UnitLabels("kg", "lb", "m", "km", "mi", "ft", "reps")),
            blank = "–",
            ranges = RangeFormats("%1\$d–%2\$d", "%1\$d to %2\$d"),
        )

    private fun set(
        weightKg: Double = 62.5,
        reps: Int = 8,
        seconds: Long = 1500,
    ) = WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 12, 4),
        weightKg = weightKg,
        reps = reps,
        distanceMetres = 5000.0,
        distanceUnit = DistanceUnit.KILOMETRES,
        durationSeconds = seconds,
    )

    private fun columns(
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        set: WorkoutSet = set(),
    ) = formatter.format(SetColumns.of(set, type))

    private fun widths(type: ExerciseType = ExerciseType.WEIGHT_AND_REPS) = SetColumnWidths.of(SetColumns.kindsOf(type))

    @Composable
    private fun Row(
        modifier: Modifier = Modifier,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
        height: SetColumnsHeight = SetColumnsHeight.Touch,
        number: Int? = 4,
        comment: String? = null,
        showComment: Boolean = false,
        isPersonalRecord: Boolean = false,
        isSelected: Boolean = false,
        isError: Boolean = false,
        onClick: (() -> Unit)? = {},
        onLongClick: (() -> Unit)? = null,
        onCommentClick: (() -> Unit)? = null,
        onRecordClick: (() -> Unit)? = null,
        onCompletedChange: ((Boolean) -> Unit)? = null,
        trailing: (@Composable () -> Unit)? = null,
        contentModifier: Modifier = Modifier,
        set: WorkoutSet = set(),
        effort: Effort? = null,
        effortColumn: Boolean = effort != null,
    ) {
        SetColumnsRow(
            texts = columns(type, set),
            widths = widths(type).withEffort(effortColumn),
            effort = effort,
            modifier = modifier,
            height = height,
            number = number,
            comment = comment,
            showComment = showComment,
            isPersonalRecord = isPersonalRecord,
            isSelected = isSelected,
            isError = isError,
            onClick = onClick,
            onLongClick = onLongClick,
            onCommentClick = onCommentClick,
            onRecordClick = onRecordClick,
            recordClickLabel = "Record history for 8 reps",
            onCompletedChange = onCompletedChange,
            trailing = trailing,
            contentModifier = contentModifier,
        )
    }

    private fun content(block: @Composable () -> Unit) = composeRule.setContent { SetsmithTheme { block() } }

    @Test
    fun `a dense row is 32 dp high, not tappable and read as one item`() {
        content { Row(height = SetColumnsHeight.Dense, comment = "Felt heavy", isPersonalRecord = true) }

        val row = composeRule.onNodeWithContentDescription("4, 62.5 kg, 8 reps, Felt heavy, Personal record")
        row.assertHasNoClickAction()
        assertEquals(32.dp, row.getUnclippedBoundsInRoot().height)
    }

    @Test
    fun `an effort shows as @8 after the values and before the record mark, read as effort 8 (EFF-02)`() {
        content {
            Box(Modifier.width(360.dp)) {
                Row(isPersonalRecord = true, comment = "Felt heavy", effort = Effort.of(8), onRecordClick = {})
            }
        }

        composeRule
            .onNodeWithContentDescription("4, 62.5 kg, 8 reps, effort 8, Felt heavy, Personal record")
            .assertExists()
        val reps = composeRule.onNodeWithText("reps", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val mark = composeRule.onNodeWithText("@8", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val record =
            composeRule.onNodeWithContentDescription("Record history for 8 reps").getUnclippedBoundsInRoot()
        assertTrue("after the reps", mark.left >= reps.right)
        assertTrue("before the record mark", mark.right <= record.left)
    }

    @Test
    fun `without the effort column no effort is shown, and rows of one list line up with and without one`() {
        content {
            Column(Modifier.width(360.dp)) {
                Row(modifier = Modifier.testTag("none"), effort = Effort.of(9), effortColumn = false, number = 1)
                Row(modifier = Modifier.testTag("a"), effortColumn = true, number = 2)
                Row(modifier = Modifier.testTag("b"), effort = Effort.of(10), number = 3)
            }
        }

        composeRule.onNodeWithText("@9", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("1, 62.5 kg, 8 reps").assertExists()

        fun left(
            tag: String,
            unit: String,
        ) = composeRule
            .onNode(hasText(unit) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
            .left
        assertEquals(left("a", "kg"), left("b", "kg"))
        assertEquals(left("a", "reps"), left("b", "reps"))
    }

    @Test
    fun `a touch row is 48 dp high, tappable and read as one item`() {
        var clicks = 0
        content { Row(onClick = { clicks++ }, isPersonalRecord = true, comment = "Felt heavy") }

        val row = composeRule.onNodeWithContentDescription("4, 62.5 kg, 8 reps, Felt heavy, Personal record")
        row.assertHasClickAction()
        assertTrue(row.getUnclippedBoundsInRoot().height >= 48.dp)
        row.performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `the description of a row without a number or a record leaves them out`() {
        content { Row(number = null, type = ExerciseType.TIME) }

        composeRule.onNodeWithContentDescription("25:00").assertExists()
    }

    @Test
    fun `the comment marker, record mark and checkbox are own 48 dp targets that do not select the row`() {
        var rowClicks = 0
        var comments = 0
        var records = 0
        var completed = false
        content {
            Row(
                onClick = { rowClicks++ },
                comment = "Felt heavy",
                isPersonalRecord = true,
                onCommentClick = { comments++ },
                onRecordClick = { records++ },
                onCompletedChange = { completed = it },
            )
        }

        val comment = composeRule.onNodeWithContentDescription("Edit comment")
        val record = composeRule.onNodeWithContentDescription("Record history for 8 reps")
        val checkbox = composeRule.onNodeWithContentDescription("Mark set 4 complete")
        for (target in listOf(comment, record, checkbox)) {
            val touch = target.fetchSemanticsNode().touchBoundsInRoot
            with(composeRule.density) {
                assertTrue(touch.width.toDp() >= 48.dp)
                assertTrue(touch.height.toDp() >= 48.dp)
            }
        }

        comment.performClick()
        record.performClick()
        checkbox.performClick()

        assertEquals(1, comments)
        assertEquals(1, records)
        assertTrue(completed)
        assertEquals(0, rowClicks)
    }

    @Test
    fun `without a comment the marker is an outline button named Add comment, at the start of the row`() {
        content { Row(onCommentClick = {}) }

        val marker = composeRule.onNodeWithContentDescription("Add comment").fetchSemanticsNode().touchBoundsInRoot
        val value = composeRule.onNodeWithText("62.5", useUnmergedTree = true).getUnclippedBoundsInRoot()
        with(composeRule.density) {
            assertTrue(marker.right.toDp() <= value.left)
            assertEquals(0f, marker.left, 0f)
        }
    }

    @Test
    fun `a record without a record action is a plain mark inside the row`() {
        content { Row(isPersonalRecord = true) }

        composeRule.onNodeWithContentDescription("4, 62.5 kg, 8 reps, Personal record").assertExists()
        composeRule.onNodeWithContentDescription("Record history for 8 reps").assertDoesNotExist()
    }

    @Test
    fun `selected is part of the semantics`() {
        var selected by mutableStateOf(true)
        content { Row(isSelected = selected) }

        val row = composeRule.onNodeWithContentDescription("4, 62.5 kg, 8 reps")
        row.assertIsSelected()
        composeRule.runOnIdle { selected = false }
        row.assertIsNotSelected()
    }

    @Test
    fun `the comment text is under the row only when asked for, and an error row says what is wrong`() {
        content {
            Column {
                Row(comment = "Felt heavy", modifier = Modifier.testTag("hidden"))
                Row(
                    comment = "Weight is missing",
                    showComment = true,
                    isError = true,
                    modifier = Modifier.testTag("shown"),
                )
            }
        }

        composeRule.onNodeWithText("Felt heavy").assertDoesNotExist()
        composeRule.onNodeWithText("Weight is missing").assertExists()
        // The text is under the values, not beside them.
        val value = composeRule.onNode(hasText("62.5") and hasAnyAncestor(hasTestTag("shown")), useUnmergedTree = true)
        val missing = composeRule.onNodeWithText("Weight is missing", useUnmergedTree = true)
        assertTrue(value.getUnclippedBoundsInRoot().bottom <= missing.getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `with a comment text the marker, the number, the values and the record mark stay on the value line`() {
        content {
            Column {
                Row(
                    comment = "Felt heavy, and a long comment that needs more than one line to be read in full here",
                    showComment = true,
                    isPersonalRecord = true,
                    onCommentClick = {},
                    onRecordClick = {},
                    modifier = Modifier.testTag("touch"),
                )
                Row(
                    comment = "Felt heavy",
                    showComment = true,
                    height = SetColumnsHeight.Dense,
                    isPersonalRecord = true,
                    modifier = Modifier.testTag("dense"),
                )
            }
        }

        fun centre(node: SemanticsNodeInteraction) =
            node.getUnclippedBoundsInRoot().let { (it.top + it.bottom).value / 2 }

        val values = composeRule.onNode(hasText("62.5") and hasAnyAncestor(hasTestTag("touch")), useUnmergedTree = true)
        val comment = composeRule.onNode(hasText("Felt heavy,", substring = true), useUnmergedTree = true)
        val row = composeRule.onNodeWithTag("touch").getUnclippedBoundsInRoot()
        assertTrue("the comment text makes the row taller than 48 dp", row.height > 60.dp)
        assertTrue(values.getUnclippedBoundsInRoot().bottom <= comment.getUnclippedBoundsInRoot().top)
        assertEquals(24f, centre(values), 1f)
        assertEquals(24f, centre(composeRule.onNodeWithContentDescription("Edit comment")), 1f)
        assertEquals(24f, centre(composeRule.onNodeWithContentDescription("Record history for 8 reps")), 1f)

        val dense = composeRule.onNode(hasText("62.5") and hasAnyAncestor(hasTestTag("dense")), useUnmergedTree = true)
        val denseTop =
            composeRule
                .onNodeWithTag("dense")
                .getUnclippedBoundsInRoot()
                .top.value
        assertEquals(denseTop + 16f, centre(dense), 1f)
    }

    @Test
    fun `a long press calls onLongClick and the trailing slot and the content modifier are applied`() {
        var longClicks = 0
        content {
            Row(
                onLongClick = { longClicks++ },
                trailing = { Box(Modifier.testTag("handle")) },
                contentModifier = Modifier.testTag("content"),
            )
        }

        composeRule.onNodeWithTag("content").performTouchInput { longClick() }
        assertEquals(1, longClicks)
        composeRule.onNodeWithTag("handle").assertExists()
    }

    @Test
    fun `rows of one list line up their units`() {
        content {
            Column(Modifier.width(360.dp)) {
                Row(modifier = Modifier.testTag("a"), set = set(weightKg = 5.0, reps = 3), number = 1)
                Row(modifier = Modifier.testTag("b"), set = set(weightKg = 1000.0, reps = 100), number = 2)
            }
        }

        fun left(
            tag: String,
            unit: String,
        ) = composeRule
            .onNode(hasText(unit) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
            .left
        assertEquals(left("a", "kg"), left("b", "kg"))
        assertEquals(left("a", "reps"), left("b", "reps"))
    }

    // Widths: the longest values at the largest font size on the narrowest screen.

    /** One layout to check: the font size and width, the texts that must stay whole, and the row. */
    private class FitCase(
        val fontScale: Float,
        val widthDp: Int,
        val texts: List<String>,
        val row: @Composable () -> Unit,
    )

    private fun assertFits(vararg cases: FitCase) {
        var current by mutableIntStateOf(0)
        content {
            val case = cases[current]
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, case.fontScale)) {
                Box(Modifier.width(case.widthDp.dp)) { case.row() }
            }
        }
        for ((index, case) in cases.withIndex()) {
            composeRule.runOnIdle { current = index }
            composeRule.waitForIdle()
            for (text in case.texts) {
                val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
                val layout = node.textLayout()
                val label = "$text at font scale ${case.fontScale}, ${case.widthDp} dp"
                assertEquals("$label wraps", 1, layout.lineCount)
                assertTrue("$label is cut off", layout.getLineRight(0) - layout.getLineLeft(0) <= layout.size.width + 1)
                val bounds = node.getUnclippedBoundsInRoot()
                assertTrue("$label starts outside", bounds.left >= 0.dp)
                assertTrue("$label ends outside", bounds.right <= case.widthDp.dp)
            }
        }
    }

    private fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return results.first()
    }

    @Test
    fun `1000 kg and 100 reps fit without clipping or wrapping at all font sizes on 320 dp`() {
        val big = set(weightKg = 1000.0, reps = 100)
        val texts = listOf("1000", "kg", "100", "reps")
        assertFits(
            *listOf(1f, 1.3f, 2f)
                .map { scale ->
                    FitCase(scale, 320, texts) {
                        Row(number = 12, set = big, onCommentClick = {}, isPersonalRecord = true, onRecordClick = {})
                    }
                }.toTypedArray(),
        )
    }

    @Test
    fun `a touch row with every control fits 1000 kg and 100 reps at font scale 2 on 360 dp`() {
        val big = set(weightKg = 1000.0, reps = 100)
        assertFits(
            *listOf(1f, 1.3f, 2f)
                .map { scale ->
                    FitCase(scale, 360, listOf("1000", "kg", "100", "reps")) {
                        Row(
                            number = 12,
                            set = big,
                            comment = "Felt heavy",
                            showComment = true,
                            onCommentClick = {},
                            isPersonalRecord = true,
                            onRecordClick = {},
                            onCompletedChange = {},
                        )
                    }
                }.toTypedArray(),
        )
    }

    /**
     * Checks [texts] by their drawn width against the width they need on one line. The cached text layout of a value
     * can be the one of an intrinsic measurement, so it is not used to decide whether a text is cut.
     */
    private fun assertDrawnWhole(
        texts: List<String>,
        what: String,
    ) {
        for (text in texts) {
            val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
            val needed =
                with(composeRule.density) {
                    node
                        .textLayout()
                        .multiParagraph.intrinsics.maxIntrinsicWidth
                        .toDp()
                }
            val drawn = node.getUnclippedBoundsInRoot()
            assertTrue("$text $what: drawn ${drawn.width}, needs $needed", drawn.width >= needed - 0.5.dp)
            assertTrue("$text $what ends outside", drawn.right <= 360.dp)
        }
    }

    @Test
    fun `effort 10, 1000 kg and 100 reps fit 360 dp with every control at font 1, without the checkbox at 1_3`() {
        val big = set(weightKg = 1000.0, reps = 100)
        var scale by mutableStateOf(1f)
        var checkbox by mutableStateOf(true)
        content {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                Box(Modifier.width(360.dp)) {
                    Row(
                        number = 12,
                        set = big,
                        comment = "Felt heavy",
                        showComment = true,
                        onCommentClick = {},
                        isPersonalRecord = true,
                        onRecordClick = {},
                        onCompletedChange = if (checkbox) ({}) else null,
                        effort = Effort.of(10),
                    )
                }
            }
        }
        val texts = listOf("12", "1000", "kg", "100", "reps", "@10")
        assertDrawnWhole(texts, "with every control at font scale 1")

        composeRule.runOnIdle {
            checkbox = false
            scale = 1.3f
        }
        composeRule.waitForIdle()
        assertDrawnWhole(texts, "without the checkbox at font scale 1.3")
    }

    @Test
    fun `the largest values of every type fit at font scale 2 on 320 dp`() {
        val big = set(weightKg = 1000.0, reps = 100, seconds = 359_999)
        val cases =
            mapOf(
                ExerciseType.WEIGHT to listOf("1000", "kg"),
                ExerciseType.REPS to listOf("100", "reps"),
                ExerciseType.TIME to listOf("99:59:59"),
                ExerciseType.WEIGHT_AND_REPS to listOf("1000", "kg", "100", "reps"),
                ExerciseType.REPS_AND_TIME to listOf("100", "reps", "99:59:59"),
            )
        assertFits(
            *cases
                .map { (type, texts) ->
                    FitCase(2f, 320, texts) { Row(type = type, set = big, number = 12, onCommentClick = {}) }
                }.toTypedArray(),
        )
    }

    @Test
    fun `a dense row fits the same values`() {
        val big = set(weightKg = 1000.0, reps = 100)
        assertFits(
            FitCase(2f, 320, listOf("1000", "kg", "100", "reps")) {
                Row(height = SetColumnsHeight.Dense, set = big, number = null)
            },
        )
    }
}
