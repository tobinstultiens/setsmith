package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.core.os.ConfigurationCompat
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.text.NumberFormat
import java.util.Locale

/** The locale the texts are shown in, read so that a configuration change recomposes. */
@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** How the editor shows a weight: up to 2 decimals, no grouping. */
internal fun weightFormat(locale: Locale): NumberFormat =
    NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 2
        isGroupingUsed = false
    }

@StringRes
internal fun UnitSystem.weightLabel(): Int =
    when (this) {
        UnitSystem.METRIC -> R.string.unit_kilograms
        UnitSystem.IMPERIAL -> R.string.unit_pounds
    }

@StringRes
internal fun SetField.label(): Int =
    when (this) {
        SetField.WEIGHT -> R.string.exercise_field_weight
        SetField.REPS -> R.string.exercise_field_reps
        SetField.DISTANCE -> R.string.exercise_field_distance
        SetField.TIME -> R.string.exercise_field_time
    }

/** The name of an exercise type, as the editor offers it. */
@StringRes
internal fun ExerciseType.label(): Int =
    when (this) {
        ExerciseType.WEIGHT_AND_REPS -> R.string.exercise_type_weight_and_reps
        ExerciseType.DISTANCE_AND_TIME -> R.string.exercise_type_distance_and_time
        ExerciseType.WEIGHT_AND_DISTANCE -> R.string.exercise_type_weight_and_distance
        ExerciseType.WEIGHT_AND_TIME -> R.string.exercise_type_weight_and_time
        ExerciseType.REPS_AND_DISTANCE -> R.string.exercise_type_reps_and_distance
        ExerciseType.REPS_AND_TIME -> R.string.exercise_type_reps_and_time
        ExerciseType.WEIGHT -> R.string.exercise_type_weight
        ExerciseType.REPS -> R.string.exercise_type_reps
        ExerciseType.DISTANCE -> R.string.exercise_type_distance
        ExerciseType.TIME -> R.string.exercise_type_time
    }

/** The name on a "What you log" toggle. */
@StringRes
internal fun SetField.toggleLabel(): Int =
    when (this) {
        SetField.WEIGHT -> R.string.exercise_type_weight
        SetField.REPS -> R.string.exercise_type_reps
        SetField.DISTANCE -> R.string.exercise_type_distance
        SetField.TIME -> R.string.exercise_type_time
    }
