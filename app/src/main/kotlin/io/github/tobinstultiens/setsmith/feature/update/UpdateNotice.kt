package io.github.tobinstultiens.setsmith.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.update.InstallProblem
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The Home screen's notice of a verified update (UPD-01): one row under the date bar, never a dialog, shown only on
 * Home. It obtains its own ViewModel, so Home places it with one line.
 */
@Composable
fun UpdateNotice(
    modifier: Modifier = Modifier,
    viewModel: UpdateViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    UpdateNoticeContent(
        state = state,
        onInstall = viewModel::onInstall,
        onLater = viewModel::onLater,
        onOpenSettings = { openUnknownSourcesSetting(context) },
        modifier = modifier,
    )
}

/**
 * "Version X is ready" with Later and Install, while [UpdateUiState.showNotice]; nothing otherwise. After an Install
 * that did not go ahead it says why; when the app may not install apps yet it explains that and offers the system
 * setting.
 */
@Composable
fun UpdateNoticeContent(
    state: UpdateUiState,
    onInstall: () -> Unit,
    onLater: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = state.status as? UpdateStatus.Ready
    if (!state.showNotice || ready == null) return
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(start = Spacing.Lg, end = Spacing.Sm, top = Spacing.Sm)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                text = stringResource(R.string.update_notice_ready, ready.update.version.toString()),
                style = MaterialTheme.typography.bodyLarge,
            )
            ready.problem?.let { problem ->
                Text(
                    text = problemText(problem),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onLater) { Text(stringResource(R.string.update_action_later)) }
                if (ready.problem == InstallProblem.PERMISSION_NEEDED) {
                    TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.update_action_open_settings)) }
                }
                FilledTonalButton(onClick = onInstall) { Text(stringResource(R.string.update_action_install)) }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun UpdateNoticePreview() {
    SetsmithTheme {
        UpdateNoticeContent(
            state = UpdateUiState(status = UpdateStatus.Ready(previewUpdate()), showNotice = true),
            onInstall = {},
            onLater = {},
            onOpenSettings = {},
        )
    }
}
