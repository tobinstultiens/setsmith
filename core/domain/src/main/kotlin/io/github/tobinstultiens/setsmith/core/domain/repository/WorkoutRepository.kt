package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * Logged sets and workout comments, both kept per date. A workout comment is not tied to a logged set: it can exist
 * for any date. All functions are main-safe.
 */
interface WorkoutRepository {
    /**
     * The sets logged on [date] in workout order: exercises in the order they were first
     * logged that day, and each exercise's sets by [WorkoutSet.order]. Emits again whenever they change.
     */
    fun observeSetsOn(date: LocalDate): Flow<List<WorkoutSet>>

    /** The sets of one exercise logged on [date], ordered by [WorkoutSet.order]; emits again whenever they change. */
    fun observeSetsOn(
        date: LocalDate,
        exerciseId: Long,
    ): Flow<List<WorkoutSet>>

    /** Every date on which at least one set is logged (a comment alone does not count). */
    suspend fun getWorkoutDates(): Set<LocalDate>

    /** The set with [id], or null if there is none. */
    suspend fun getSet(id: Long): WorkoutSet?

    /**
     * Stores [set] after the sets already logged for its exercise on its date and returns it as
     * stored. [WorkoutSet.id] and [WorkoutSet.order] of the argument are ignored; the returned set
     * carries the new id and its order.
     */
    suspend fun addSet(set: WorkoutSet): WorkoutSet

    /**
     * The first set (lowest [WorkoutSet.order]) of the most recent workout of [exerciseId] on a date
     * before [date], or null if the exercise was never logged before that date.
     */
    suspend fun getFirstSetOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSet?

    /**
     * The most recently logged set of [exerciseId]: on the latest date it has sets, the one with the highest
     * [WorkoutSet.order] (then id), or null if it has none.
     */
    suspend fun getLatestSet(exerciseId: Long): WorkoutSet?

    /** Replaces the stored set with the same id. */
    suspend fun updateSet(set: WorkoutSet)

    /**
     * Sets the comment of the set with [id] and leaves all its other fields as they are; null removes the comment.
     * The caller applies the text rule (`CommentText`) first. Does nothing if there is no such set.
     */
    suspend fun updateSetComment(
        id: Long,
        comment: String?,
    )

    /**
     * Sets or clears the completed flag of the set with [id] and leaves all its other fields as they are. Does nothing
     * if there is no such set.
     */
    suspend fun updateSetCompleted(
        id: Long,
        isCompleted: Boolean,
    )

    /** Deletes the set, including its comment. */
    suspend fun deleteSet(id: Long)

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
