package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * The values the input fields start with when the training screen opens for an exercise on a day:
 * with no sets on that day, the first set of the exercise's most recent earlier workout, or empty if there is
 * none; with sets already logged that day, the last of them, as the fields keep the saved values. Drops and planned
 * sets are never copied from (EFF-01): the last done set that is not a drop, and the previous workout is of done
 * sets.
 *
 * A set that is copied brings its distance in the unit it was entered in, so it is shown as typed. Only when
 * there is nothing to copy from, the unit offered is that of the exercise's most recently logged set, or
 * [DistanceUnit.defaultFor] the [UnitSystem] for an exercise without sets.
 */
class GetInitialSetValuesUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(
            exerciseId: Long,
            date: LocalDate,
            unitSystem: UnitSystem,
        ): SetValues {
            val source =
                DropChains.withoutDrops(PlannedSets.done(workouts.observeSetsOn(date, exerciseId).first())).lastOrNull()
                    ?: workouts.getFirstSetOfPreviousWorkout(exerciseId, date)
            if (source != null) return SetValues.of(source)
            val unit = workouts.getLatestSet(exerciseId)?.distanceUnit ?: DistanceUnit.defaultFor(unitSystem)
            return SetValues.Empty.copy(distanceUnit = unit)
        }
    }
