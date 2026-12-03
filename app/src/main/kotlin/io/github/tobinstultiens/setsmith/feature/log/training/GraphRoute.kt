package io.github.tobinstultiens.setsmith.feature.log.training

import android.content.ActivityNotFoundException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R

/**
 * Connects the Graph tab to [viewModel]. A graph to share is held in the state; the picture is made here, handed to
 * the system share sheet, and then the ViewModel is told it was handed over.
 */
@Composable
fun GraphRoute(viewModel: GraphViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val formatter = rememberGraphFormatter()
    val chooserTitle = stringResource(R.string.graph_share_chooser)
    LaunchedEffect(viewModel) { viewModel.onShown() }
    LaunchedEffect(state.shareRequest) {
        state.shareRequest?.let { request ->
            val chooser = GraphShare.intent(context, formatter, request, chooserTitle)
            viewModel.onShareRequestShown()
            try {
                context.startActivity(chooser)
            } catch (_: ActivityNotFoundException) {
                // No app to share with: nothing opens and the screen stays as it is.
            }
        }
    }
    GraphTab(
        state = state,
        actions =
            GraphActions(
                onMetricChange = viewModel::onMetricChange,
                onRangeChange = viewModel::onRangeChange,
                onStartChange = viewModel::onStartChange,
                onEndChange = viewModel::onEndChange,
                onRepCountChange = viewModel::onRepCountChange,
                onOptionsChange = viewModel::onOptionsChange,
                onPointSelect = viewModel::onPointSelect,
                onShareClick = viewModel::onShareClick,
            ),
    )
}
