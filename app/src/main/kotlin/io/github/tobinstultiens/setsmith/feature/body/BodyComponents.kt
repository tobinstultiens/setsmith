package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** The short label of a unit, such as "kg", or the user's own text for a custom unit. */
@Composable
internal fun unitLabel(unit: ShownUnit): String =
    when (unit.unit) {
        MeasurementUnit.KILOGRAMS, MeasurementUnit.SYSTEM_WEIGHT -> stringResource(R.string.unit_kilograms)
        MeasurementUnit.POUNDS -> stringResource(R.string.unit_pounds)
        MeasurementUnit.CENTIMETRES, MeasurementUnit.SYSTEM_LENGTH -> stringResource(R.string.unit_centimetres)
        MeasurementUnit.INCHES -> stringResource(R.string.unit_inches)
        MeasurementUnit.PERCENT -> stringResource(R.string.unit_percent)
        MeasurementUnit.CUSTOM -> unit.customText
    }

/** A value with its unit, such as "81.5 kg": at most two decimals, in the locale's notation. */
@Composable
internal fun valueWithUnit(
    value: Double,
    unit: ShownUnit,
): String =
    stringResource(R.string.body_value_with_unit, NumberStepperLogic.format(value, currentLocale()), unitLabel(unit))

@Composable
internal fun dateTimeText(dateTime: LocalDateTime): String =
    dateTime.format(
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(currentLocale()),
    )

@Composable
internal fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
    }
}

/** An overflow menu with one entry per label. */
@Composable
internal fun OverflowMenu(vararg items: Pair<String, () -> Unit>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for ((label, onClick) in items) {
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onClick()
                    },
                )
            }
        }
    }
}

/** A short message in the middle of an empty screen. */
@Composable
internal fun EmptyMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
