package io.github.tobinstultiens.setsmith.feature.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.DistanceConversion
import io.github.tobinstultiens.setsmith.core.domain.calc.Stepping
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalNumberStepper
import io.github.tobinstultiens.setsmith.core.ui.component.OptionalTimeEntry
import io.github.tobinstultiens.setsmith.shared.DistanceUnitChoice
import kotlin.math.roundToInt

/**
 * The fields of a set as the entry fields show them: in the exercise's weight unit and in [distanceUnit]; null is a
 * blank field.
 */
data class PredefinedSetEntryUi(
    val weight: Double? = null,
    val reps: Int? = null,
    val distance: Double? = null,
    val distanceUnit: DistanceUnit = DistanceUnit.METRES,
    val durationSeconds: Long? = null,
)

/** What the entry fields of a set do: each field's change, in the unit it shows. */
data class SetEntryActions(
    val onWeightChange: (Double?) -> Unit = {},
    val onRepsChange: (Double?) -> Unit = {},
    val onDistanceChange: (Double?) -> Unit = {},
    val onDistanceUnitChange: (DistanceUnit) -> Unit = {},
    val onDurationChange: (Long?) -> Unit = {},
)

/**
 * How an edit of the entry fields changes a set's stored values (kilograms, metres, seconds), as the predefined sets
 * editor (RTN-02) and the "Log all" review (RTN-03) both edit them. An emptied field is a blank (null) value.
 */
internal object SetEntryEdits {
    /** The weight field changed to [weight] in [system]. */
    fun weight(
        values: PredefinedSetValues,
        weight: Double?,
        system: UnitSystem,
    ): PredefinedSetValues {
        val kilograms = values.weightKg
        return values.copy(
            weightKg =
                when {
                    weight == null -> null
                    kilograms == null -> UnitConverter.toStoredKilograms(weight, system)
                    else -> UnitConverter.storedAfterEdit(kilograms, weight, system)
                },
        )
    }

    /** The reps field changed to [reps]; reps are whole numbers. */
    fun reps(
        values: PredefinedSetValues,
        reps: Double?,
    ): PredefinedSetValues = values.copy(reps = reps?.roundToInt()?.coerceAtLeast(0))

    /** The distance field changed to [distance] in the distance unit it shows. */
    fun distance(
        values: PredefinedSetValues,
        distance: Double?,
    ): PredefinedSetValues {
        val unit = values.distanceUnit ?: DistanceUnit.METRES
        val metres = values.distanceMetres
        return values.copy(
            distanceUnit = unit,
            distanceMetres =
                when {
                    distance == null -> null
                    metres == null -> DistanceConversion.toStoredMetres(distance, unit)
                    else -> DistanceConversion.storedAfterEdit(metres, distance, unit)
                },
        )
    }

    /** The distance unit changed to [unit]; the number in the field stays, it now means [unit]. */
    fun distanceUnit(
        values: PredefinedSetValues,
        unit: DistanceUnit,
    ): PredefinedSetValues {
        val previous = values.distanceUnit ?: DistanceUnit.METRES
        val shown = values.distanceMetres?.let { DistanceConversion.toDisplay(it, previous) }
        return values.copy(
            distanceUnit = unit,
            distanceMetres = shown?.let { DistanceConversion.toStoredMetres(it, unit) },
        )
    }

    /** The time entry changed to [seconds]. */
    fun duration(
        values: PredefinedSetValues,
        seconds: Long?,
    ): PredefinedSetValues = values.copy(durationSeconds = seconds?.coerceAtLeast(0))

    /** [values] as the fields show them: the weight in [system], the distance in its own unit. */
    fun shown(
        values: PredefinedSetValues,
        system: UnitSystem,
    ): PredefinedSetEntryUi {
        val unit = values.distanceUnit ?: DistanceUnit.METRES
        return PredefinedSetEntryUi(
            weight = values.weightKg?.let { UnitConverter.toDisplayWeight(it, system) },
            reps = values.reps,
            distance = values.distanceMetres?.let { DistanceConversion.toDisplay(it, unit) },
            distanceUnit = unit,
            durationSeconds = values.durationSeconds,
        )
    }
}

/**
 * The entry fields of a set of an exercise of [type], in the order weight, reps, distance, time, as on the Track tab:
 * the weight in [weightUnits] with steps of [weightIncrement]. Every field can be emptied.
 */
@Composable
internal fun SetEntryFields(
    type: ExerciseType,
    entry: PredefinedSetEntryUi,
    weightUnits: UnitSystem,
    weightIncrement: Double,
    actions: SetEntryActions,
) {
    if (type.hasWeight) {
        val unit =
            stringResource(if (weightUnits == UnitSystem.METRIC) R.string.unit_kilograms else R.string.unit_pounds)
        FieldRow(stringResource(R.string.training_weight_label, unit)) {
            OptionalNumberStepper(
                value = entry.weight,
                onValueChange = actions.onWeightChange,
                increment = weightIncrement,
                label = stringResource(R.string.training_weight),
            )
        }
    }
    if (type.hasReps) {
        FieldRow(stringResource(R.string.training_reps_label)) {
            OptionalNumberStepper(
                value = entry.reps?.toDouble(),
                onValueChange = actions.onRepsChange,
                increment = Stepping.REPS_INCREMENT,
                label = stringResource(R.string.training_reps),
            )
        }
    }
    if (type.hasDistance) {
        FieldRow(stringResource(R.string.training_distance_label)) {
            OptionalNumberStepper(
                value = entry.distance,
                onValueChange = actions.onDistanceChange,
                increment = Stepping.distanceIncrement(entry.distanceUnit),
                label = stringResource(R.string.training_distance),
            )
        }
        DistanceUnitChoice(selected = entry.distanceUnit, onSelect = actions.onDistanceUnitChange)
    }
    if (type.hasTime) {
        FieldRow(stringResource(R.string.training_time_label)) {
            OptionalTimeEntry(seconds = entry.durationSeconds, onSecondsChange = actions.onDurationChange)
        }
    }
}

@Composable
private fun FieldRow(
    label: String,
    field: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        field()
    }
}
