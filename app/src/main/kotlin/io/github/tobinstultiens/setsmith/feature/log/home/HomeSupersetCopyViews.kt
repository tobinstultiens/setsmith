package io.github.tobinstultiens.setsmith.feature.log.home

import android.content.res.Resources
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ColorChoices
import io.github.tobinstultiens.setsmith.shared.SupersetLabel
import io.github.tobinstultiens.setsmith.shared.supersetBar

// "Copy superset" and the messages of superset changes on the home screen (LOG-11).

/** The test tag of an entry of "Copy superset". */
fun copySupersetEntryTag(supersetId: Long) = "copy-superset-$supersetId"

/** Shows the superset [message] once in [snackbar], then tells [onShown]. */
@Composable
internal fun SupersetMessages(
    snackbar: SnackbarHostState,
    message: SupersetMessage?,
    onShown: () -> Unit,
) {
    val resources = LocalResources.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(supersetMessageText(message, resources))
            currentOnShown()
        }
    }
}

/** The text of [message]. */
internal fun supersetMessageText(
    message: SupersetMessage,
    resources: Resources,
): String =
    when (message) {
        is SupersetMessage.Copied -> {
            resources.getQuantityString(R.plurals.copy_superset_done, message.setCount, message.setCount)
        }

        SupersetMessage.CopyChanged -> {
            resources.getString(R.string.copy_superset_changed)
        }

        SupersetMessage.NothingToCopy -> {
            resources.getString(R.string.copy_superset_nothing)
        }

        SupersetMessage.Refused -> {
            resources.getString(R.string.superset_refused)
        }
    }

/**
 * "Copy superset": the supersets of the latest workouts before the selected day, newest first, each with its name,
 * date and exercises. Choosing one copies it to the selected day.
 */
@Composable
internal fun CopySupersetDialog(
    list: CopySupersetListUi,
    actions: HomeSupersetActions,
) {
    val locale = LocalConfiguration.current.locales[0]
    AlertDialog(
        onDismissRequest = actions.onCopyDismiss,
        title = { Text(stringResource(R.string.copy_superset_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (list.entries.isEmpty()) {
                    Text(stringResource(R.string.copy_superset_empty))
                } else {
                    Text(
                        text = stringResource(R.string.copy_superset_message),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Spacing.Sm),
                    )
                }
                for (entry in list.entries) {
                    val superset = entry.superset
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(copySupersetEntryTag(superset.id))
                                .clickable(role = Role.Button) { actions.onCopyPick(entry) }
                                .heightIn(min = Spacing.MinTouchTarget)
                                .supersetBar(superset.color)
                                .padding(start = Spacing.Md, top = Spacing.Sm, bottom = Spacing.Sm),
                    ) {
                        Text(superset.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = transferDate(superset.date, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(entry.exerciseNames.joinToString(", "), style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = actions.onCopyDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
