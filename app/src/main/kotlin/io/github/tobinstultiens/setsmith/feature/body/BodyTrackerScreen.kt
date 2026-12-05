package io.github.tobinstultiens.setsmith.feature.body

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryAge
import io.github.tobinstultiens.setsmith.core.domain.calc.EntryChange
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalEffect
import io.github.tobinstultiens.setsmith.core.domain.calc.ValueDirection
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.SiblingTabs
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDateTime

/** The three tabs of the body tracker, in the order of the layout rule "Sibling tabs". */
enum class BodyTab(
    @StringRes val title: Int,
) {
    Track(R.string.body_tab_track),
    History(R.string.body_tab_history),
    Graph(R.string.body_tab_graph),
}

/** What the three tabs show, one state each. */
data class BodyTrackerScreenState(
    val track: BodyTrackerUiState = BodyTrackerUiState(),
    val history: BodyHistoryUiState = BodyHistoryUiState(),
    val graph: MeasurementGraphUiState = MeasurementGraphUiState(),
)

/** The callbacks of the body tracker: the top bar's, the tabs' and each tab's own. */
data class BodyTrackerActions(
    val onBack: () -> Unit = {},
    val onManageClick: () -> Unit = {},
    val onTabChange: (BodyTab) -> Unit = {},
    val onMeasurementClick: (Long) -> Unit = {},
    val history: BodyHistoryActions = BodyHistoryActions(),
    val graph: MeasurementGraphActions = MeasurementGraphActions(),
)

/**
 * The body tracker (UI-10): one screen with the tabs Track, History and Graph, and a top bar with back, the title and
 * one icon to manage the measurements. [tab] is held by the caller, so it survives rotation.
 */
@Composable
fun BodyTrackerScreen(
    state: BodyTrackerScreenState,
    tab: BodyTab,
    actions: BodyTrackerActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            OneLineTopBar(
                title = stringResource(R.string.destination_body_tracker),
                navigationIcon = { BackButton(actions.onBack) },
                actions =
                    listOf(
                        TopBarAction(
                            icon = SetsmithIcons.Edit,
                            description = stringResource(R.string.body_manage_measurements),
                            onClick = actions.onManageClick,
                        ),
                    ),
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SiblingTabs(
                titles = BodyTab.entries.map { stringResource(it.title) },
                selectedTab = tab.ordinal,
                onTabClick = { actions.onTabChange(BodyTab.entries[it]) },
            )
            when (tab) {
                BodyTab.Track -> TrackTab(state.track, actions.onMeasurementClick)
                BodyTab.History -> BodyHistoryScreen(state.history, actions.history)
                BodyTab.Graph -> MeasurementGraphScreen(state.graph, actions.graph)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun BodyTrackerScreenPreview() {
    SetsmithTheme {
        BodyTrackerScreen(
            state =
                BodyTrackerScreenState(
                    track =
                        BodyTrackerUiState(
                            isLoading = false,
                            measurements =
                                listOf(
                                    TrackedMeasurementRow(
                                        1,
                                        "Body Weight",
                                        ShownUnit(MeasurementUnit.KILOGRAMS),
                                        EntryRow(1, 81.4, LocalDateTime.of(2026, 12, 2, 7, 30), ""),
                                        EntryAge.Days(3),
                                        EntryChange(ValueDirection.DOWN, 0.5, GoalEffect.TOWARDS),
                                    ),
                                    TrackedMeasurementRow(2, "Body Fat", ShownUnit(MeasurementUnit.PERCENT), null),
                                ),
                        ),
                ),
            tab = BodyTab.Track,
            actions = BodyTrackerActions(),
        )
    }
}
