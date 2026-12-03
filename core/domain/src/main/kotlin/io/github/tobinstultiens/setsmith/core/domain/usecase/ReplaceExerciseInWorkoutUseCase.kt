package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import java.time.LocalDate
import javax.inject.Inject

/** The outcome of [ReplaceExerciseInWorkoutUseCase]. */
sealed interface ReplaceExerciseResult {
    /** [movedSets] sets of the day now belong to the replacement (0 when the replaced exercise had none). */
    data class Replaced(
        val movedSets: Int,
    ) : ReplaceExerciseResult

    /** Nothing changed: the replacement is the exercise itself or of another type. */
    data object NotAllowed : ReplaceExerciseResult

    /** Nothing changed: one of the two exercises does not exist (any more). */
    data object NotFound : ReplaceExerciseResult
}

/**
 * Replaces an exercise in one day's workout (LOG-07): the day's sets of the replaced exercise become sets of the
 * replacement, which must be of the same type ([ExerciseReplacement]). Other days are not touched. The personal
 * record marks of both exercises are rebuilt: a record that moved away hands the trophy to the replaced exercise's
 * next best set, and the moved sets are judged against the replacement's own history.
 */
class ReplaceExerciseInWorkoutUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val rebuildRecords: RebuildPersonalRecordsUseCase,
    ) {
        suspend operator fun invoke(
            date: LocalDate,
            replacedId: Long,
            replacementId: Long,
        ): ReplaceExerciseResult {
            val replaced = exercises.getExercise(replacedId)
            val replacement = exercises.getExercise(replacementId)
            return when {
                replaced == null || replacement == null -> {
                    ReplaceExerciseResult.NotFound
                }

                !ExerciseReplacement.isAllowed(replaced, replacement) -> {
                    ReplaceExerciseResult.NotAllowed
                }

                else -> {
                    val moved = workouts.moveSetsToExercise(date, replacedId, replacementId)
                    rebuildRecords(replacedId)
                    rebuildRecords(replacementId)
                    ReplaceExerciseResult.Replaced(moved)
                }
            }
        }
    }
