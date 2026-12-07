package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** What a column of a set row holds. */
enum class SetValueKind { WEIGHT, REPS, DISTANCE, TIME }

/** One value of a set in a column, in canonical units; the UI layer turns it into text with its unit. */
sealed interface SetColumnValue {
    val kind: SetValueKind

    data class Weight(
        val kilograms: Double,
    ) : SetColumnValue {
        override val kind get() = SetValueKind.WEIGHT
    }

    data class Reps(
        val count: Int,
    ) : SetColumnValue {
        override val kind get() = SetValueKind.REPS
    }

    /** The rep range a planned set shows in the reps' place until it is done (EFF-04): "8–12". */
    data class RepRange(
        val min: Int,
        val max: Int,
    ) : SetColumnValue {
        override val kind get() = SetValueKind.REPS
    }

    /** A distance in metres and the unit it was entered in, which is the unit it is shown in. */
    data class Distance(
        val metres: Double,
        val unit: DistanceUnit,
    ) : SetColumnValue {
        override val kind get() = SetValueKind.DISTANCE
    }

    data class Time(
        val seconds: Long,
    ) : SetColumnValue {
        override val kind get() = SetValueKind.TIME
    }

    /** A blank field of a routine's predefined set; shown as a dash. */
    data class Blank(
        override val kind: SetValueKind,
    ) : SetColumnValue
}

/** Which kinds of value the two columns of a list hold; the first is null for an exercise type with one value. */
data class SetColumnKinds(
    val first: SetValueKind?,
    val second: SetValueKind,
)

/**
 * The two value columns of a set row: which value goes in which column. An exercise type with two values lists them
 * in the order weight, reps, distance, time (so `WEIGHT_AND_REPS` is weight then reps, `DISTANCE_AND_TIME` distance
 * then time, `REPS_AND_TIME` reps then time); a type with one value puts it in the [second] column and leaves the
 * [first] empty, so the one value sits right-aligned at the same place as the second value of the other types.
 * [kinds] is the same for every set of an exercise, so a list can size its columns once.
 */
data class SetColumns(
    val first: SetColumnValue?,
    val second: SetColumnValue,
) {
    val kinds: SetColumnKinds get() = SetColumnKinds(first?.kind, second.kind)

    companion object {
        /** The kinds of the columns of [type]. */
        fun kindsOf(type: ExerciseType): SetColumnKinds {
            val kinds =
                listOfNotNull(
                    SetValueKind.WEIGHT.takeIf { type.hasWeight },
                    SetValueKind.REPS.takeIf { type.hasReps },
                    SetValueKind.DISTANCE.takeIf { type.hasDistance },
                    SetValueKind.TIME.takeIf { type.hasTime },
                )
            return if (kinds.size > 1) SetColumnKinds(kinds[0], kinds[1]) else SetColumnKinds(null, kinds.first())
        }

        /**
         * The columns of a logged [set] of an exercise of [type]. A planned set (EFF-04) shows what is planned until it
         * is done: its rep range in the reps' place ("8–12"); a planned drop shows no reps (they are not planned: a
         * drop goes to failure), and no weight when it has none (its set had none to work it out from).
         */
        fun of(
            set: WorkoutSet,
            type: ExerciseType,
        ): SetColumns {
            val plannedDrop = set.isPlanned && set.isDrop
            return build(type) { kind ->
                when (kind) {
                    SetValueKind.WEIGHT -> {
                        if (plannedDrop && set.weightKg <= 0.0) {
                            SetColumnValue.Blank(kind)
                        } else {
                            SetColumnValue.Weight(set.weightKg)
                        }
                    }

                    SetValueKind.REPS -> {
                        repsOf(set, plannedDrop)
                    }

                    SetValueKind.DISTANCE -> {
                        SetColumnValue.Distance(set.distanceMetres, set.distanceUnit)
                    }

                    SetValueKind.TIME -> {
                        SetColumnValue.Time(set.durationSeconds)
                    }
                }
            }
        }

        private fun repsOf(
            set: WorkoutSet,
            plannedDrop: Boolean,
        ): SetColumnValue {
            val range = set.plan.range
            return when {
                plannedDrop -> SetColumnValue.Blank(SetValueKind.REPS)
                set.isPlanned && range != null -> SetColumnValue.RepRange(range.min, range.max)
                else -> SetColumnValue.Reps(set.reps)
            }
        }

        /** The columns of a predefined set of a routine; a blank field is a [SetColumnValue.Blank]. */
        fun of(
            values: PredefinedSetValues,
            type: ExerciseType,
        ): SetColumns =
            build(type) { kind ->
                val distanceUnit = values.distanceUnit ?: DistanceUnit.METRES
                when (kind) {
                    SetValueKind.WEIGHT -> values.weightKg?.let { SetColumnValue.Weight(it) }
                    SetValueKind.REPS -> values.reps?.let { SetColumnValue.Reps(it) }
                    SetValueKind.DISTANCE -> values.distanceMetres?.let { SetColumnValue.Distance(it, distanceUnit) }
                    SetValueKind.TIME -> values.durationSeconds?.let { SetColumnValue.Time(it) }
                } ?: SetColumnValue.Blank(kind)
            }

        /**
         * The columns of a routine set's plan as the "Log all" review shows it (EFF-04): its values, a blank field as a
         * [SetColumnValue.Blank], and its rep range in the reps' place ("8–12") when it has one.
         */
        fun of(
            summary: PlanSummary,
            type: ExerciseType,
        ): SetColumns {
            val values = of(summary.values, type)
            val range = summary.range?.let { SetColumnValue.RepRange(it.min, it.max) } ?: return values

            fun ranged(value: SetColumnValue): SetColumnValue = if (value.kind == SetValueKind.REPS) range else value
            return SetColumns(values.first?.let(::ranged), ranged(values.second))
        }

        private fun build(
            type: ExerciseType,
            valueOf: (SetValueKind) -> SetColumnValue,
        ): SetColumns {
            val kinds = kindsOf(type)
            return SetColumns(kinds.first?.let(valueOf), valueOf(kinds.second))
        }
    }
}
