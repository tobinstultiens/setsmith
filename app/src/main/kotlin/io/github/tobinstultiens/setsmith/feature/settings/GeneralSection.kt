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
import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.core.ui.component.NumberStepperLogic
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import kotlinx.coroutines.flow.drop
import java.time.format.TextStyle

/**
 * The section "General": theme, units, first day of the week, default weight increment, default bar weight and the
 * plates of the plate calculator (TLS-03), keep screen on, confirm exit.
 */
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
    WeekStartRow(state.weekStartChoice, state.phoneWeekStart, actions.onWeekStartChange)
    WeightIncrementRow(state.unitSystem, state.weightIncrement, actions.onWeightIncrementChange)
    BarWeightRow(state.unitSystem, state.defaultBarWeight, actions.onDefaultBarWeightChange)
    LinkRow(
        title = stringResource(R.string.settings_plates),
        summary = stringResource(R.string.settings_plates_summary),
        onClick = actions.onPlatesClick,
    )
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
 * The step of the weight plus and minus buttons for exercises without an increment of their own, in the weight unit
 * of [unit]. A number the domain accepts ([WeightIncrement.isValid]) is stored when OK is tapped; OK stays disabled
 * for anything else, so the last valid value stays.
 */
@Composable
private fun WeightIncrementRow(
    unit: UnitSystem,
    stored: Double,
    onChange: (Double?) -> Unit,
) {
    NumberSettingRow(
        title = stringResource(R.string.settings_weight_increment),
        value = stored,
        unit = stringResource(if (unit == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds),
        hint = stringResource(R.string.settings_weight_increment_summary),
        error = { stringResource(R.string.settings_weight_increment_error, it) },
        maximum = WeightIncrement.MAX_INCREMENT,
        isValid = WeightIncrement::isValid,
        onChange = onChange,
    )
}

/**
 * The bar the plate calculator (TLS-03) uses for exercises without a bar of their own, in the weight unit of [unit],
 * stored like the increment when [BarWeight.isValid] accepts it.
 */
@Composable
private fun BarWeightRow(
    unit: UnitSystem,
    stored: Double,
    onChange: (Double?) -> Unit,
) {
    NumberSettingRow(
        title = stringResource(R.string.settings_bar_weight),
        value = stored,
        unit = stringResource(if (unit == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds),
        hint = stringResource(R.string.settings_bar_weight_summary),
        error = { stringResource(R.string.settings_bar_weight_error, it) },
        maximum = BarWeight.MAX_WEIGHT,
        isValid = BarWeight::isValid,
        onChange = onChange,
    )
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

/**
 * The first day of the week: "Phone default" with the day it means now in brackets, then the seven days. The row
 * shows the effective day and says when it is the phone's.
 */
@Composable
private fun WeekStartRow(
    choice: WeekStart?,
    phoneDefault: WeekStart?,
    onChange: (WeekStart?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]

    fun WeekStart.dayName() = firstDay.getDisplayName(TextStyle.FULL, locale)
    val phoneDay = phoneDefault?.dayName()
    ChoiceRow(
        title = stringResource(R.string.settings_week_start),
        choices =
            listOf(
                Choice<WeekStart?>(
                    null,
                    phoneDay?.let { stringResource(R.string.settings_week_start_phone_default, it) }
                        ?: stringResource(R.string.settings_week_start_phone_default_unknown),
                ),
            ) +
                WeekStart.entries.map { Choice<WeekStart?>(it, it.dayName()) },
        selected = choice,
        onSelect = onChange,
        summary =
            when {
                choice != null -> choice.dayName()
                phoneDay != null -> stringResource(R.string.settings_week_start_phone_summary, phoneDay)
                else -> ""
            },
    )
}
