package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetSelection
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/**
 * The supersets of the logged workouts (LOG-11). Kept apart from [WorkoutRepository], which is at the detekt limit of
 * functions per interface; the app gets it wrapped so that every write schedules the automatic backup like every
 * other change to the workout log.
 *
 * Each write reads what it needs and writes in one transaction, checking the rules of [SupersetRules] against what is
 * stored at that moment, and leaves every superset of the day next to each other in the day's order
 * ([SupersetOrder]). A superset left with fewer than [SupersetRules.MIN_EXERCISES] exercises dissolves itself,
 * whatever write caused it. Creating, changing or dissolving a superset never changes a set's values, comment, tick
 * or record mark; only the exercise positions of the day may change. All functions are main-safe.
 */
interface SupersetRepository {
    /**
     * The supersets of [date], each with its exercises in the day's order, ordered by where they are in the day.
     * Emits again whenever they or the day's order change.
     */
    fun observeSupersetsOn(date: LocalDate): Flow<List<Superset>>

    /**
     * The [limit] latest supersets on days before [before], newest day first and in the day's order within a day,
     * for "Copy superset". Emits again whenever they change.
     */
    fun observeRecentSupersets(
        before: LocalDate,
        limit: Int,
    ): Flow<List<Superset>>

    /**
     * Makes the [exerciseIds] of [date] a new superset with [settings] (the name stored trimmed), if
     * [SupersetRules.selection] says [SupersetSelection.Create] for them and the day as it is now and the settings are
     * valid ([SupersetRules.isValid]); otherwise writes nothing and returns [SupersetWriteResult.Refused]. The
     * exercises are moved next to each other where the first of them is, keeping their relative order.
     */
    suspend fun createSuperset(
        date: LocalDate,
        exerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult

    /**
     * Adds the [exerciseIds] (of the superset's day, in no superset) to the superset [supersetId] and moves them next
     * to its other members, after them, keeping their relative order. Refused when an exercise is not in the day or
     * already in a superset, or the superset is gone.
     */
    suspend fun addToSuperset(
        supersetId: Long,
        exerciseIds: List<Long>,
    ): SupersetWriteResult

    /** Renames and recolours the superset [supersetId] and sets its jump option; refused if invalid or gone. */
    suspend fun updateSuperset(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult

    /**
     * Takes [exerciseId] out of the superset [supersetId]: the exercise and its sets stay in the day, placed directly
     * after the superset ([SupersetOrder.afterLeaving]). A superset left with fewer than
     * [SupersetRules.MIN_EXERCISES] exercises dissolves itself ([SupersetWriteResult.Done] with null).
     */
    suspend fun removeFromSuperset(
        supersetId: Long,
        exerciseId: Long,
    ): SupersetWriteResult

    /** Dissolves the superset [supersetId]: its exercises and their sets stay in the day as they are. */
    suspend fun dissolveSuperset(supersetId: Long): SupersetWriteResult

    /**
     * "Copy superset": copies every set of the members of [SupersetCopyRequest.seen] on its day to
     * [SupersetCopyRequest.target] by the rules of "Copy workout" (new sets, values only, not completed, no comments)
     * and makes them a superset there as [SupersetTransfer.carried] says, if the superset is still what the user saw;
     * otherwise writes nothing and returns [WorkoutCopyResult.SourceChanged]. The record marks of the exercises
     * copied to are rebuilt with [rule] in the same transaction.
     */
    suspend fun copySuperset(
        request: SupersetCopyRequest,
        rule: RecordRule,
    ): WorkoutCopyResult
}
