package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContainerColor
import io.github.tobinstultiens.setsmith.core.ui.theme.disabledButtonContentColor

/** How a button of a [PrimaryActionRow] looks. */
enum class PrimaryActionStyle {
    /** The accent colour: the main action (Save, Update). */
    Filled,

    /** A neutral tone (`outlineVariant`): the secondary action (Clear). */
    Tonal,

    /** The error colour: an action that deletes (Delete). */
    Destructive,

    /** An accent outline on the background: an action between the two others (Drop, EFF-03). */
    Outlined,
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
 * of the taller so a label that wraps at a large font size does not make them unequal. With a [third] (the Track
 * tab's Drop, EFF-03: Save, Drop, Clear) the [first] is twice as wide as each of the others, and the buttons keep less
 * padding at their sides so the three fit one row at 360 dp.
 */
@Composable
fun PrimaryActionRow(
    first: PrimaryAction,
    modifier: Modifier = Modifier,
    second: PrimaryAction? = null,
    third: PrimaryAction? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
    ) {
        val padding = if (third == null) ButtonDefaults.ContentPadding else NARROW_PADDING
        ActionButton(first, Modifier.weight(if (third == null) 1f else 2f), padding)
        if (second != null) ActionButton(second, Modifier.weight(1f), padding)
        if (third != null) ActionButton(third, Modifier.weight(1f), padding)
    }
}

/** The side padding of a button in a row of three: enough for "Delete" in a quarter of 360 dp at font scale 1.3. */
private val NARROW_PADDING = PaddingValues(horizontal = Spacing.Xs, vertical = Spacing.Sm)

@Composable
private fun ActionButton(
    action: PrimaryAction,
    modifier: Modifier,
    padding: PaddingValues,
) {
    val buttonModifier = modifier.fillMaxHeight().heightIn(min = Spacing.MinTouchTarget)
    val label: @Composable () -> Unit = {
        Text(text = action.label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
    when (action.style) {
        PrimaryActionStyle.Filled, PrimaryActionStyle.Destructive -> {
            Button(
                action.onClick,
                buttonModifier,
                action.enabled,
                colors = filledColors(destructive = action.style == PrimaryActionStyle.Destructive),
                contentPadding = padding,
            ) { label() }
        }

        PrimaryActionStyle.Outlined -> {
            OutlinedButton(
                onClick = action.onClick,
                modifier = buttonModifier,
                enabled = action.enabled,
                border =
                    BorderStroke(
                        1.dp,
                        if (action.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_BORDER_ALPHA)
                        },
                    ),
                // The accent colour for the label, as for the border (Material's default is a neutral tone).
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                        disabledContentColor = disabledButtonContentColor,
                    ),
                contentPadding = padding,
            ) { label() }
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
                        disabledContainerColor = disabledButtonContainerColor,
                        disabledContentColor = disabledButtonContentColor,
                    ),
                contentPadding = padding,
            ) { label() }
        }
    }
}

/** The colours of a filled button: the accent, or `error` for a destructive action; disabled as the other buttons. */
@Composable
private fun filledColors(destructive: Boolean): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    return ButtonDefaults.buttonColors(
        containerColor = if (destructive) scheme.error else scheme.primary,
        contentColor = if (destructive) scheme.onError else scheme.onPrimary,
        disabledContainerColor = disabledButtonContainerColor,
        disabledContentColor = disabledButtonContentColor,
    )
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
                PrimaryActionRow(
                    first = PrimaryAction("Save", {}),
                    second = PrimaryAction("Drop", {}, PrimaryActionStyle.Outlined),
                    third = PrimaryAction("Clear", {}, PrimaryActionStyle.Tonal),
                )
            }
        }
    }
}

/** Material's opacity of a disabled outline. */
private const val DISABLED_BORDER_ALPHA = 0.12f
