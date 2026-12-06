package io.github.tobinstultiens.setsmith.feature.log.copy

import io.github.tobinstultiens.setsmith.core.domain.calc.SetError
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * The copy screen (LOG-08): the sets logged on [source], per exercise in the day's order, to copy to [target].
 * [isLoading] is true until the source day was read. [editor] is the open dialog that changes a set's values for the
 * copy; [message] says why the last Copy did not happen; [isFinished] is true once the sets were copied, and the
 * screen then closes. [sourceSupersets] are the supersets of [source] read with its sets (LOG-11): the copy recreates
 * each one whose copied members are at least two, and refuses if they changed meanwhile. [showEffort] is whether a
 * set shows its effort marker ("Track effort", EFF-02): the effort it was logged with, which its copy does not get.
 */
data class CopyWorkoutUiState(
    val source: LocalDate,
    val target: LocalDate,
    val isLoading: Boolean = true,
    val exercises: List<CopyExerciseUi> = emptyList(),
    val sourceSupersets: List<Superset> = emptyList(),
    val editor: CopySetEditorUi? = null,
    val message: CopyMessage? = null,
    val isCopying: Boolean = false,
    val isFinished: Boolean = false,
    val showEffort: Boolean = true,
    /** How many sets are ticked to be copied, a set with its drops once (`WorkoutTicks.tickedCount`, EFF-03). */
    val tickedCount: Int = exercises.sumOf { exercise -> exercise.sets.count { it.isTicked && !it.isDrop } },
    /** How many planned sets are ticked (EFF-06, `WorkoutTicks.tickedPlannedCount`): copied, they stay planned. */
    val tickedPlannedCount: Int = 0,
) {
    val canCopy: Boolean get() = !isLoading && !isCopying && !isFinished && tickedCount + tickedPlannedCount > 0

    /** The source day has no sets (any more); there is nothing to copy. */
    val isSourceEmpty: Boolean get() = !isLoading && exercises.isEmpty()
}

/** One exercise of the source day with its sets; weights are shown in [weightUnits] (`WeightUnitRules.resolve`). */
data class CopyExerciseUi(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val sets: List<CopySetUi>,
) {
    val isAllTicked: Boolean get() = sets.all { it.isTicked }

    val isNoneTicked: Boolean get() = sets.none { it.isTicked }
}

/**
 * One set of the source day, numbered from 1 within its exercise. [logged] is the set as it is stored; [values] are
 * what its copy gets, which differ from it when [isChanged]. [isTicked] is whether it is copied. A drop ([isDrop],
 * EFF-03) carries the number of its set and is ticked with it.
 */
data class CopySetUi(
    val number: Int,
    val logged: WorkoutSet,
    val values: SetValues,
    val isTicked: Boolean,
    val isChanged: Boolean,
    val isDrop: Boolean = false,
) {
    /** The set as its copy will be, for showing it. */
    val shown: WorkoutSet
        get() =
            logged.copy(
                weightKg = values.weightKg,
                reps = values.reps,
                distanceMetres = values.distanceMetres,
                distanceUnit = values.distanceUnit,
                durationSeconds = values.durationSeconds,
            )
}

/**
 * The dialog that changes the values of set [number] of [exerciseName] for the copy only, with the fields of the
 * Track tab for its [type]: [weight] in [weightUnits] with steps of [weightIncrement], [reps], [distance] in
 * [distanceUnit], [durationSeconds]. [error] is why the values cannot be used, as on the Track tab.
 */
data class CopySetEditorUi(
    val setId: Long,
    val number: Int,
    val exerciseName: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val weightIncrement: Double,
    val weight: Double,
    val reps: Int,
    val distance: Double,
    val distanceUnit: DistanceUnit,
    val durationSeconds: Long,
    val error: SetError?,
) {
    val canSave: Boolean get() = error == null
}

/** Why the last Copy did not happen. */
enum class CopyMessage {
    /** The source day changed since it was shown; nothing was copied and the screen shows it as it is now. */
    SOURCE_CHANGED,

    /** A changed set had no value above zero; nothing was copied. */
    INVALID,
}

/**
 * The values changed for the copy, by set id, as one string in the saved state. Doubles are kept as their raw bits,
 * so a value survives rotation and process death exactly.
 */
internal object CopyEdits {
    fun encode(edits: Map<Long, SetValues>): String =
        edits.entries.joinToString(";") { (id, values) ->
            listOf(
                id,
                values.weightKg.toRawBits(),
                values.reps,
                values.distanceMetres.toRawBits(),
                values.distanceUnit.name,
                values.durationSeconds,
            ).joinToString(",")
        }

    /** The edits in [text]; an entry this version cannot read is left out. */
    fun decode(text: String): Map<Long, SetValues> =
        text
            .split(';')
            .mapNotNull { entry ->
                val parts = entry.split(',')
                if (parts.size != FIELDS) return@mapNotNull null
                val fields = parts.iterator()
                val id = fields.next().toLongOrNull() ?: return@mapNotNull null
                val values =
                    runCatching {
                        // In the order encode writes them.
                        SetValues(
                            weightKg = Double.fromBits(fields.next().toLong()),
                            reps = fields.next().toInt(),
                            distanceMetres = Double.fromBits(fields.next().toLong()),
                            distanceUnit = DistanceUnit.valueOf(fields.next()),
                            durationSeconds = fields.next().toLong(),
                        )
                    }.getOrNull() ?: return@mapNotNull null
                id to values
            }.toMap()

    private const val FIELDS = 6
}
