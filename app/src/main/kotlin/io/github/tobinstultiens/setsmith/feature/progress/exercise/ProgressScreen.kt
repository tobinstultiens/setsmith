package io.github.tobinstultiens.setsmith.feature.progress.exercise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.SiblingTabs
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tag of the bar of the progress screen. */
internal const val PROGRESS_TOP_BAR_TAG = "progressTopBar"

@Composable
private fun ProgressTab.title(): String =
    stringResource(
        when (this) {
            ProgressTab.RECORDS -> R.string.progress_tab_records
            ProgressTab.STATISTICS -> R.string.progress_tab_statistics
            ProgressTab.GOALS -> R.string.progress_tab_goals
        },
    )

/**
 * The progress screen of one exercise (UI-07): the one-line bar with back, the exercise's name and its category
 * under it, and the tab's own action ([barAction]: the date range of the records, adding a goal); under it the
 * sibling tabs Records, Statistics and Goals that apply to the exercise's type, and the [content] of the selected one.
 */
@Composable
fun ProgressScreen(
    state: ProgressUiState,
    onBackClick: () -> Unit,
    onTabClick: (ProgressTab) -> Unit,
    barAction: TopBarAction?,
    modifier: Modifier = Modifier,
    content: @Composable (ProgressTab) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            OneLineTopBar(
                title = state.exerciseName,
                modifier = Modifier.testTag(PROGRESS_TOP_BAR_TAG),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = listOfNotNull(barAction),
                subtitle = state.categoryName?.let { name -> { CategoryLine(name, state.categoryColor) } },
                subtitleDescription = state.categoryName,
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.tabs.isNotEmpty()) {
                SiblingTabs(
                    titles = state.tabs.map { it.title() },
                    selectedTab = state.tabs.indexOf(state.selected),
                    onTabClick = { onTabClick(state.tabs[it]) },
                )
                content(state.selected)
            }
        }
    }
}

/** The category's dot and name in small type: under the title, one line. */
@Composable
private fun CategoryLine(
    name: String,
    color: Int?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        if (color != null) CategoryMarker(color = Color(color))
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@PreviewLightDark
@Composable
private fun ProgressScreenPreview() {
    SetsmithTheme {
        ProgressScreen(
            state =
                ProgressUiState(
                    isLoading = false,
                    exerciseName = "Barbell Bench Press",
                    categoryName = "Chest",
                    categoryColor = 0xFFE53935.toInt(),
                    tabs = ProgressTab.entries,
                    selected = ProgressTab.RECORDS,
                ),
            onBackClick = {},
            onTabClick = {},
            barAction = TopBarAction(SetsmithIcons.DateRange, "Date range: all time") {},
        ) {}
    }
}
