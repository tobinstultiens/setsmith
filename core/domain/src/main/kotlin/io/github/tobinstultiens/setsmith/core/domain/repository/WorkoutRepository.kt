package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Logged sets and workout comments, both kept per date. A workout comment is not tied to a logged set: it can exist
 * for any date. All functions are main-safe. Ticking sets off ([updateSetCompleted]) comes from [SetCompletionWriter]
 * and rearranging a day ([reorderSets] and the others) from [WorkoutDayWriter], effort, drops and planned sets from
 * [SetChainRepository], which keeps this interface under the detekt limit of functions per interface.
 *
 * A planned set (EFF-01, [WorkoutSet.isPlanned]) is part of its day: [observeSetsOn] returns it. The reads of history
 * ([getWorkoutDates], [getFirstSetOfPreviousWorkout], [getLatestSet]) see done sets only.
 */
interface WorkoutRepository :
    SetCompletionWriter,
    WorkoutDayWriter,
    SetChainRepository {
    /**
     * The sets logged on [date] in workout order ([WorkoutOrder]): the exercises in the day's order, and each
     * exercise's sets by [WorkoutSet.order]. Emits again whenever they change.
     */
    fun observeSetsOn(date: LocalDate): Flow<List<WorkoutSet>>

    /** The sets of one exercise logged on [date], ordered by [WorkoutSet.order]; emits again whenever they change. */
    fun observeSetsOn(
        date: LocalDate,
        exerciseId: Long,
    ): Flow<List<WorkoutSet>>

    /**
     * Every date on which at least one done set is logged (a comment alone does not count, nor do planned sets:
     * `SetChainRepository.getDatesWithSets` has those days too).
     */
    suspend fun getWorkoutDates(): Set<LocalDate>

    /** The set with [id], or null if there is none. */
    suspend fun getSet(id: Long): WorkoutSet?

    /**
     * Stores [set] after the sets already logged for its exercise on its date and returns it as
     * stored. [WorkoutSet.id], [WorkoutSet.order] and [WorkoutSet.exercisePosition] of the argument are ignored;
     * the returned set carries the new id, its order and its exercise's place in the day
     * ([WorkoutOrder.positionForNewSet]: the exercise's own place, or the end of the day for its first set).
     */
    suspend fun addSet(set: WorkoutSet): WorkoutSet

    /**
     * The first set (lowest [WorkoutSet.order]) of the most recent workout of [exerciseId] on a date
     * before [date], or null if the exercise was never logged before that date. Done sets only.
     */
    suspend fun getFirstSetOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSet?

    /**
     * The most recently logged set of [exerciseId]: on the latest date it has sets, the one with the highest
     * [WorkoutSet.order] (then id), or null if it has none. Done sets only.
     */
    suspend fun getLatestSet(exerciseId: Long): WorkoutSet?

    /**
     * Writes the values of [set] (weight, reps, distance, distance unit and duration) to the stored set with the same
     * id, and nothing else: its exercise, day, places, comment, tick and mark stay as stored, even when [set] was read
     * before another write changed them. Does nothing if there is no such set.
     */
    suspend fun updateSetValues(set: WorkoutSet)

    /**
     * Sets the comment of the set with [id] and leaves all its other fields as they are; null removes the comment.
     * The caller applies the text rule (`CommentText`) first. Does nothing if there is no such set.
     */
    suspend fun updateSetComment(
        id: Long,
        comment: String?,
    )

    /**
     * Deletes the set, including its comment, and returns what that removed. A set with drops takes its drops with it
     * in the same transaction (EFF-01, `DropChainWrites.deletion`); deleting a drop deletes only that drop. The
     * remaining sets keep their order.
     */
    suspend fun deleteSet(id: Long): SetDeletion

    /** The comment on the workout of [date], or null; emits again whenever it changes. `first()` reads it once. */
    fun observeWorkoutComment(date: LocalDate): Flow<WorkoutComment?>

    /** The comments on the workouts from [from] to [to], both included, ordered by date; empty if [from] is after [to]. */
    suspend fun getWorkoutComments(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutComment>

    /** Stores [comment], replacing any comment already kept for its date. */
    suspend fun saveWorkoutComment(comment: WorkoutComment)

    /** Deletes the comment on the workout of [date], if there is one. */
    suspend fun deleteWorkoutComment(date: LocalDate)
}
