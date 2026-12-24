package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDaySummary
import kotlinx.coroutines.flow.Flow

/** The days of the stored routines (RTN-01), in their order. All functions are main-safe; every write is one transaction. */
interface RoutineDayRepository {
    /** The days of the routine [routineId] in order, each with its number of exercises; emits on every change. */
    fun observeDays(routineId: Long): Flow<List<RoutineDaySummary>>

    /** The day [id], or null once there is none; emits again whenever it changes. */
    fun observeDay(id: Long): Flow<RoutineDay?>

    /**
     * Stores a day named [name] (the caller trims it) after the other days of the routine [routineId] and returns
     * its id; null if there is no such routine.
     */
    suspend fun addDay(
        routineId: Long,
        name: String,
    ): Long?

    /** Renames the day [id]; false if there is no such day. */
    suspend fun renameDay(
        id: Long,
        name: String,
    ): Boolean

    /**
     * Stores a full copy of the day [id] after the other days of the routine [routineId] and returns the copy's id:
     * the same name, and its exercises, their predefined sets and its supersets in the same order (RTN-04). Null if
     * there is no such day or no such routine; nothing is stored then.
     */
    suspend fun copyDay(
        id: Long,
        routineId: Long,
    ): Long?

    /**
     * Stores [ids] as the order of the days of the routine [routineId], in one transaction. What is stored is
     * [ListOrdering.reconcile] of [ids] with the days the routine has then, so a day added or deleted meanwhile is
     * neither lost nor brought back.
     */
    suspend fun reorderDays(
        routineId: Long,
        ids: List<Long>,
    )

    /** How many exercises deleting the day [id] would remove; null if there is no such day. */
    suspend fun getDayExerciseCount(id: Long): Int?

    /**
     * Deletes the day [id] with its exercises, but only if it still has exactly [confirmedExerciseCount]
     * exercises. Counting and deleting happen in one transaction.
     */
    suspend fun deleteDay(
        id: Long,
        confirmedExerciseCount: Int,
    ): RoutineDayDeletion
}
