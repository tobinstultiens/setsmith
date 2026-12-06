package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import java.time.LocalDate

/** A volume as shared: [amount] in the weight unit of [units], rounded like the screens round weights. */
data class SharedVolume(
    val amount: Double,
    val units: UnitSystem,
)

/**
 * One exercise of a shared workout: its [sets] numbered from 1 in the day's order, with their comments, and its
 * weights in [weightUnits] (`WeightUnitRules.resolve`). [setCount] is there when set counts are shared; [volume] when
 * the volume is shared and the exercise records weight and reps.
 */
data class SharedExercise(
    val name: String,
    val type: ExerciseType,
    val weightUnits: UnitSystem,
    val sets: List<NumberedSet>,
    val setCount: Int? = null,
    val volume: SharedVolume? = null,
)

/** The totals of the shared day: its [setCount] and its [volume], each only when it is shared and applies. */
data class SharedDayTotals(
    val setCount: Int? = null,
    val volume: SharedVolume? = null,
)

/**
 * What "Share workout" (LOG-08) puts into the shared text, in this order: the [date], the [workoutComment], every
 * exercise in the day's order with its sets, and the day's [totals]. The words and the layout are the screen's.
 */
data class WorkoutShare(
    val date: LocalDate,
    val workoutComment: String?,
    val exercises: List<SharedExercise>,
    val totals: SharedDayTotals?,
)

/** Decides what a shared workout contains (LOG-08). See `docs/calculations.md`, "Sharing a workout". */
object WorkoutSharing {
    /**
     * The shared workout of [date] from its [sets] (in any order; those of other dates are ignored), the [exercises]
     * they belong to, its [workoutComment] and the app's unit system [appSystem], with what [options] add:
     *
     * - Exercises in the day's workout order ([WorkoutOrder]), each with all its sets numbered from 1 and their
     *   comments; weights in the exercise's resolved unit, distances in the unit each set was entered in.
     * - Set counts: per exercise and for the day.
     * - Volume ([WorkoutTotals.volumeKg]): per weight-and-reps exercise in its own unit, and for the day the sum of
     *   those exercises in the app's unit system; a day without such an exercise has no volume.
     *
     * Sets of an exercise that is not in [exercises] are left out, and so are planned sets (EFF-01). A set with its
     * drops is one set in the counts; a drop carries the number of its set ([DropChains.numbered]) and counts in the
     * volume.
     *
     * A set keeps its effort (EFF-02, shown as "60 kg × 8 @8") only when [includeEffort] ("Track effort" is on);
     * otherwise every shared set has none, and the stored efforts are not touched.
     */
    fun content(
        date: LocalDate,
        sets: List<WorkoutSet>,
        exercises: Collection<Exercise>,
        workoutComment: String?,
        appSystem: UnitSystem,
        options: WorkoutShareOptions,
        includeEffort: Boolean = true,
    ): WorkoutShare {
        val byId = exercises.associateBy { it.id }
        val day = WorkoutOrder.sort(PlannedSets.done(sets).filter { it.date == date && it.exerciseId in byId })
        val volumes = mutableListOf<Double>()
        val shared =
            day.groupBy { it.exerciseId }.map { (exerciseId, exerciseSets) ->
                val exercise = byId.getValue(exerciseId)
                val units = WeightUnitRules.resolve(exercise.weightUnit, appSystem)
                val volumeKg = WorkoutTotals.of(exercise.type, exerciseSets).volumeKg
                volumeKg?.let(volumes::add)
                SharedExercise(
                    name = exercise.name,
                    type = exercise.type,
                    weightUnits = units,
                    sets =
                        DropChains.numbered(exerciseSets).map { numbered ->
                            if (includeEffort) numbered else numbered.copy(set = numbered.set.copy(effort = null))
                        },
                    setCount = DropChains.count(exerciseSets).takeIf { options.includeSetCounts },
                    volume = volumeKg?.takeIf { options.includeVolume }?.let { volumeIn(it, units) },
                )
            }
        val totals =
            SharedDayTotals(
                setCount = DropChains.count(day).takeIf { options.includeSetCounts },
                volume =
                    if (options.includeVolume && volumes.isNotEmpty()) {
                        volumeIn(volumes.sum().roundedTo(UnitConverter.STORED_DECIMALS), appSystem)
                    } else {
                        null
                    },
            )
        return WorkoutShare(
            date = date,
            workoutComment = workoutComment,
            exercises = shared,
            totals = totals.takeIf { it.setCount != null || it.volume != null },
        )
    }

    private fun volumeIn(
        kilograms: Double,
        units: UnitSystem,
    ) = SharedVolume(UnitConverter.toDisplayWeight(kilograms, units), units)
}
