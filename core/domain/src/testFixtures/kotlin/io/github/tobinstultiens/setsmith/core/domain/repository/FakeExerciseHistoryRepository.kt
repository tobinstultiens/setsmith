package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * In-memory [ExerciseHistoryRepository] for tests; it reads the done sets of [workouts], so both stay in step. Planned
 * sets are no history, as in the real query.
 */
class FakeExerciseHistoryRepository(
    private val workouts: FakeWorkoutRepository,
) : ExerciseHistoryRepository {
    /** How many times a page was requested. */
    var pageRequests = 0
        private set

    override suspend fun getHistoryPage(
        exerciseId: Long,
        before: LocalDate?,
        limit: Int,
    ): List<ExerciseWorkout> {
        pageRequests++
        val ofExercise =
            workouts.allSets.filter {
                it.exerciseId == exerciseId && !it.isPlanned && (before == null || it.date < before)
            }
        val dates =
            ofExercise
                .map { it.date }
                .distinct()
                .sortedDescending()
                .take(limit)
                .toSet()
        return ExerciseWorkout.group(
            ofExercise
                .filter { it.date in dates }
                .sortedWith(compareByDescending<WorkoutSet> { it.date }.thenBy { it.order }.thenBy { it.id }),
        )
    }
}
