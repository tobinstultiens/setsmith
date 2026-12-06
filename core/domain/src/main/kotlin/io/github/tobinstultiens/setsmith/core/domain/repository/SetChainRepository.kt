package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChainWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * Effort, drop chains and planned sets of logged sets (EFF-01), split off from [WorkoutRepository] so that interface
 * stays within the detekt limit of functions per interface. [WorkoutRepository] extends it; there is no separate
 * implementation, so the automatic backup is scheduled after these writes like after every other.
 *
 * Each write reads what it needs and writes in one transaction, applying the chain rules of [DropChainWrites] and the
 * rules of [PlannedSets]. All functions are main-safe.
 */
interface SetChainRepository {
    /**
     * Every date that holds a set, done or planned: the days that are not empty for day navigation. A day that holds
     * only planned sets is one of them; [WorkoutRepository.getWorkoutDates] (done sets) leaves it out.
     */
    suspend fun getDatesWithSets(): Set<LocalDate>

    /**
     * Stores [drop] as a drop of the set [parentId] ([DropChainWrites.dropPlacement]): of the parent's exercise and
     * date, directly after the parent's last drop, with the set type `DROP`, and the day's later sets renumbered. Only
     * the values, comment, effort and drop percentage of [drop] are used; the drop is done and not completed.
     * Returns the stored drop, or null when there is no such set or it is a drop itself (nothing is written).
     */
    suspend fun addDrop(
        parentId: Long,
        drop: WorkoutSet,
    ): WorkoutSet?

    /**
     * Stores [set] after the sets already logged for its exercise on its date, like [WorkoutRepository.addSet], and
     * [drops] directly after it as its drops in the order given (set type `DROP`, parent the stored set), in one
     * transaction, so the chain is stored whole or not at all. Returns the stored set.
     */
    suspend fun addSetWithDrops(
        set: WorkoutSet,
        drops: List<WorkoutSet>,
    ): WorkoutSet

    /** Writes only the effort of the set [id] (null for none). Does nothing if there is no such set. */
    suspend fun updateSetEffort(
        id: Long,
        effort: Effort?,
    )

    /**
     * Makes the planned set [id] done with [values] ([PlannedSets.doneRefusal]): its values are written and it is no
     * longer planned; its drops that are still planned and were made with a percentage get the weight [dropWeight]
     * gives for that percentage of the new weight ([PlannedSets.dropWeightsAfterDone]); then the record marks of its
     * exercise are rebuilt with [records]. All in one transaction.
     */
    suspend fun markSetDone(
        id: Long,
        values: SetValues,
        dropWeight: DropWeightRule,
        records: RecordRule,
    ): SetDoneResult

    /** Deletes every planned set of [date] ([PlannedSets.removal]) and returns how many sets that was, a chain once. */
    suspend fun deletePlannedSets(date: LocalDate): Int
}
