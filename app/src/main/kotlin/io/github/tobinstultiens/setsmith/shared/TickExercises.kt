package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem

/**
 * What a review that lists a whole day in [WorkoutTickList] shows (the share review, GAP-01, and the move review,
 * GAP-02): one [TickExerciseUi] per exercise of [ticks] in the day's order, its [daySets] numbered from 1 with their
 * ticks (a set's drops under it with its number, ticked with it, EFF-03), weights in the exercise's unit resolved
 * against [appSystem]. An exercise missing from [exercises] (deleted meanwhile) is left out.
 */
fun tickExercisesOf(
    ticks: WorkoutTicks,
    daySets: List<WorkoutSet>,
    exercises: List<Exercise>,
    appSystem: UnitSystem,
): List<TickExerciseUi> {
    val exercisesById = exercises.associateBy { it.id }
    val setsById = daySets.associateBy { it.id }
    return ticks.groups.mapNotNull { group ->
        val exercise = exercisesById[group.exerciseId] ?: return@mapNotNull null
        TickExerciseUi(
            exerciseId = exercise.id,
            name = exercise.name,
            type = exercise.type,
            weightUnits = WeightUnitRules.resolve(exercise.weightUnit, appSystem),
            sets =
                DropChains.numbered(group.setIds.mapNotNull(setsById::get)).map { numbered ->
                    val id = numbered.set.id
                    TickSetUi(id, numbered.number, numbered.set, ticks.isTicked(id), isDrop = numbered.isDrop)
                },
        )
    }
}
