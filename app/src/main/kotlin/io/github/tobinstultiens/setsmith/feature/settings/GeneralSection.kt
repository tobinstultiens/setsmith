package io.github.tobinstultiens.setsmith.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlinx.coroutines.flow.drop
import java.time.format.TextStyle

/** The section "General": theme, units, first day of the week, default weight increment, keep screen on, confirm exit. */
@Composable
internal fun GeneralSection(
    state: GeneralSettingsUi,
    actions: SettingsActions,
) {
    SectionHeader(stringResource(R.string.settings_general_header))
    ChoiceRow(
        title = stringResource(R.string.settings_theme),
        choices = ThemeMode.entries.map { Choice(it, stringResource(it.label())) },
        selected = state.themeMode,
        onSelect = actions.onThemeChange,
    )
    ChoiceRow(
        title = stringResource(R.string.settings_units),
        choices = UnitSystem.entries.map { Choice(it, stringResource(it.label())) },
        selected = state.unitSystem,
        onSelect = actions.onUnitSystemChange,
    )
    val locale = LocalConfiguration.current.locales[0]
    ChoiceRow(
        title = stringResource(R.string.settings_week_start),
        choices = WeekStart.entries.map { Choice(it, it.firstDay.getDisplayName(TextStyle.FULL, locale)) },
        selected = state.weekStart,
        onSelect = actions.onWeekStartChange,
    )
    // The field starts over when the unit changes: each unit has its own increment.
    key(state.unitSystem) {
        WeightIncrementRow(state.unitSystem, state.weightIncrement, actions.onWeightIncrementChange)
    }
    SwitchRow(
        title = stringResource(R.string.settings_keep_screen_on),
        summary = stringResource(R.string.settings_keep_screen_on_summary),
        checked = state.keepScreenOn,
        onCheckedChange = actions.onKeepScreenOnChange,
    )
    SwitchRow(
        title = stringResource(R.string.settings_confirm_exit),
        summary = stringResource(R.string.settings_confirm_exit_summary),
        checked = state.confirmBeforeExit,
        onCheckedChange = actions.onConfirmBeforeExitChange,
    )
}

/**
 * The step of the weight plus and minus buttons for exercises without an increment of their own, typed in the weight
 * unit of [unit]. A number the domain accepts ([WeightIncrement.isValid]) is stored as it is typed; anything else
 * shows the error and stores nothing, so the last valid value stays.
 */
@Composable
private fun WeightIncrementRow(
    unit: UnitSystem,
    stored: Double,
    onChange: (Double?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val text = rememberTextFieldState(NumberStepperLogic.format(stored, locale))
    val currentOnChange by rememberUpdatedState(onChange)
    var typed by rememberSaveable { mutableStateOf<Double?>(stored) }
    LaunchedEffect(text, locale) {
        snapshotFlow { text.text.toString() }
            .drop(1)
            .collect {
                val number = NumberStepperLogic.parse(it, locale)
                typed = number
                currentOnChange(number)
            }
    }
    val sanitizer =
        InputTransformation {
            val clean = NumberStepperLogic.sanitize(asCharSequence().toString(), locale)
            if (clean != asCharSequence().toString()) replace(0, length, clean)
        }
    val unitLabel = stringResource(if (unit == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg, vertical = Spacing.Sm)) {
        TextField(
            state = text,
            label = { Text(stringResource(R.string.settings_weight_increment, unitLabel)) },
            isError = !WeightIncrement.isValid(typed),
            supportingText = {
                Text(
                    if (WeightIncrement.isValid(typed)) {
                        stringResource(R.string.settings_weight_increment_summary)
                    } else {
                        stringResource(
                            R.string.settings_weight_increment_error,
                            NumberStepperLogic.format(WeightIncrement.MAX_INCREMENT, locale),
                        )
                    },
                )
            },
            inputTransformation = sanitizer,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    RowDivider()
}

@StringRes
internal fun ThemeMode.label(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@StringRes
private fun UnitSystem.label(): Int =
    when (this) {
        UnitSystem.METRIC -> R.string.settings_units_metric
        UnitSystem.IMPERIAL -> R.string.settings_units_imperial
    }
