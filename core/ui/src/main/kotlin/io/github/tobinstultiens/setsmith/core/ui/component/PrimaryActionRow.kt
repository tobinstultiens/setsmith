package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** How a button of a [PrimaryActionRow] looks. */
enum class PrimaryActionStyle {
    /** The accent colour: the main action (Save, Update). */
    Filled,

    /** A neutral tone (`outlineVariant`): the secondary action (Clear). */
    Tonal,

    /** The error colour: an action that deletes (Delete). */
    Destructive,
}

/** One button of a [PrimaryActionRow]; [label] is the text, supplied by the caller. */
data class PrimaryAction(
    val label: String,
    val onClick: () -> Unit,
    val style: PrimaryActionStyle = PrimaryActionStyle.Filled,
    val enabled: Boolean = true,
)

/**
 * The main action of an entry screen: one or two buttons of equal width across the full width, directly under the
 * inputs (Save and Clear; Update and Delete). Every button is at least 48 dp high; with two, the row takes the height
 * of the taller so a label that wraps at a large font size does not make them unequal.
 */
@Composable
fun PrimaryActionRow(
    first: PrimaryAction,
    modifier: Modifier = Modifier,
    second: PrimaryAction? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        ActionButton(first, Modifier.weight(1f))
        if (second != null) ActionButton(second, Modifier.weight(1f))
    }
}

@Composable
private fun ActionButton(
    action: PrimaryAction,
    modifier: Modifier,
) {
    val buttonModifier = modifier.fillMaxHeight().heightIn(min = Spacing.MinTouchTarget)
    val label: @Composable () -> Unit = {
        Text(text = action.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
    when (action.style) {
        PrimaryActionStyle.Filled -> {
            Button(action.onClick, buttonModifier, action.enabled) { label() }
        }

        PrimaryActionStyle.Tonal -> {
            // The theme has no secondary colours: a neutral tone from the rule colour, not Material's default purple.
            FilledTonalButton(
                onClick = action.onClick,
                modifier = buttonModifier,
                enabled = action.enabled,
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.outlineVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
            ) { label() }
        }

        PrimaryActionStyle.Destructive -> {
            Button(
                onClick = action.onClick,
                modifier = buttonModifier,
                enabled = action.enabled,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
            ) { label() }
        }
    }
}

@PreviewLightDark
@Composable
private fun PrimaryActionRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                PrimaryActionRow(
                    first = PrimaryAction("Save", {}),
                    second = PrimaryAction("Clear", {}, PrimaryActionStyle.Tonal),
                )
                PrimaryActionRow(
                    first = PrimaryAction("Update", {}),
                    second = PrimaryAction("Delete", {}, PrimaryActionStyle.Destructive),
                )
                PrimaryActionRow(first = PrimaryAction("Log all", {}))
            }
        }
    }
}
