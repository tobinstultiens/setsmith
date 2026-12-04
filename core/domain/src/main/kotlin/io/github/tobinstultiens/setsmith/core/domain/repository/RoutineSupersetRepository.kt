package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.flow.Flow

/**
 * The supersets of the routine days (RTN-03). Routine data like the rest of the routines: no write reschedules the
 * automatic backup.
 *
 * Each write reads what it needs and writes in one transaction, checking the rules of [SupersetRules] against what is
 * stored at that moment, and leaves every superset of the day next to each other in the day's order
 * ([SupersetOrder]). A superset left with fewer than [SupersetRules.MIN_EXERCISES] members dissolves itself, whatever
 * write caused it (a member removed, moved to another day or deleted). The other routine writes keep supersets too:
 * reordering a day keeps each one together, copying a routine copies them, and "Add from workout" recreates the
 * workout's. All functions are main-safe.
 */
interface RoutineSupersetRepository {
    /**
     * The supersets of the routine day [dayId], each with its members in the day's order, ordered by where they are in
     * the day. Emits again whenever they or the day's order change.
     */
    fun observeDaySupersets(dayId: Long): Flow<List<RoutineSuperset>>

    /**
     * Makes the routine exercises [routineExerciseIds] of the day [dayId] a new superset with [settings] (the name
     * stored trimmed, the jump option ignored), if [SupersetRules.selection] says [SupersetSelection.Create] for them
     * and the day as it is now and the settings are valid ([SupersetRules.isValid]); otherwise writes nothing and
     * returns [SupersetWriteResult.Refused]. The members are moved next to each other where the first of them is.
     */
    suspend fun createRoutineSuperset(
        dayId: Long,
        routineExerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult

    /**
     * Adds [routineExerciseIds] (of the superset's day, in no superset) to the superset [supersetId], after its other
     * members. Refused when one is not in the day or already in a superset, or the superset is gone.
     */
    suspend fun addToRoutineSuperset(
        supersetId: Long,
        routineExerciseIds: List<Long>,
    ): SupersetWriteResult

    /** Renames and recolours the superset [supersetId] and sets its rest option; refused if invalid or gone. */
    suspend fun updateRoutineSuperset(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult

    /**
     * Takes [routineExerciseId] out of the superset [supersetId]; it stays in the day, directly after the superset
     * ([SupersetOrder.afterLeaving]). With fewer than [SupersetRules.MIN_EXERCISES] members left the superset
     * dissolves ([SupersetWriteResult.Done] with null).
     */
    suspend fun removeFromRoutineSuperset(
        supersetId: Long,
        routineExerciseId: Long,
    ): SupersetWriteResult

    /** Dissolves the superset [supersetId]; its exercises stay in the day as they are. */
    suspend fun dissolveRoutineSuperset(supersetId: Long): SupersetWriteResult
}
