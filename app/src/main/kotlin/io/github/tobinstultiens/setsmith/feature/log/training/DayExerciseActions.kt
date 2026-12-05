package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The test tags of the three actions under the day's exercise list. */
internal const val DAY_ADD_EXERCISE_TAG = "dayExercises-addExercise"
internal const val DAY_ADD_TO_SUPERSET_TAG = "dayExercises-addToSuperset"
internal const val DAY_HOME_TAG = "dayExercises-home"

/**
 * What the three actions under the day's exercise list do (GAP-03): [onAddExercise] opens the exercise picker for the
 * day, [onAddToSuperset] starts the superset flow with the current exercise, [onHome] returns to the day on the home
 * screen. The list closes itself first.
 */
data class DayExerciseActions(
    val onAddExercise: () -> Unit = {},
    val onAddToSuperset: () -> Unit = {},
    val onHome: () -> Unit = {},
)

/**
 * "Add exercise", "Add to superset" and "Home" after a divider, each 48 dp high with icon and label. [canAddToSuperset]
 * is false while the current exercise has no set that day, as it is not part of the day (and so not of a superset)
 * before its first set; the action is shown dimmed and does nothing then.
 */
@Composable
internal fun DayExerciseActionRows(
    canAddToSuperset: Boolean,
    actions: DayExerciseActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ActionRow(SetsmithIcons.Add, R.string.action_add_exercise, true, actions.onAddExercise, DAY_ADD_EXERCISE_TAG)
        ActionRow(
            icon = SetsmithIcons.Link,
            label = R.string.home_selection_add_to_superset,
            enabled = canAddToSuperset,
            onClick = actions.onAddToSuperset,
            tag = DAY_ADD_TO_SUPERSET_TAG,
        )
        ActionRow(SetsmithIcons.Home, R.string.training_exercises_home, true, actions.onHome, DAY_HOME_TAG)
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val color = MaterialTheme.colorScheme.onSurface
    val tint = if (enabled) color else color.copy(alpha = DISABLED_ALPHA)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(tag)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = Spacing.MinTouchTarget)
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
    ) {
        // The row is the button and reads its label; the icon only decorates it.
        Icon(icon, contentDescription = null, tint = tint)
        Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

private const val DISABLED_ALPHA = 0.38f
