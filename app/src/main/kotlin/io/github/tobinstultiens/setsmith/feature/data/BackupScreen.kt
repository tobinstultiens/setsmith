package io.github.tobinstultiens.setsmith.feature.data

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Back up to a file, share a backup, or restore one. Stateless: everything comes from [state]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    state: BackupUiState,
    onBack: () -> Unit,
    onBackUpClick: () -> Unit,
    onShareClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onRestoreConfirm: () -> Unit,
    onRestoreDismiss: () -> Unit,
    onChooseFolderClick: () -> Unit,
    onBackUpNowClick: () -> Unit,
    onTurnOffAutomaticClick: () -> Unit,
    modifier: Modifier = Modifier,
    onExportClick: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.restartRequired) {
                        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SectionHeader(stringResource(R.string.backup_section_backup))
            ActionRow(
                title = stringResource(R.string.backup_action_save),
                summary = stringResource(R.string.backup_action_save_summary),
                enabled = !state.isBusy,
                onClick = onBackUpClick,
            )
            ActionRow(
                title = stringResource(R.string.backup_action_share),
                summary = stringResource(R.string.backup_action_share_summary),
                enabled = !state.isBusy,
                onClick = onShareClick,
            )
            AutomaticBackupSection(
                state = state.automatic,
                onChooseFolderClick = onChooseFolderClick,
                onBackUpNowClick = onBackUpNowClick,
                onTurnOffClick = onTurnOffAutomaticClick,
            )
            RestoreAndExportRows(state, onRestoreClick, onExportClick)
            Status(state)
        }
    }

    state.restoreCandidate?.let { candidate ->
        ConfirmationDialog(
            title = stringResource(R.string.backup_confirm_title),
            message = confirmationMessage(candidate),
            confirmLabel = stringResource(R.string.backup_confirm_action),
            dismissLabel = stringResource(R.string.backup_confirm_cancel),
            onConfirm = onRestoreConfirm,
            onDismiss = onRestoreDismiss,
        )
    }
}

/** The restore row and, after it, the way to the export screen. */
@Composable
private fun RestoreAndExportRows(
    state: BackupUiState,
    onRestoreClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    SectionHeader(stringResource(R.string.backup_section_restore))
    ActionRow(
        title = stringResource(R.string.backup_action_restore),
        summary = stringResource(R.string.backup_action_restore_summary),
        enabled = !state.isBusy,
        onClick = onRestoreClick,
    )
    // Export (DAT-03) is its own screen; the row is a way to it, not an action of this one.
    SectionHeader(stringResource(R.string.backup_section_export))
    ActionRow(
        title = stringResource(R.string.settings_export),
        summary = stringResource(R.string.backup_action_export_summary),
        enabled = !state.isBusy,
        onClick = onExportClick,
    )
}

/** A tappable row with a title and a summary, dimmed when disabled. */
@Composable
internal fun ActionRow(
    title: String,
    summary: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** The running action with a progress bar, or the result of the last one. Announced when it changes. */
@Composable
private fun Status(state: BackupUiState) {
    val working =
        when {
            state.restartRequired -> {
                R.string.backup_working_restoring
            }

            else -> {
                when (state.work) {
                    BackupWork.BACKING_UP -> R.string.backup_working_backing_up
                    BackupWork.CHECKING -> R.string.backup_working_checking
                    BackupWork.RESTORING -> R.string.backup_working_restoring
                    null -> null
                }
            }
        }
    val modifier =
        Modifier
            .fillMaxWidth()
            .padding(Spacing.Lg)
            .semantics { liveRegion = LiveRegionMode.Polite }
    if (working != null) {
        Column(modifier = modifier) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                text = stringResource(working),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = Spacing.Sm),
            )
        }
        return
    }
    val message = state.message ?: return
    Text(
        text = stringResource(message.text()),
        style = MaterialTheme.typography.bodyMedium,
        color = if (message.isFailure()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun confirmationMessage(candidate: BackupSummary): String {
    val createdAt = dateTimeFormat.format(candidate.createdAt)
    val message = stringResource(R.string.backup_confirm_message, createdAt, candidate.appVersion)
    return if (candidate.needsMigration) {
        message + "\n\n" + stringResource(R.string.backup_confirm_message_migration)
    } else {
        message
    }
}

internal val dateTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(ZoneId.systemDefault())

private const val DISABLED_ALPHA = 0.38f

private fun BackupMessage.isFailure(): Boolean = this !is BackupMessage.BackupSaved

private fun BackupMessage.text(): Int =
    when (this) {
        BackupMessage.BackupSaved -> {
            R.string.backup_message_saved
        }

        BackupMessage.BackupFailed -> {
            R.string.backup_message_failed
        }

        BackupMessage.RestoreFailed -> {
            R.string.backup_message_restore_failed
        }

        BackupMessage.FolderNotKept -> {
            R.string.backup_message_folder_not_kept
        }

        is BackupMessage.RestoreRefused -> {
            when (reason) {
                RestoreRefusal.NOT_A_BACKUP -> R.string.backup_message_not_a_backup
                RestoreRefusal.DAMAGED -> R.string.backup_message_damaged
                RestoreRefusal.NEWER_SCHEMA -> R.string.backup_message_newer_schema
                RestoreRefusal.NEWER_FORMAT -> R.string.backup_message_newer_format
                RestoreRefusal.UNREADABLE -> R.string.backup_message_unreadable
                RestoreRefusal.NOT_ENOUGH_SPACE -> R.string.backup_message_no_space
                RestoreRefusal.RESTORE_PENDING -> R.string.backup_message_restore_pending
            }
        }
    }

@PreviewLightDark
@Composable
private fun BackupScreenPreview() {
    SetsmithTheme {
        BackupScreen(
            state =
                BackupUiState(
                    message = BackupMessage.RestoreRefused(RestoreRefusal.NEWER_SCHEMA),
                    automatic =
                        AutomaticBackupUiState(
                            folderName = "Drive/Setsmith",
                            health =
                                AutomaticBackupHealth.FolderUnavailable(
                                    FolderProblem.PERMISSION_LOST,
                                    lastSuccessAt = Instant.parse("2026-11-30T19:45:00Z"),
                                ),
                        ),
                ),
            onBack = {},
            onBackUpClick = {},
            onShareClick = {},
            onRestoreClick = {},
            onRestoreConfirm = {},
            onRestoreDismiss = {},
            onChooseFolderClick = {},
            onBackUpNowClick = {},
            onTurnOffAutomaticClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun BackupScreenConfirmPreview() {
    SetsmithTheme {
        BackupScreen(
            state =
                BackupUiState(
                    restoreCandidate = BackupSummary(Instant.parse("2026-11-30T18:45:00Z"), "0.1.0", 1, true),
                ),
            onBack = {},
            onBackUpClick = {},
            onShareClick = {},
            onRestoreClick = {},
            onRestoreConfirm = {},
            onRestoreDismiss = {},
            onChooseFolderClick = {},
            onBackUpNowClick = {},
            onTurnOffAutomaticClick = {},
        )
    }
}
