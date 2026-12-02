package io.github.tobinstultiens.setsmith.core.domain.usecase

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
 * none; with sets already logged that day, the last of them, as the fields keep the saved values.
 *
 * The distance unit offered is the one of the exercise's most recently logged set; an exercise without sets
 * gets [DistanceUnit.defaultFor] the [UnitSystem]. The distance itself is carried over in metres, so changing
 * the unit never rounds it.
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
                workouts.observeSetsOn(date, exerciseId).first().lastOrNull()
                    ?: workouts.getFirstSetOfPreviousWorkout(exerciseId, date)
            val unit = workouts.getLatestSet(exerciseId)?.distanceUnit ?: DistanceUnit.defaultFor(unitSystem)
            return (source?.let { SetValues.of(it) } ?: SetValues.Empty).copy(distanceUnit = unit)
        }
    }
