package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSummary
import kotlinx.coroutines.flow.Flow

/**
 * Stored routines (RTN-01). Their days are in [RoutineDayRepository] and the exercises of a day in
 * [RoutineExerciseRepository]; the three are split so each interface stays small. All functions are main-safe and
 * every write is one transaction.
 *
 * Names are unique ignoring case ([RoutineRules.isNameTaken]): [addRoutine], [updateRoutine] and [copyRoutine] check
 * the name against the stored ones in the transaction that writes, so two writes at the same time cannot both
 * store a name.
 */
interface RoutineRepository {
    /** Every routine with its number of days, ordered by name ignoring case; emits again whenever they change. */
    fun observeRoutines(): Flow<List<RoutineSummary>>

    /** The routine [id], or null once there is none; emits again whenever it changes. */
    fun observeRoutine(id: Long): Flow<Routine?>

    /**
     * Stores a new routine with [Routine.name] and [Routine.notes] as given (the caller trims them) and returns
     * its id; [Routine.id] is ignored.
     *
     * @throws RoutineNameTakenException if another routine has the same name, ignoring case; nothing is stored.
     */
    suspend fun addRoutine(routine: Routine): Long

    /**
     * Changes the name and notes of the stored routine with the same id. Returns false if there is no such routine.
     *
     * @throws RoutineNameTakenException if another routine has the same name, ignoring case; nothing is changed.
     */
    suspend fun updateRoutine(routine: Routine): Boolean

    /**
     * Stores a copy of the routine [id] named [name], with its notes and all of its days and their exercises in
     * the same order (with their predefined sets and the days' supersets), and returns the copy's id; null if there is no such routine. One transaction: the copy is
     * complete or not there at all.
     *
     * @throws RoutineNameTakenException if a routine named [name] exists, ignoring case; nothing is stored.
     */
    suspend fun copyRoutine(
        id: Long,
        name: String,
    ): Long?

    /** How many days and routine exercises deleting the routine [id] would remove; null if there is no such routine. */
    suspend fun getRoutineContents(id: Long): RoutineContents?

    /**
     * Deletes the routine [id] with its days and their exercises, but only if it still holds exactly [confirmed]
     * (what the user was shown). Counting and deleting happen in one transaction. Logged workouts and the exercises
     * themselves are never touched.
     */
    suspend fun deleteRoutine(
        id: Long,
        confirmed: RoutineContents,
    ): RoutineDeletion
}

/** Thrown when a routine would get a name that another routine already has, ignoring case. */
class RoutineNameTakenException(
    name: String,
) : IllegalArgumentException("A routine named \"$name\" already exists")
