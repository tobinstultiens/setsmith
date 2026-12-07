package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.github.tobinstultiens.setsmith.core.domain.calc.SetColumns
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnText
import io.github.tobinstultiens.setsmith.core.ui.format.SetColumnTexts
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Whether a set row fits its values (issue 173): every text is measured as it is drawn (the bounds of its node against
 * the width its text needs on one line), inside the row's middle between its controls and apart from the other
 * texts. Native graphics, so text has the width of a real font; a screen wider than the rows, so they get the width
 * they are given.
 */
@Config(qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SetColumnsRowFitTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var fontScale by mutableFloatStateOf(1f)

    private val kg = SetColumnTexts(SetColumnText("1000", "kg"), SetColumnText("100", "reps"))
    private val lb = SetColumnTexts(SetColumnText("2204.62", "lb"), SetColumnText("100", "reps"))
    private val ordinary = SetColumnTexts(SetColumnText("62.5", "kg"), SetColumnText("8", "reps"))
    private val weightAndReps = SetColumnWidths.of(SetColumns.kindsOf(ExerciseType.WEIGHT_AND_REPS))

    private fun show(
        width: Dp,
        direction: LayoutDirection = LayoutDirection.Ltr,
        rows: @Composable () -> Unit,
    ) = composeRule.setContent {
        SetsmithTheme {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
                LocalLayoutDirection provides direction,
            ) {
                Column(Modifier.width(width)) { rows() }
            }
        }
    }

    private fun atScale(scale: Float) {
        composeRule.runOnIdle { fontScale = scale }
        composeRule.waitForIdle()
    }

    /** The worst row of the Track tab: every control, the set number, the effort mark and a comment under it. */
    @Composable
    private fun TrackRow(
        tag: String,
        texts: SetColumnTexts,
        widths: SetColumnWidths,
        number: Int = 12,
        effort: Effort? = Effort.of(10),
        isDrop: Boolean = false,
        isPlanned: Boolean = false,
        dropPercent: Int? = null,
        isPersonalRecord: Boolean = !isDrop && !isPlanned,
    ) {
        SetColumnsRow(
            texts = texts,
            widths = widths,
            modifier = Modifier.testTag(tag),
            number = number,
            comment = "Felt heavy".takeIf { !isDrop },
            showComment = true,
            isPersonalRecord = isPersonalRecord,
            effort = effort,
            isDrop = isDrop,
            isPlanned = isPlanned,
            dropPercent = dropPercent,
            onClick = {},
            onCommentClick = {},
            onRecordClick = {},
            recordClickLabel = "Record history",
            onCompletedChange = {},
            contentModifier = Modifier.testTag("$tag-values"),
        )
    }

    /** A row of the share review's tick list: plain comment marker, empty record place, a 48 dp box at the end. */
    @Composable
    private fun ShareRow(
        tag: String,
        texts: SetColumnTexts,
        widths: SetColumnWidths,
        number: Int,
    ) {
        SetColumnsRow(
            texts = texts,
            widths = widths,
            modifier = Modifier.testTag(tag),
            number = number,
            effort = Effort.of(10),
            contentModifier = Modifier.testTag("$tag-values"),
            trailing = { Spacer(Modifier.padding(end = Spacing.Sm).size(Spacing.MinTouchTarget)) },
        )
    }

    private fun node(
        tag: String,
        text: String,
    ): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    private fun SemanticsNodeInteraction.neededWidth(): Dp {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.GetTextLayoutResult)
            ?.action
            ?.invoke(results)
        return with(composeRule.density) {
            results
                .first()
                .multiParagraph.intrinsics.maxIntrinsicWidth
                .toDp()
        }
    }

    private fun DpRect.overlaps(other: DpRect): Boolean =
        Rect(left.value, top.value, right.value, bottom.value)
            .deflate(TOLERANCE)
            .overlaps(Rect(other.left.value, other.top.value, other.right.value, other.bottom.value).deflate(TOLERANCE))

    /**
     * Each of [texts] of the row [tag] is drawn at least as wide as its text needs, inside the row's middle (between
     * the comment marker and the record place: the node tagged "$tag-values") also from top to bottom, so a second or
     * third line stays inside its row, and no two of them overlap.
     */
    private fun assertDrawnWhole(
        tag: String,
        texts: List<String>,
        what: String,
    ) {
        val area = composeRule.onNodeWithTagUnmerged("$tag-values").getUnclippedBoundsInRoot()
        val row = composeRule.onNodeWithTagUnmerged(tag).getUnclippedBoundsInRoot()
        assertTrue("the values of $tag $what reach below the row", area.bottom <= row.bottom + TOLERANCE.dp)
        val drawn =
            texts.map { text ->
                val node = node(tag, text)
                val bounds = node.getUnclippedBoundsInRoot()
                val needed = node.neededWidth()
                val label = "\"$text\" $what"
                assertTrue("$label is cut: drawn ${bounds.width}, needs $needed", bounds.width >= needed - TOLERANCE.dp)
                assertTrue("$label starts before the values' area", bounds.left >= area.left - TOLERANCE.dp)
                assertTrue(
                    "$label ends under a control: ${bounds.right} > ${area.right}",
                    bounds.right <= area.right + TOLERANCE.dp,
                )
                assertTrue("$label starts above its row", bounds.top >= row.top - TOLERANCE.dp)
                assertTrue(
                    "$label ends below the values' area: ${bounds.bottom} > ${area.bottom}",
                    bounds.bottom <= area.bottom + TOLERANCE.dp,
                )
                text to bounds
            }
        for ((i, a) in drawn.withIndex()) {
            for (b in drawn.drop(i + 1)) {
                assertTrue("\"${a.first}\" and \"${b.first}\" $what overlap", !a.second.overlaps(b.second))
            }
        }
    }

    /** The rows [tags], in this order, follow each other without overlapping. */
    private fun assertRowsApart(
        tags: List<String>,
        what: String,
    ) {
        for ((upper, lower) in tags.zipWithNext()) {
            val upperBottom = composeRule.onNodeWithTagUnmerged(upper).getUnclippedBoundsInRoot().bottom
            val lowerTop = composeRule.onNodeWithTagUnmerged(lower).getUnclippedBoundsInRoot().top
            assertTrue("$upper overlaps $lower $what", upperBottom <= lowerTop + TOLERANCE.dp)
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithTagUnmerged(tag: String) =
        onNode(hasTestTag(tag), useUnmergedTree = true)

    /** The vertical centre of [text] in the row [tag], from the row's top. */
    private fun centre(
        tag: String,
        text: String,
    ): Float = centreOf(tag, node(tag, text))

    private fun centreOf(
        tag: String,
        node: SemanticsNodeInteraction,
    ): Float {
        val top = composeRule.onNode(hasTestTag(tag), useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val bounds = node.getUnclippedBoundsInRoot()
        return ((bounds.top + bounds.bottom) / 2 - top).value
    }

    private fun assertOneLine(
        tag: String,
        texts: List<String>,
        what: String,
    ) {
        for (text in texts) assertEquals("\"$text\" $what is on the first line", 24f, centre(tag, text), 1f)
    }

    private fun left(
        tag: String,
        text: String,
    ) = node(tag, text).getUnclippedBoundsInRoot().left

    private fun right(
        tag: String,
        text: String,
    ) = node(tag, text).getUnclippedBoundsInRoot().right

    @Test
    fun `a Track row with every control draws 1000 kg, 100 reps and @10 whole at font scale 1, 1_3 and 2 on 360 dp`() {
        val widths = weightAndReps.withEffort(true).withTexts(listOf(kg))
        show(360.dp) { TrackRow("row", kg, widths) }
        for (scale in SCALES) {
            atScale(scale)
            assertDrawnWhole("row", listOf("12", "1000", "kg", "100", "reps", "@10"), "at font scale $scale")
        }
    }

    @Test
    fun `a Track row with every control draws 2204_62 lb whole at font scale 1, 1_3 and 2 on 360 dp`() {
        val widths = weightAndReps.withEffort(true).withTexts(listOf(lb))
        show(360.dp) { TrackRow("row", lb, widths) }
        for (scale in SCALES) {
            atScale(scale)
            assertDrawnWhole("row", listOf("12", "2204.62", "lb", "100", "reps", "@10"), "at font scale $scale")
        }
    }

    @Test
    fun `on the narrowest screen, 320 dp, a row with every control draws its values whole in kg and in lb`() {
        show(320.dp) {
            TrackRow("kg", kg, weightAndReps.withEffort(true).withTexts(listOf(kg)))
            TrackRow("lb", lb, weightAndReps.withEffort(true).withTexts(listOf(lb)))
        }
        for (scale in SCALES) {
            atScale(scale)
            assertDrawnWhole("kg", listOf("12", "1000", "kg", "100", "reps", "@10"), "at font scale $scale")
            assertDrawnWhole("lb", listOf("12", "2204.62", "lb", "100", "reps", "@10"), "at font scale $scale")
            assertRowsApart(listOf("kg", "lb"), "at font scale $scale")
        }
    }

    @Test
    fun `the widest Track row stays on one line in kg up to font scale 1_3, in lb at font scale 1`() {
        show(360.dp) {
            TrackRow("kg", kg, weightAndReps.withEffort(true).withTexts(listOf(kg)))
            TrackRow("lb", lb, weightAndReps.withEffort(true).withTexts(listOf(lb)))
        }
        assertOneLine("kg", listOf("12", "1000", "kg", "100", "reps", "@10"), "in kg")
        assertOneLine("lb", listOf("12", "2204.62", "lb", "100", "reps", "@10"), "in lb")
        atScale(1.3f)
        assertOneLine("kg", listOf("12", "1000", "kg", "100", "reps", "@10"), "in kg at font scale 1.3")
    }

    @Test
    fun `at font scale 2 value 2 and the mark go to a second line under value 1, the controls stay on the first`() {
        show(360.dp) { TrackRow("row", kg, weightAndReps.withEffort(true).withTexts(listOf(kg))) }
        atScale(2f)
        assertOneLine("row", listOf("12", "1000", "kg"), "at font scale 2")
        val firstLine = node("row", "1000").getUnclippedBoundsInRoot()
        for (text in listOf("100", "reps", "@10")) {
            assertTrue(
                "\"$text\" is under value 1",
                node("row", text).getUnclippedBoundsInRoot().top >= firstLine.bottom,
            )
        }
        val area = composeRule.onNode(hasTestTag("row-values"), useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals("the mark ends the second line", area.right.value, right("row", "@10").value, 1f)
        val record = composeRule.onNode(hasContentDescription("Record history"), useUnmergedTree = true)
        assertEquals("the record mark stays on the first line", 24f, centreOf("row", record), 1f)
    }

    @Test
    fun `ordinary values stay on one line at font scale 1 and 1_3 with every control`() {
        val widths = weightAndReps.withEffort(true).withTexts(listOf(ordinary))
        show(360.dp) { TrackRow("row", ordinary, widths, effort = Effort.of(8)) }
        for (scale in listOf(1f, 1.3f)) {
            atScale(scale)
            assertOneLine("row", listOf("12", "62.5", "kg", "8", "reps", "@8"), "at font scale $scale")
        }
    }

    @Test
    fun `done, drop and planned rows of one list draw their values whole and line up at every font scale`() {
        val range = SetColumnTexts(SetColumnText("1000", "kg"), SetColumnText("8–12", "reps", "8 to 12"))
        val drop = SetColumnTexts(SetColumnText("500", "kg"), SetColumnText("100", "reps"))
        val widths =
            weightAndReps
                .withMarks(
                    effort = true,
                    drops = true,
                ).withRange(true)
                .withTexts(listOf(kg, drop, range))
        show(360.dp) {
            TrackRow("set", kg, widths)
            TrackRow("drop", drop, widths, isDrop = true)
            TrackRow("planned", range, widths, number = 13, effort = null, isPlanned = true)
            TrackRow(
                "planned-drop",
                drop,
                widths,
                number = 13,
                effort = null,
                isDrop = true,
                isPlanned = true,
                dropPercent = 50,
            )
        }
        for (scale in SCALES) {
            atScale(scale)
            val what = "at font scale $scale"
            assertDrawnWhole("set", listOf("12", "1000", "kg", "100", "reps", "@10"), what)
            assertDrawnWhole("drop", listOf("↳", "500", "kg", "100", "reps", "drop"), what)
            assertDrawnWhole("planned", listOf("13", "1000", "kg", "8–12", "reps"), what)
            assertDrawnWhole("planned-drop", listOf("↳", "500", "kg", "100", "reps", "50%"), what)
            assertRowsApart(listOf("set", "drop", "planned", "planned-drop"), what)
            for (row in listOf("drop", "planned", "planned-drop")) {
                assertEquals("kg of $row $what", left("set", "kg").value, left(row, "kg").value, TOLERANCE)
                assertEquals("reps of $row $what", left("set", "reps").value, left(row, "reps").value, TOLERANCE)
                assertEquals(
                    "reps number of $row $what",
                    right("set", "100").value,
                    right(
                        row,
                        if (row ==
                            "planned"
                        ) {
                            "8–12"
                        } else {
                            "100"
                        },
                    ).value,
                    TOLERANCE,
                )
            }
            assertEquals("the marks $what", right("set", "@10").value, right("drop", "drop").value, TOLERANCE)
            assertEquals("the marks $what", right("set", "@10").value, right("planned-drop", "50%").value, TOLERANCE)
        }
    }

    @Test
    fun `the share review's tick list draws lb weights with decimals whole, on one line at font scale 1`() {
        val heavy = SetColumnTexts(SetColumnText("132.28", "lb"), SetColumnText("100", "reps"))
        val light = SetColumnTexts(SetColumnText("220.46", "lb"), SetColumnText("8", "reps"))
        val widths = weightAndReps.withEffort(true).withTexts(listOf(heavy, light))
        // A block of the tick list is 12 dp in from each side of a 360 dp screen.
        show(336.dp) {
            ShareRow("a", heavy, widths, number = 1)
            ShareRow("b", light, widths, number = 2)
        }
        for (scale in SCALES) {
            atScale(scale)
            val what = "at font scale $scale"
            assertDrawnWhole("a", listOf("1", "132.28", "lb", "100", "reps", "@10"), what)
            assertDrawnWhole("b", listOf("2", "220.46", "lb", "8", "reps", "@10"), what)
            assertRowsApart(listOf("a", "b"), what)
            assertEquals("lb $what", left("a", "lb").value, left("b", "lb").value, TOLERANCE)
            assertEquals("reps $what", left("a", "reps").value, left("b", "reps").value, TOLERANCE)
            if (scale == 1f) assertOneLine("a", listOf("1", "132.28", "lb", "100", "reps", "@10"), what)
        }
    }

    @Test
    fun `the largest values of every type are drawn whole at font scale 2 on 320 dp`() {
        val cases =
            mapOf(
                ExerciseType.WEIGHT to SetColumnTexts(null, SetColumnText("1000", "kg")),
                ExerciseType.REPS to SetColumnTexts(null, SetColumnText("100", "reps")),
                ExerciseType.TIME to SetColumnTexts(null, SetColumnText("99:59:59")),
                ExerciseType.WEIGHT_AND_REPS to kg,
                ExerciseType.REPS_AND_TIME to SetColumnTexts(SetColumnText("100", "reps"), SetColumnText("99:59:59")),
            )
        fontScale = 2f
        show(320.dp) {
            for ((type, texts) in cases) {
                SetColumnsRow(
                    texts = texts,
                    widths = SetColumnWidths.of(SetColumns.kindsOf(type)).withTexts(listOf(texts)),
                    modifier = Modifier.testTag(type.name),
                    number = 12,
                    onClick = {},
                    onCommentClick = {},
                    isPersonalRecord = true,
                    onRecordClick = {},
                    recordClickLabel = "Record history",
                    contentModifier = Modifier.testTag("${type.name}-values"),
                )
            }
        }
        for ((type, texts) in cases) {
            val shown =
                listOfNotNull(
                    texts.first?.number,
                    texts.first?.unit,
                    texts.second.number,
                    texts.second.unit,
                ).filter {
                    it.isNotEmpty()
                }
            assertDrawnWhole(type.name, shown, "of $type")
        }
        assertRowsApart(cases.keys.map { it.name }, "at font scale 2")
    }

    @Test
    fun `a dense row draws the same values whole at font scale 2 on 320 dp`() {
        fontScale = 2f
        show(320.dp) {
            Box {
                SetColumnsRow(
                    texts = lb,
                    widths = weightAndReps.withEffort(true).withTexts(listOf(lb)),
                    modifier = Modifier.testTag("dense"),
                    height = SetColumnsHeight.Dense,
                    effort = Effort.of(10),
                    isPersonalRecord = true,
                    comment = "Felt heavy",
                    contentModifier = Modifier.testTag("dense-values"),
                )
            }
        }
        assertDrawnWhole("dense", listOf("2204.62", "lb", "100", "reps", "@10"), "in a dense row")
    }

    @Test
    fun `in a right-to-left layout the line mirrors with the row and draws its values whole at every font scale`() {
        show(360.dp, LayoutDirection.Rtl) { TrackRow("row", kg, weightAndReps.withEffort(true).withTexts(listOf(kg))) }
        val record = composeRule.onNode(hasContentDescription("Record history"), useUnmergedTree = true)
        for (scale in SCALES) {
            atScale(scale)
            val what = "right to left at font scale $scale"
            assertDrawnWhole("row", listOf("12", "1000", "kg", "100", "reps", "@10"), what)
            val area = composeRule.onNodeWithTagUnmerged("row-values").getUnclippedBoundsInRoot()
            // The record mark, an end control, is at the left, so the row mirrored. The set number starts the values
            // at the right, beside the comment marker, and the mark ends its line at the left, beside the record mark.
            assertTrue("the record mark is at the left $what", record.getUnclippedBoundsInRoot().right <= area.left)
            assertEquals("the set number starts the line $what", area.right.value, right("row", "12").value, 1f)
            assertEquals("the mark ends its line $what", area.left.value, left("row", "@10").value, 1f)
            // Within a line the pieces run from right to left in the order they run from left to right.
            for ((before, after) in listOf("12" to "1000", "1000" to "kg", "100" to "reps", "reps" to "@10")) {
                assertTrue(
                    "\"$after\" comes after \"$before\" $what",
                    right("row", after) <= left("row", before) + TOLERANCE.dp,
                )
            }
            if (scale == 1f) {
                assertOneLine("row", listOf("12", "1000", "kg", "100", "reps", "@10"), what)
                assertTrue("\"100\" comes after \"kg\" $what", right("row", "100") <= left("row", "kg"))
            }
        }
    }

    private companion object {
        val SCALES = listOf(1f, 1.3f, 2f)
        const val TOLERANCE = 0.5f
    }
}
