package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The tab row of the sibling views of one subject (the layout rule "Sibling tabs"): equal-width tabs of at least 48 dp,
 * the selected one with an accent line under the whole tab. The training screen and the exercise overview use it for
 * Track, History and Graph, the exercise progress screen for Records, Statistics and Goals and the body tracker for
 * its Track, History and Graph.
 */
@Composable
fun SiblingTabs(
    titles: List<String>,
    selectedTab: Int,
    onTabClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryTabRow(
        selectedTabIndex = selectedTab,
        modifier = modifier,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                modifier = Modifier.tabIndicatorOffset(selectedTab, matchContentSize = false),
                width = Dp.Unspecified,
                shape = RectangleShape,
            )
        },
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selectedTab == index,
                onClick = { onTabClick(index) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                text = { Text(title, style = MaterialTheme.typography.labelLarge) },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SiblingTabsPreview() {
    SetsmithTheme {
        Surface { SiblingTabs(listOf("Records", "Statistics", "Goals"), selectedTab = 0, onTabClick = {}) }
    }
}
