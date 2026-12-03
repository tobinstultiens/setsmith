package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryDeletionRules
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryRangeProblem
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * The second step: the numbers again and a clearly destructive button. For all history the button works only once
 * the word shown is typed.
 */
@Composable
internal fun ConfirmationStep(
    confirmation: HistoryConfirmation,
    typedWord: String,
    isDeleting: Boolean,
    actions: DeleteHistoryActions,
) {
    val word = stringResource(R.string.delete_history_confirm_word)
    val wordTyped = !confirmation.needsTypedWord || HistoryDeletionRules.isWordTyped(typedWord, word)
    val counts = confirmation.counts
    val title =
        if (confirmation.needsTypedWord) {
            R.string.delete_history_confirm_all_title
        } else {
            R.string.delete_history_confirm_title
        }
    AlertDialog(
        onDismissRequest = actions.onDismissConfirmation,
        title = {
            Text(stringResource(title))
        },
        text = {
            Column {
                countLines(counts, confirmation.scope).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Text(
                    stringResource(R.string.delete_history_confirm_undo),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = Spacing.Sm),
                )
                if (confirmation.needsTypedWord) {
                    Text(
                        stringResource(R.string.delete_history_confirm_type, word),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = Spacing.Sm),
                    )
                    ConfirmationWordField(typedWord, actions.onTypedWordChange)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { actions.onConfirmDelete(word) },
                enabled = wordTyped && !isDeleting,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(
                    if (counts.sets > 0) {
                        pluralStringResource(R.plurals.delete_history_confirm_button, counts.sets, counts.sets)
                    } else {
                        stringResource(R.string.delete_history_confirm_button_comments)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissConfirmation) {
                Text(stringResource(R.string.delete_history_confirm_cancel))
            }
        },
    )
}

/** The field the word is typed into; it starts with what was typed before (kept across a restore). */
@Composable
private fun ConfirmationWordField(
    typedWord: String,
    onChange: (String) -> Unit,
) {
    val field = rememberTextFieldState(typedWord)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect(onChange)
    }
    OutlinedTextField(
        state = field,
        label = { Text(stringResource(R.string.delete_history_confirm_field)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.Sm),
    )
}

/** The numbers of [counts], one line each, as the screen and the confirmation show them. */
@Composable
internal fun countLines(
    counts: HistoryCounts,
    scope: HistoryScope,
): List<String> =
    buildList {
        add(pluralStringResource(R.plurals.delete_history_count_sets, counts.sets, counts.sets))
        if (counts.sets > 0) {
            add(
                pluralStringResource(
                    R.plurals.delete_history_count_sets_with_comments,
                    counts.setsWithComments,
                    counts.setsWithComments,
                ),
            )
            add(
                pluralStringResource(
                    R.plurals.delete_history_count_emptied_days,
                    counts.emptiedDays,
                    counts.emptiedDays,
                ),
            )
        }
        if (scope is HistoryScope.OneExercise) {
            add(stringResource(R.string.delete_history_count_workout_comments_kept))
        } else {
            add(
                pluralStringResource(
                    R.plurals.delete_history_count_workout_comments,
                    counts.workoutComments,
                    counts.workoutComments,
                ),
            )
            // Workout times (LOG-10) go with the workout comments of the same days.
            add(
                pluralStringResource(
                    R.plurals.delete_history_count_workout_times,
                    counts.workoutTimes,
                    counts.workoutTimes,
                ),
            )
        }
    }
