package io.github.tobinstultiens.setsmith.shared

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** The distance unit of an entry field (the Track tab, a routine's predefined sets): one segment per unit. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistanceUnitChoice(
    selected: DistanceUnit,
    onSelect: (DistanceUnit) -> Unit,
) {
    val labels = unitLabels()
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        DistanceUnit.entries.forEachIndexed { index, unit ->
            SegmentedButton(
                selected = unit == selected,
                onClick = { onSelect(unit) },
                shape = SegmentedButtonDefaults.itemShape(index, DistanceUnit.entries.size),
                modifier = Modifier.heightIn(min = Spacing.MinTouchTarget),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.primary,
                    ),
            ) {
                Text(
                    when (unit) {
                        DistanceUnit.METRES -> labels.metres
                        DistanceUnit.KILOMETRES -> labels.kilometres
                        DistanceUnit.MILES -> labels.miles
                        DistanceUnit.FEET -> labels.feet
                    },
                )
            }
        }
    }
}
