package io.github.tobinstultiens.setsmith.feature.log.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.navigation.ShareWorkoutKey
import io.github.tobinstultiens.setsmith.shared.ShareSheet
import io.github.tobinstultiens.setsmith.shared.WorkoutShareText
import io.github.tobinstultiens.setsmith.shared.rememberSystemShareSheet
import io.github.tobinstultiens.setsmith.shared.workoutShareLabels

/**
 * Entry point of the share review (GAP-01): obtains the ViewModel for [key] and hands the shared workout, turned into
 * plain text here (the words are string resources), to [shareSheet], then tells the ViewModel it was handed over.
 */
@Composable
fun ShareWorkoutRoute(
    key: ShareWorkoutKey,
    onBack: () -> Unit,
    shareSheet: ShareSheet = rememberSystemShareSheet(),
    viewModel: ShareWorkoutViewModel =
        hiltViewModel<ShareWorkoutViewModel, ShareWorkoutViewModel.Factory>(creationCallback = { it.create(key) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val title = stringResource(R.string.share_title)
    LaunchedEffect(state.request) {
        state.request?.let { share ->
            val text = WorkoutShareText(workoutShareLabels(resources), locale).format(share)
            viewModel.onRequestShown()
            shareSheet.share(text, title)
        }
    }
    ShareWorkoutScreen(
        state = state,
        actions =
            ShareWorkoutActions(
                onBack = onBack,
                onSetTickChange = viewModel::onSetTickChange,
                onExerciseTickToggle = viewModel::onExerciseTickToggle,
                onOptionsChange = viewModel::onOptionsChange,
                onShareClick = viewModel::onShareClick,
            ),
    )
}
