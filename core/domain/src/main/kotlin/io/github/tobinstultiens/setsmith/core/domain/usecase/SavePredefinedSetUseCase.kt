package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedSetRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Stores the set of a routine's plan form with its plan (EFF-04), each in one write: a new set after the others
 * ([add]), or the values and plan over a set ([update]), with "Use for all sets" also the reps range and effort of the
 * other sets. The values keep only what an exercise of the type records ([PredefinedSetRules.forType]); a new set gets
 * no target effort while "Track effort" is off ([PredefinedPlanRules.forNewSet]).
 */
class SavePredefinedSetUseCase
    @Inject
    constructor(
        private val predefinedSets: PredefinedSetRepository,
        private val settings: SettingsRepository,
    ) {
        /** Adds [values] with [plan] after the sets of [routineExerciseId]; the new id, or null if it is gone. */
        suspend fun add(
            routineExerciseId: Long,
            values: PredefinedSetValues,
            plan: PredefinedSetPlan,
            type: ExerciseType,
        ): Long? =
            predefinedSets.addPredefinedSetWithPlan(
                routineExerciseId,
                PredefinedSetRules.forType(values, type),
                PredefinedPlanRules.forNewSet(plan, settings.trackEffort.first()),
                type,
            )

        /**
         * Stores [values] and [plan] over the set [id], with [rangeAndEffortForAll] ("Use for all sets") giving the
         * other sets its reps range and effort; false if it is gone.
         */
        suspend fun update(
            id: Long,
            values: PredefinedSetValues,
            plan: PredefinedSetPlan,
            type: ExerciseType,
            rangeAndEffortForAll: Boolean = false,
        ): Boolean =
            predefinedSets.updatePredefinedSetWithPlan(
                id,
                PredefinedSetRules.forType(values, type),
                plan,
                type,
                rangeAndEffortForAll,
            )
    }
