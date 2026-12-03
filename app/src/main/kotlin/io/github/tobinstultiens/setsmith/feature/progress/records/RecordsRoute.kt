package io.github.tobinstultiens.setsmith.feature.progress.records

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.navigation.RecordsKey

/** Entry point of the records screen: obtains the ViewModel for [key] and connects it to the screen. */
@Composable
fun RecordsRoute(
    key: RecordsKey,
    onBack: () -> Unit,
    viewModel: RecordsViewModel =
        hiltViewModel<RecordsViewModel, RecordsViewModel.Factory>(
            creationCallback = { factory -> factory.create(key) },
        ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RecordsScreen(
        state = state,
        onBackClick = onBack,
        onStartChange = viewModel::onStartChange,
        onEndChange = viewModel::onEndChange,
    )
}
