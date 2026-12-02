package io.github.tobinstultiens.setsmith.feature.data

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupHealth
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderProblem
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant

/** Automatic backup (DAT-02): the folder, the last backup or the problem with the folder, and the actions. */
@Composable
internal fun AutomaticBackupSection(
    state: AutomaticBackupUiState,
    onChooseFolderClick: () -> Unit,
    onBackUpNowClick: () -> Unit,
    onTurnOffClick: () -> Unit,
) {
    SectionHeader(stringResource(R.string.backup_section_automatic))
    ActionRow(
        title = stringResource(R.string.backup_automatic_folder),
        summary =
            state.folderName?.let { stringResource(R.string.backup_automatic_folder_set, it) }
                ?: stringResource(R.string.backup_automatic_folder_not_set),
        enabled = true,
        onClick = onChooseFolderClick,
    )
    if (!state.isSetUp) return
    AutomaticBackupStatus(state)
    ActionRow(
        title = stringResource(R.string.backup_automatic_now),
        summary = stringResource(R.string.backup_automatic_now_summary),
        enabled = state.canBackUpNow,
        onClick = onBackUpNowClick,
    )
    ActionRow(
        title = stringResource(R.string.backup_automatic_off),
        summary = stringResource(R.string.backup_automatic_off_summary),
        enabled = true,
        onClick = onTurnOffClick,
    )
}

/** The last automatic backup, a problem with the folder in the error colour, and the next backup. Announced when it changes. */
@Composable
private fun AutomaticBackupStatus(state: AutomaticBackupUiState) {
    val health = state.health
    val isProblem = health is AutomaticBackupHealth.FolderUnavailable || health is AutomaticBackupHealth.Failed
    val lines =
        healthLines(health) +
            when {
                state.running -> {
                    listOf(stringResource(R.string.backup_automatic_running))
                }

                health is AutomaticBackupHealth.FolderUnavailable -> {
                    emptyList()
                }

                else -> {
                    listOfNotNull(
                        state.nextRunAt?.let { stringResource(R.string.backup_automatic_next, format(it)) },
                    )
                }
            }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Md)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        if (state.running) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.Sm))
        lines.forEachIndexed { index, line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (isProblem && index == 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** The time and result of the last automatic backup, or the problem with the folder, first. */
@Composable
private fun healthLines(health: AutomaticBackupHealth): List<String> =
    when (health) {
        AutomaticBackupHealth.NotSetUp -> {
            emptyList()
        }

        AutomaticBackupHealth.NoBackupYet -> {
            listOf(stringResource(R.string.backup_automatic_none_yet))
        }

        is AutomaticBackupHealth.Succeeded -> {
            listOf(stringResource(R.string.backup_automatic_succeeded, format(health.at)))
        }

        is AutomaticBackupHealth.Failed -> {
            val failed =
                if (health.willRetry) R.string.backup_automatic_failed else R.string.backup_automatic_failed_stopped
            listOf(stringResource(failed, format(health.at))) +
                lastSaved(health.lastSuccessAt)
        }

        is AutomaticBackupHealth.FolderUnavailable -> {
            val problem =
                when (health.problem) {
                    FolderProblem.MISSING -> R.string.backup_automatic_folder_missing
                    FolderProblem.PERMISSION_LOST -> R.string.backup_automatic_permission_lost
                }
            listOf(stringResource(problem)) + lastSaved(health.lastSuccessAt)
        }
    }

@Composable
private fun lastSaved(at: Instant?): List<String> =
    listOfNotNull(at?.let { stringResource(R.string.backup_automatic_last_saved, format(it)) })

private fun format(at: Instant): String = dateTimeFormat.format(at)
