package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/**
 * The rules of predefined sets in routines (RTN-02); `docs/calculations.md`, "Predefined sets in routines".
 *
 * - A predefined set has the fields of its exercise's type ([forType]); each is a fixed value or blank (null).
 * - When a routine day is logged, a blank field takes the value of the set at the same position in the exercise's
 *   most recent workout before the day being logged ([previousWorkout], [resolve]); fixed fields are never
 *   overridden.
 * - "Add from workout" turns the logged sets of a day into predefined sets with fixed values ([fromWorkout]).
 * - Changing an exercise's type clears the fields the new type does not have ([afterTypeChange]), the fields
 *   `TypeChangeRules` removes from the logged sets; a predefined set is never deleted by it, since a set with every
 *   field blank is allowed.
 * - "Keep the numbers" when an exercise's weight unit changes rewrites a fixed weight like a logged one
 *   ([withKeptNumbers]).
 */
object PredefinedSetRules {
    /** [values] with every field [type] does not record cleared, so a stored set never has a field its type lacks. */
    fun forType(
        values: PredefinedSetValues,
        type: ExerciseType,
    ): PredefinedSetValues {
        val distance = values.distanceMetres.takeIf { type.hasDistance }
        return PredefinedSetValues(
            weightKg = values.weightKg.takeIf { type.hasWeight },
            reps = values.reps.takeIf { type.hasReps },
            distanceMetres = distance,
            distanceUnit = values.distanceUnit.takeIf { distance != null },
            durationSeconds = values.durationSeconds.takeIf { type.hasTime },
        )
    }

    /**
     * [values] after the exercise's type changed from [from] to [to]: the fields [TypeChangeRules.removedFields]
     * removes are cleared (a cleared distance loses its unit); the others stay, and fields [to] adds start blank.
     */
    fun afterTypeChange(
        values: PredefinedSetValues,
        from: ExerciseType,
        to: ExerciseType,
    ): PredefinedSetValues {
        val removed = TypeChangeRules.removedFields(from, to).toSet()
        val distance = values.distanceMetres.takeUnless { SetField.DISTANCE in removed }
        return PredefinedSetValues(
            weightKg = values.weightKg.takeUnless { SetField.WEIGHT in removed },
            reps = values.reps.takeUnless { SetField.REPS in removed },
            distanceMetres = distance,
            distanceUnit = values.distanceUnit.takeIf { distance != null },
            durationSeconds = values.durationSeconds.takeUnless { SetField.TIME in removed },
        )
    }

    /**
     * [values] after the exercise's weight unit changed from [from] to [to] with "keep the numbers": a fixed weight
     * shows the same number in the new unit ([WeightUnitRules.keptNumberKilograms]); a blank one stays blank.
     */
    fun withKeptNumbers(
        values: PredefinedSetValues,
        from: UnitSystem,
        to: UnitSystem,
    ): PredefinedSetValues =
        values.copy(weightKg = values.weightKg?.let { WeightUnitRules.keptNumberKilograms(it, from, to) })

    /**
     * The predefined set "Add from workout" makes of the logged [set] of an exercise of [type]: every field of the
     * type fixed to the logged value, zero included (a logged zero is what was done, such as a bodyweight set's
     * weight), the distance with the unit it was entered in. Comment, tick and record mark are not carried.
     */
    fun fromLoggedSet(
        set: WorkoutSet,
        type: ExerciseType,
    ): PredefinedSetValues =
        PredefinedSetValues(
            weightKg = set.weightKg.takeIf { type.hasWeight },
            reps = set.reps.takeIf { type.hasReps },
            distanceMetres = set.distanceMetres.takeIf { type.hasDistance },
            distanceUnit = set.distanceUnit.takeIf { type.hasDistance },
            durationSeconds = set.durationSeconds.takeIf { type.hasTime },
        )

    /**
     * What "Add from workout" adds from the [sets] of one logged day in workout order ([WorkoutOrder]): each exercise
     * once, in the day's order ([RoutineRules.exercisesOfWorkout]), with its sets of that day in their order as
     * predefined sets ([fromLoggedSet]). Exercises whose type [typeOf] does not know (deleted meanwhile) are left out,
     * and so are drops and planned sets (EFF-01): "Add from workout" carries neither effort nor drops.
     */
    fun fromWorkout(
        sets: List<WorkoutSet>,
        typeOf: (Long) -> ExerciseType?,
    ): List<PlannedExercise> =
        RoutineRules.exercisesOfWorkout(sets).mapNotNull { exerciseId ->
            val type = typeOf(exerciseId) ?: return@mapNotNull null
            // Drops and planned sets are not carried (EFF-01): only the sets that were done, without their drops.
            val logged =
                DropChains
                    .withoutDrops(PlannedSets.done(sets))
                    .filter { it.exerciseId == exerciseId }
                    .sortedWith(setOrder)
            PlannedExercise(exerciseId, logged.map { fromLoggedSet(it, type) })
        }

    /**
     * The sets of an exercise's most recent workout before [date], in the day's stored order (set order, then id):
     * of the [history] of one exercise, those on the latest date strictly before [date]. Sets on [date] or later never
     * count, so logging a day that is earlier than the last workout looks back from that day. Empty without one.
     * Planned sets are never a workout, and drops are not sets of their own here (EFF-01): set *n* is the *n*-th set
     * that counts, so both are left out.
     */
    fun previousWorkout(
        history: List<WorkoutSet>,
        date: LocalDate,
    ): List<WorkoutSet> {
        val done = DropChains.withoutDrops(PlannedSets.done(history))
        val latest = done.map { it.date }.filter { it < date }.maxOrNull() ?: return emptyList()
        return done.filter { it.date == latest }.sortedWith(setOrder)
    }

    /**
     * The [planned] sets of an exercise of [type], in order, with their blank fields resolved against
     * [previousWorkout] (that exercise's sets of its most recent workout before the logged day, see
     * [previousWorkout]):
     *
     * - a fixed field keeps its value;
     * - a blank field takes the value of the set at the same position (the first planned set from the first set of
     *   that workout, the second from the second, ...), with the distance's unit;
     * - it stays blank when that workout has no set at that position, or that set has no value for the field. A
     *   logged set stores an empty field as zero (`SetValues.forType`), so zero counts as no value;
     * - a set with a rep range in [plans] (EFF-04, same index as [planned]) has its reps resolved like a blank field,
     *   and takes the range's "from" when that leaves them empty.
     */
    fun resolve(
        planned: List<PredefinedSetValues>,
        previousWorkout: List<WorkoutSet>,
        type: ExerciseType,
        plans: List<PredefinedSetPlan> = emptyList(),
    ): List<PredefinedSetValues> {
        val past = previousWorkout.sortedWith(setOrder)
        return planned.mapIndexed { index, set ->
            val plan = plans.getOrNull(index) ?: PredefinedSetPlan.None
            val ranged = type.hasReps && PredefinedPlanRules.range(set, plan) != null
            // A range's reps are filled like a blank field and fall back to its "from" (EFF-04).
            val open = if (ranged) set.copy(reps = null) else set
            val resolved = resolveSet(forType(open, type), past.getOrNull(index), type)
            if (ranged && resolved.reps == null) resolved.copy(reps = set.reps) else resolved
        }
    }

    private fun resolveSet(
        set: PredefinedSetValues,
        past: WorkoutSet?,
        type: ExerciseType,
    ): PredefinedSetValues {
        if (past == null) return set
        val pastDistance = past.distanceMetres.takeIf { type.hasDistance && it > 0.0 }
        val distanceFixed = set.distanceMetres != null
        return PredefinedSetValues(
            weightKg = set.weightKg ?: past.weightKg.takeIf { type.hasWeight && it > 0.0 },
            reps = set.reps ?: past.reps.takeIf { type.hasReps && it > 0 },
            distanceMetres = set.distanceMetres ?: pastDistance,
            distanceUnit = if (distanceFixed) set.distanceUnit else past.distanceUnit.takeIf { pastDistance != null },
            durationSeconds = set.durationSeconds ?: past.durationSeconds.takeIf { type.hasTime && it > 0L },
        )
    }

    private val setOrder = compareBy<WorkoutSet>({ it.order }, { it.id })
}
