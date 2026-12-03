package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/** Decides which sets of one exercise of [type] are personal records: returns their ids. A pure function. */
fun interface RecordRule {
    fun recordIds(
        type: ExerciseType,
        sets: List<WorkoutSet>,
    ): Set<Long>
}

/**
 * Writes the personal record marks (`WorkoutSet.isPersonalRecord`), which are derived data: the marks of an
 * exercise are always what [RecordRule] says about its sets. A rebuild reads the exercise's type and sets and writes
 * the marks in one transaction, so what it reads cannot change before it writes, and it changes only the mark
 * column: values, comments and everything else of a set stay as they are. It is not a change to the workout
 * log, so it does not schedule a backup. All functions are main-safe.
 */
interface RecordMarkRepository {
    /** Rebuilds the marks of the exercise [exerciseId] with [rule]; does nothing if there is no such exercise. */
    suspend fun rebuildMarks(
        exerciseId: Long,
        rule: RecordRule,
    )

    /** Rebuilds the marks of every exercise in one transaction and returns how many sets changed their mark. */
    suspend fun rebuildAllMarks(rule: RecordRule): Int

    /**
     * Rebuilds every exercise's marks if the stored marks were not built by this app's rule (sets logged before the
     * marks existed, a database from another version); returns whether it did. Records that the marks are current,
     * in the database itself, as the last step, so it runs again if it was interrupted and not again otherwise.
     */
    suspend fun rebuildAllMarksIfStale(rule: RecordRule): Boolean
}
