package io.github.tobinstultiens.setsmith.feature.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.AvailableUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.InstallProblem
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseAsset
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Opacity of a row that cannot be used now. */
private const val DISABLED_ALPHA = 0.38f

/** What the buttons of the section do. */
data class UpdatesActions(
    val onAutoCheckChange: (Boolean) -> Unit = {},
    val onCheckNow: () -> Unit = {},
    val onDownload: () -> Unit = {},
    val onInstall: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
)

/**
 * The section "Updates" of the settings screen (UPD-01), placed there through a slot so the settings feature does not
 * depend on this one. It obtains its own ViewModel.
 */
@Composable
fun UpdatesSection(viewModel: UpdateViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    UpdatesSectionContent(
        state = state,
        actions =
            UpdatesActions(
                onAutoCheckChange = viewModel::onAutoCheckChange,
                onCheckNow = viewModel::onCheckNow,
                onDownload = viewModel::onDownload,
                onInstall = viewModel::onInstall,
                onOpenSettings = { openUnknownSourcesSetting(context) },
            ),
    )
}

/**
 * The installed version, the automatic check switch, "Check now" with the time of the last check, the current state
 * with its action (Download, a progress bar, Install), and the release notes of a found update as plain text.
 */
@Composable
fun UpdatesSectionContent(
    state: UpdateUiState,
    actions: UpdatesActions,
) {
    val enabled = state.status != UpdateStatus.Unavailable
    SectionHeader(stringResource(R.string.update_section_header))
    InfoRow(stringResource(R.string.update_installed_version), state.installedVersion)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(
                    state.autoCheck,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = actions.onAutoCheckChange,
                ).heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        RowText(
            stringResource(R.string.update_auto_check),
            stringResource(R.string.update_auto_check_summary),
            Modifier.weight(1f),
        )
        Switch(checked = state.autoCheck, onCheckedChange = null, enabled = enabled)
    }
    HorizontalDivider()
    val checkable = state.canCheck
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = checkable, role = Role.Button, onClick = actions.onCheckNow)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .alpha(if (checkable) 1f else DISABLED_ALPHA),
    ) {
        RowText(stringResource(R.string.update_check_now), lastCheckedText(state.lastCheck), Modifier.weight(1f))
    }
    HorizontalDivider()
    StatusBlock(state.status, actions)
    WhatsNew(state.status)
}

@Composable
private fun lastCheckedText(lastCheck: Instant?): String {
    if (lastCheck == null) return stringResource(R.string.update_never_checked)
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(locale)
    return stringResource(R.string.update_last_checked, formatter.format(lastCheck.atZone(ZoneId.systemDefault())))
}

@Composable
private fun RowText(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        if (summary != null) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoRow(
    title: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .semantics(mergeDescendants = true) {},
    ) {
        RowText(title, value)
    }
    HorizontalDivider()
}

/** The state in words, with its one action; announced when it changes. */
@Composable
private fun StatusBlock(
    status: UpdateStatus,
    actions: UpdatesActions,
) {
    val text = statusText(status) ?: return
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (status is UpdateStatus.Downloading && status.totalBytes > 0) {
            val description = stringResource(R.string.update_download_progress)
            LinearProgressIndicator(
                progress = { (status.downloadedBytes.toFloat() / status.totalBytes).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            )
        }
        if (status is UpdateStatus.Ready) {
            status.problem?.let { Text(problemText(it), style = MaterialTheme.typography.bodyMedium) }
        }
        StatusAction(status, actions)
    }
    HorizontalDivider()
}

@Composable
private fun StatusAction(
    status: UpdateStatus,
    actions: UpdatesActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm, Alignment.End),
    ) {
        when (status) {
            is UpdateStatus.Available -> {
                FilledTonalButton(
                    onClick = actions.onDownload,
                ) { Text(stringResource(R.string.update_action_download)) }
            }

            is UpdateStatus.Ready -> {
                if (status.problem == InstallProblem.PERMISSION_NEEDED) {
                    TextButton(onClick = actions.onOpenSettings) {
                        Text(stringResource(R.string.update_action_open_settings))
                    }
                }
                FilledTonalButton(onClick = actions.onInstall) { Text(stringResource(R.string.update_action_install)) }
            }

            else -> {}
        }
    }
}

/** The notes of the release found, as plain text (never rendered as Markdown or with links that open). */
@Composable
private fun WhatsNew(status: UpdateStatus) {
    val update =
        when (status) {
            is UpdateStatus.Available -> status.update
            is UpdateStatus.Downloading -> status.update
            is UpdateStatus.Verifying -> status.update
            is UpdateStatus.Ready -> status.update
            is UpdateStatus.Installing -> status.update
            else -> null
        } ?: return
    if (update.notes.isBlank()) return
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Md)) {
        Text(
            text = stringResource(R.string.update_whats_new, update.version.toString()),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = update.notes,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider()
}

/** An update for the previews. */
internal val previewUpdate =
    AvailableUpdate(
        version = AppVersion(0, 3, 0),
        notes = "What's Changed\n• Routines: one screen per routine\n• Navigation drawer",
        apk = ReleaseAsset("setsmith-0.3.0.apk", 8_579_029, ""),
        checksum = ReleaseAsset("setsmith-0.3.0.apk.sha256", 85, ""),
    )

@PreviewLightDark
@Composable
private fun UpdatesSectionPreview() {
    SetsmithTheme {
        Surface {
            Column {
                UpdatesSectionContent(
                    state =
                        UpdateUiState(
                            installedVersion = "0.2.0",
                            lastCheck = Instant.parse("2026-12-05T09:30:00Z"),
                            status = UpdateStatus.Downloading(previewUpdate, 3_000_000, 8_579_029),
                        ),
                    actions = UpdatesActions(),
                )
            }
        }
    }
}
