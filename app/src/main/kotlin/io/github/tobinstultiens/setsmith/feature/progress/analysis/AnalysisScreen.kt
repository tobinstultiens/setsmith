package io.github.tobinstultiens.setsmith.feature.progress.analysis

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownShares
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tag of the scrolling list that holds the whole screen below the top bar. */
internal const val ANALYSIS_LIST_TAG = "analysis_list"

private fun AnalysisView.title(): Int =
    when (this) {
        AnalysisView.BREAKDOWN -> R.string.analysis_view_breakdown
        AnalysisView.YEARLY -> R.string.analysis_view_yearly
        AnalysisView.DURATION -> R.string.analysis_view_duration
    }

/**
 * The analysis of training as a whole (PRG-06): the breakdown of workouts, sets, reps and volume per category and
 * exercise, the yearly comparison and the workout duration. The back arrow and the system back go up one level of
 * the breakdown (out of a category, from a week to its month, from a month to its year) before they leave the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisScreen(
    state: AnalysisUiState,
    actions: AnalysisActions,
    modifier: Modifier = Modifier,
) {
    val back = if (state.canGoUp) actions.onUp else actions.onBack
    BackHandler(enabled = state.canGoUp, onBack = actions.onUp)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.destination_analysis)) },
                navigationIcon = {
                    IconButton(onClick = back) {
                        val label = if (state.canGoUp) R.string.analysis_back_up else R.string.action_back
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(label))
                    }
                },
            )
        },
    ) { padding ->
        val formatter = rememberAnalysisFormatter(state.weightSystem)
        // Opening a month, a week or a category starts at its top, not where the list was scrolled to.
        val listState = rememberLazyListState()
        LaunchedEffect(state.view, state.breakdown.span, state.breakdown.openCategory?.id) {
            listState.scrollToItem(0)
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(padding).testTag(ANALYSIS_LIST_TAG)) {
            item { ViewTabs(state.view, actions.onViewChange) }
            if (!state.isLoading) {
                when (state.view) {
                    AnalysisView.BREAKDOWN -> breakdownItems(state.breakdown, formatter, actions)
                    AnalysisView.YEARLY -> yearlyItems(state.yearly, formatter, actions)
                    AnalysisView.DURATION -> durationItems(state.duration, formatter, actions)
                }
            }
        }
    }
}

@Composable
internal fun ViewTabs(
    selected: AnalysisView,
    onSelect: (AnalysisView) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = selected.ordinal) {
        AnalysisView.entries.forEach { view ->
            Tab(
                selected = view == selected,
                onClick = { onSelect(view) },
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                text = { Text(stringResource(view.title())) },
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun AnalysisScreenPreview() {
    SetsmithTheme {
        AnalysisScreen(
            state =
                AnalysisUiState(
                    isLoading = false,
                    breakdown =
                        BreakdownUiState(
                            period = StatisticsPeriodKind.MONTH,
                            metric = BreakdownMetric.SETS,
                            total = BreakdownFigures(17, 33, 270, 6563.4783),
                            rows =
                                listOf(
                                    BreakdownRowUi(
                                        id = 1,
                                        name = "Strength",
                                        color = 0xFFD32F2F.toInt(),
                                        figures = BreakdownFigures(13, 24, 110, 6563.4783),
                                        shares = BreakdownShares(76.5, 72.7, 40.7, 100.0),
                                    ),
                                ),
                        ),
                ),
            actions = AnalysisActions.None,
        )
    }
}
