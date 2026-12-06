package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/**
 * A row to pick one effort of 6 to 10 or none (EFF-02): [label] at the start in the accent colour, the five choices
 * at the end as round 48 dp buttons. At most one is [selected]; tapping another calls [onSelect] with it, tapping the
 * chosen one calls it with null (the row is optional). The chosen one is filled in the accent colour, the others are
 * outlined. TalkBack reads the choices as one group named [groupDescription] ("Effort, 6 to 10"), each by its
 * number with its selected state; [label] is only drawn, the group's name says it. At 360 dp the row is one line up
 * to font scale 1.3; when the label and the choices do not fit one line (larger fonts) the choices go under the
 * label instead of cutting it. The Track tab's effort row; a routine's target effort reuses it (EFF-04).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffortChoiceRow(
    label: String,
    selected: Effort?,
    onSelect: (Effort?) -> Unit,
    groupDescription: String,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.Xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            // The group's name says "Effort"; TalkBack skips the drawn label so it is not read twice.
            modifier = Modifier.padding(end = Spacing.Sm).semantics { hideFromAccessibility() },
        )
        Row(
            modifier = Modifier.selectableGroup().semantics { contentDescription = groupDescription },
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
        ) {
            for (effort in Effort.all) {
                EffortChoice(
                    effort = effort,
                    isSelected = effort == selected,
                    onClick = { onSelect(if (effort == selected) null else effort) },
                )
            }
        }
    }
}

/** One choice: its number in a 48 dp circle, filled in the accent colour when chosen, else outlined. */
@Composable
private fun EffortChoice(
    effort: Effort,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(Spacing.MinTouchTarget)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else colors.surface)
                .border(1.dp, if (isSelected) colors.primary else colors.outline, CircleShape)
                // No radio button role: Android gives a chosen radio button no click action, and a tap on the chosen
                // effort has to clear it, with TalkBack too. TalkBack reads "8, selected" or "8, not selected".
                .selectable(selected = isSelected, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = effort.value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = if (isSelected) colors.onPrimary else colors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@PreviewLightDark
@Composable
private fun EffortChoiceRowPreview() {
    SetsmithTheme {
        Surface {
            Column {
                EffortChoiceRow("Effort", selected = null, onSelect = {}, groupDescription = "Effort, 6 to 10")
                EffortChoiceRow("Effort", selected = Effort.of(8), onSelect = {}, groupDescription = "Effort, 6 to 10")
            }
        }
    }
}
