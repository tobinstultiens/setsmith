package io.github.tobinstultiens.setsmith.feature.routines

import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** What is stored of one day of the routine: the day, its exercises, how many sets each has and its supersets. */
internal data class DayContents(
    val day: RoutineDay,
    val exercises: List<RoutineExercise>,
    val setCounts: Map<Long, Int>,
    val supersets: List<RoutineSuperset>,
)

/** Observes every day of a routine with its exercises, predefined sets and supersets, as one list in the days' order. */
internal class RoutineContentSource(
    private val days: RoutineDayRepository,
    private val dayExercises: RoutineExerciseRepository,
    private val predefinedSets: PredefinedSetRepository,
    private val routineSupersets: RoutineSupersetRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(routineId: Long): Flow<List<DayContents>> =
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
        ) { exercises, sets, supersets -> DayContents(day, exercises, setCounts(sets), supersets) }

    private fun setCounts(sets: List<PredefinedSet>) = sets.groupingBy { it.routineExerciseId }.eachCount()
}
