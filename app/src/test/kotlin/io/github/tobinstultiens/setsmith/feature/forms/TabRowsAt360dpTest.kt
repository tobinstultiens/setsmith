package io.github.tobinstultiens.setsmith.feature.forms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.SegmentedChoice
import io.github.tobinstultiens.setsmith.core.ui.component.SiblingTabs
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.progress.analysis.AnalysisView
import io.github.tobinstultiens.setsmith.feature.progress.analysis.ViewTabs
import io.github.tobinstultiens.setsmith.feature.tools.UnitTabs
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice
import io.github.tobinstultiens.setsmith.shared.unitLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every tab row and segmented row of the app on a 360 dp wide phone: each label is on one line and is neither cut off
 * nor shortened with an ellipsis. (The period of the statistics is a dropdown and the analysis's choices scroll
 * sideways, so neither can clip.)
 */
@Config(qualifiers = "w360dp-h800dp")
@RunWith(RobolectricTestRunner::class)
class TabRowsAt360dpTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent { SetsmithTheme { Box(Modifier.width(360.dp)) { content() } } }
    }

    private fun assertFullyShown(labels: List<String>) {
        for (label in labels) {
            val node = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            val results = mutableListOf<TextLayoutResult>()
            val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)
            assertNotNull("$label has a text layout", action)
            action!!.action?.invoke(results)
            val layout = results.single()
            assertEquals("$label is on one line", 1, layout.lineCount)
            assertEquals("$label is not cut off", label.length, layout.getLineEnd(0, visibleEnd = true))
            assertFalse("$label has no ellipsis", layout.isLineEllipsized(0))
        }
    }

    @Test
    fun `training and overview tabs, Track History Graph`() {
        show {
            SiblingTabs(
                listOf(
                    stringResource(R.string.training_tab_track),
                    stringResource(R.string.training_tab_history),
                    stringResource(R.string.training_tab_graph),
                ),
                selectedTab = 0,
                onTabClick = {},
            )
        }

        assertFullyShown(listOf("Track", "History", "Graph"))
    }

    @Test
    fun `progress tabs, Records Statistics Goals`() {
        show {
            SiblingTabs(
                titles =
                    listOf(
                        stringResource(R.string.progress_tab_records),
                        stringResource(R.string.progress_tab_statistics),
                        stringResource(R.string.progress_tab_goals),
                    ),
                selectedTab = 1,
                onTabClick = {},
            )
        }

        assertFullyShown(listOf("Records", "Statistics", "Goals"))
    }

    @Test
    fun `records, Actual and Estimated`() {
        show {
            SegmentedChoice(
                options = listOf(R.string.records_tab_actual, R.string.records_tab_estimated),
                selected = R.string.records_tab_actual,
                onSelect = {},
                label = { stringResource(it) },
                groupDescription = "Kind of record",
            )
        }

        assertFullyShown(listOf("Actual", "Estimated"))
    }

    @Test
    fun `analysis views, Breakdown Yearly Duration`() {
        show { ViewTabs(selected = AnalysisView.BREAKDOWN, onSelect = {}) }

        assertFullyShown(listOf("Breakdown", "Yearly", "Duration"))
    }

    @Test
    fun `plate list units, the two unit systems`() {
        show { UnitTabs(selected = UnitSystem.METRIC, onSelect = {}) }

        assertFullyShown(listOf("kg", "lb"))
    }

    @Test
    fun `distance unit of an entry, one segment per unit`() {
        var labels = emptyList<String>()
        show {
            val units = unitLabels()
            labels = listOf(units.metres, units.kilometres, units.miles, units.feet)
            DistanceUnitChoice(selected = DistanceUnit.KILOMETRES, onSelect = {})
        }
        composeRule.waitForIdle()

        assertFullyShown(labels)
    }
}
