package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * What a drop's row (EFF-03) shows and reads instead of a set's: [arrow] where the set number is, [mark] in the
 * effort marker's column, and [lead], what TalkBack reads first ("drop of set 3", or "drop" without a set number).
 * Public so the lists in `:app` that do not use [SetColumnsRow] (the calendar's list view) say it the same way.
 */
class DropTexts(
    val arrow: String,
    val mark: String,
    val lead: String,
)

/** The texts of a drop's row of the set numbered [number] (null in a list without set numbers). */
@Composable
fun dropTexts(number: Int?): DropTexts =
    DropTexts(
        arrow = stringResource(R.string.set_row_drop_arrow),
        mark = stringResource(R.string.set_row_drop),
        lead =
            if (number != null) {
                stringResource(R.string.set_row_drop_of, number)
            } else {
                stringResource(R.string.set_row_drop)
            },
    )

/** The background of a row: [rowColor], and for a drop that is neither selected nor in error a light neutral tint. */
internal fun ColorScheme.setRowColor(
    isError: Boolean,
    isSelected: Boolean,
    isDrop: Boolean,
): Color =
    if (isDrop && !isError && !isSelected) {
        surfaceVariant.copy(alpha = DROP_TINT_ALPHA).compositeOver(surface)
    } else {
        rowColor(isError, isSelected)
    }

/**
 * The background a [SetColumnsRow] with [isError] (and not selected, not a drop) has, for the lines a caller draws
 * under the row as part of it (the plan line of the "Log all" review), so they share the row's error tint.
 */
@Composable
@ReadOnlyComposable
fun setRowBackground(isError: Boolean): Color = MaterialTheme.colorScheme.rowColor(isError, isSelected = false)

/** A touch row's tap ([onClick]) and press and hold ([onLongClick], named [onLongClickLabel]), or null without a tap. */
@OptIn(ExperimentalFoundationApi::class)
internal fun rowClick(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?,
): Modifier? =
    onClick?.let {
        Modifier.combinedClickable(
            role = Role.Button,
            onClick = it,
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
        )
    }

/**
 * The checkbox of set [number] ("Mark set N complete" for TalkBack), or for a drop ([isDrop]) an empty place of the
 * same size, so its values line up with the rows around it: the set's tick stands for the chain (EFF-03).
 */
@Composable
internal fun CompletedSlot(
    isDrop: Boolean,
    number: Int?,
    isCompleted: Boolean,
    onCompletedChange: (Boolean) -> Unit,
) {
    if (isDrop) {
        Spacer(Modifier.size(Spacing.MinTouchTarget))
        return
    }
    val description =
        if (number != null) {
            stringResource(R.string.set_row_complete, number)
        } else {
            stringResource(R.string.set_row_complete_unnumbered)
        }
    Checkbox(
        checked = isCompleted,
        onCheckedChange = onCompletedChange,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

/** How strongly a drop's row is tinted: half of the neutral surface variant over the surface. */
private const val DROP_TINT_ALPHA = 0.5f
