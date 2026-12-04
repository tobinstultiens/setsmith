package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.ui.R
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A duration entered as hours, minutes and seconds in three separate fields; [seconds] is the stored value.
 *
 * Only digits are accepted. Minutes and seconds typed above 59 are carried over at once (75 seconds become
 * 1:15), so the fields always show a normal time (see [TimeEntryLogic]). An empty field counts as zero.
 * Each field is announced as "Hours", "Minutes" and "Seconds". Without [showHours] only minutes (up to 99) and
 * seconds are shown, for short durations such as a rest time; the entry then stops at 99:59, so 99 minutes and
 * 60 seconds show and report 99:59 instead of a three-digit minute.
 */
@Composable
fun TimeEntry(
    seconds: Long,
    onSecondsChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showHours: Boolean = true,
) {
    Entry(seconds, { onSecondsChange(it ?: 0L) }, modifier, showHours, blankAllowed = false)
}

/**
 * A [TimeEntry] that may be left empty, for a duration that is optional (a blank field of a routine's predefined set,
 * RTN-02): a null [seconds] shows three empty fields, and emptying all three reports null. As soon as one field has a
 * number the others count as zero, as in [TimeEntry].
 */
@Composable
fun OptionalTimeEntry(
    seconds: Long?,
    onSecondsChange: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    showHours: Boolean = true,
) {
    Entry(seconds, onSecondsChange, modifier, showHours, blankAllowed = true)
}

/** What a time entry last reported, and the reports whose echo from the parent has not arrived yet. */
private class Reports(
    var last: Long?,
) {
    val pending = mutableListOf<Long?>()
}

/** The entry behind both: with [blankAllowed] three empty fields are null, otherwise zero. */
@Composable
private fun Entry(
    seconds: Long?,
    onSecondsChange: (Long?) -> Unit,
    modifier: Modifier,
    showHours: Boolean,
    blankAllowed: Boolean,
) {
    val initial = seconds?.let { TimeEntryLogic.fieldTexts(it, showHours) } ?: Triple("", "", "")
    val hours = rememberTextFieldState(initial.first)
    val minutes = rememberTextFieldState(initial.second)
    val secs = rememberTextFieldState(initial.third)
    val currentOnChange by rememberUpdatedState(onSecondsChange)
    // Typing is faster than recomposition, so an echo of an older report must not overwrite what is typed since.
    val reports = remember { Reports(seconds) }

    fun total(
        h: String,
        m: String,
        s: String,
    ): Long? =
        if (blankAllowed) {
            TimeEntryLogic.totalSecondsOrBlank(h, m, s, showHours)
        } else {
            TimeEntryLogic.totalSeconds(h, m, s, showHours)
        }

    fun typedSeconds() = total(hours.text.toString(), minutes.text.toString(), secs.text.toString())

    fun showAsParts(total: Long?) {
        val (h, m, s) = total?.let { TimeEntryLogic.fieldTexts(it, showHours) } ?: Triple("", "", "")
        hours.setTextAndPlaceCursorAtEnd(h)
        minutes.setTextAndPlaceCursorAtEnd(m)
        secs.setTextAndPlaceCursorAtEnd(s)
    }

    // Follow changes made from outside, but keep half-typed (empty) fields while the total still matches.
    LaunchedEffect(seconds) {
        when {
            typedSeconds() == seconds -> {
                reports.pending.clear()
            }

            seconds !in reports.pending -> {
                reports.pending.clear()
                reports.last = seconds
                showAsParts(seconds)
            }
        }
    }
    // Report what the user typed as seconds, carrying minutes and seconds above 59 over.
    LaunchedEffect(hours, minutes, secs) {
        snapshotFlow { Triple(hours.text.toString(), minutes.text.toString(), secs.text.toString()) }
            .collect { (h, m, s) ->
                val total = total(h, m, s)
                if (TimeEntryLogic.needsCarry(m, s, showHours)) showAsParts(total)
                if (total != reports.last) {
                    reports.last = total
                    reports.pending += total
                    currentOnChange(total)
                }
            }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    ) {
        if (showHours) {
            TimeField(hours, TimeEntryLogic.HOURS_DIGITS, stringResource(R.string.time_entry_hours))
            UnitLabel(stringResource(R.string.time_entry_hours_short))
        }
        TimeField(minutes, TimeEntryLogic.MINUTES_DIGITS, stringResource(R.string.time_entry_minutes))
        UnitLabel(stringResource(R.string.time_entry_minutes_short))
        TimeField(secs, TimeEntryLogic.SECONDS_DIGITS, stringResource(R.string.time_entry_seconds))
        UnitLabel(stringResource(R.string.time_entry_seconds_short))
    }
}

@Composable
private fun UnitLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(UNIT_WIDTH),
    )
}

@Composable
private fun TimeField(
    state: TextFieldState,
    maxDigits: Int,
    label: String,
) {
    val sanitizer =
        InputTransformation {
            val clean = TimeEntryLogic.sanitize(asCharSequence().toString(), maxDigits)
            if (clean != asCharSequence().toString()) replace(0, length, clean)
        }
    Box(
        modifier =
            Modifier
                .width(FIELD_WIDTH)
                .height(Spacing.MinTouchTarget)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            state = state,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            inputTransformation = sanitizer,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle =
                MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        HorizontalDivider(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private val FIELD_WIDTH = 56.dp
private val UNIT_WIDTH = 28.dp

@PreviewLightDark
@Composable
private fun OptionalTimeEntryPreview() {
    SetsmithTheme {
        Surface {
            OptionalTimeEntry(seconds = null, onSecondsChange = {})
        }
    }
}

@PreviewLightDark
@Composable
private fun TimeEntryPreview() {
    SetsmithTheme {
        Surface {
            TimeEntry(seconds = 3723, onSecondsChange = {})
        }
    }
}
