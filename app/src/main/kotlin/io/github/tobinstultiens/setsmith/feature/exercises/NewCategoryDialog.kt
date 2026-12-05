package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.ColorChoices

/**
 * The small dialog of the exercise editor's category choice that creates a category in place (GAP-05): a name with
 * the category editor's error under the field, and the category editor's colour choice. Create stays off while the
 * name is not accepted; Done on the keyboard creates too, since the keyboard can cover the buttons.
 */
@Composable
fun NewCategoryDialog(
    state: NewCategoryUi,
    actions: NewCategoryActions,
) {
    AlertDialog(
        onDismissRequest = actions.onDismiss,
        title = { Text(stringResource(R.string.category_new)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
            ) {
                NewCategoryNameField(state.name, state.nameError, actions.onNameChange) {
                    if (state.canCreate) actions.onCreate()
                }
                Text(stringResource(R.string.category_colour), style = MaterialTheme.typography.labelLarge)
                ColorChoices(state.colors, state.color, actions.onColorChange)
            }
        },
        confirmButton = {
            TextButton(
                onClick = actions.onCreate,
                enabled = state.canCreate,
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
            ) { Text(stringResource(R.string.category_create)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismiss, modifier = Modifier.heightIn(min = Spacing.MinTouchTarget)) {
                Text(stringResource(R.string.category_cancel))
            }
        },
    )
}

/** Keeps its own text state, started from the draft, so typing is not slowed by a round trip. */
@Composable
private fun NewCategoryNameField(
    initial: String,
    error: CategoryNameError?,
    onNameChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val text = rememberTextFieldState(initial)
    val currentOnChange by rememberUpdatedState(onNameChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
    TextField(
        state = text,
        label = { Text(stringResource(R.string.category_name)) },
        isError = error != null,
        supportingText =
            error?.let {
                {
                    Text(
                        stringResource(
                            when (it) {
                                CategoryNameError.EMPTY -> R.string.category_name_empty
                                CategoryNameError.TAKEN -> R.string.category_name_taken
                            },
                        ),
                    )
                }
            },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        modifier = Modifier.fillMaxWidth(),
    )
}

@PreviewLightDark
@Composable
private fun NewCategoryDialogPreview() {
    SetsmithTheme {
        Surface {
            NewCategoryDialog(
                state =
                    NewCategoryUi(
                        name = "chest",
                        color = CategoryRules.palette[1],
                        nameError = CategoryNameError.TAKEN,
                    ),
                actions = NewCategoryActions(),
            )
        }
    }
}
