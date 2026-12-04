package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryAction
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionRow
import io.github.tobinstultiens.setsmith.core.ui.component.PrimaryActionStyle
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * The empty day: a short message in the upper half and, in the lower half where the thumb is, "Start new workout" and,
 * when there is an earlier workout to copy ([onCopyPreviousClick] not null), "Copy previous workout", one under the
 * other and as wide as the screen.
 */
@Composable
internal fun EmptyDay(
    onStartWorkoutClick: () -> Unit,
    onCopyPreviousClick: (() -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxSize().padding(vertical = Spacing.Lg).testTag(EMPTY_DAY_TAG)) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Lg),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
            PrimaryActionRow(
                first = PrimaryAction(stringResource(R.string.home_start_workout), onStartWorkoutClick),
            )
            if (onCopyPreviousClick != null) {
                PrimaryActionRow(
                    first =
                        PrimaryAction(
                            stringResource(R.string.menu_copy_previous_workout),
                            onCopyPreviousClick,
                            PrimaryActionStyle.Tonal,
                        ),
                )
            }
        }
    }
}

/** The test tag of the empty day. */
internal const val EMPTY_DAY_TAG = "home_empty_day"

@PreviewLightDark
@Composable
private fun EmptyDayPreview() {
    SetsmithTheme { EmptyDay(onStartWorkoutClick = {}, onCopyPreviousClick = {}) }
}
