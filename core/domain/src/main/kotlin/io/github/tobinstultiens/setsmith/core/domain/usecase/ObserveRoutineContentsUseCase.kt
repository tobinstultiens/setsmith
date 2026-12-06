package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.DayContents
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

/**
 * Observes every day of a routine with its exercises, predefined sets and supersets, as one list in the days' order.
 * The routine screen and the exercise picker's routine view both list a routine from this.
 */
class ObserveRoutineContentsUseCase
    @Inject
    constructor(
        private val days: RoutineDayRepository,
        private val dayExercises: RoutineExerciseRepository,
        private val predefinedSets: PredefinedSetRepository,
        private val routineSupersets: RoutineSupersetRepository,
    ) {
        @OptIn(ExperimentalCoroutinesApi::class)
        operator fun invoke(routineId: Long): Flow<List<DayContents>> =
            days.observeDays(routineId).flatMapLatest { summaries ->
                if (summaries.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(summaries.map { observeDay(it.day) }) { it.toList() }
                }
            }

        private fun observeDay(day: RoutineDay): Flow<DayContents> =
            combine(
                dayExercises.observeDayExercises(day.id),
                predefinedSets.observeDayPredefinedSets(day.id),
                routineSupersets.observeDaySupersets(day.id),
            ) { exercises, sets, supersets ->
                DayContents(day, exercises, setCounts(sets), supersets, setsByExercise(sets))
            }

        private fun setCounts(sets: List<PredefinedSet>) = sets.groupingBy { it.routineExerciseId }.eachCount()

        private fun setsByExercise(sets: List<PredefinedSet>) =
            sets.sortedWith(compareBy({ it.position }, { it.id })).groupBy { it.routineExerciseId }
    }
