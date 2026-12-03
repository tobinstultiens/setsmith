package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule

/**
 * Tells whether the personal record marks (`workout_set.is_personal_record`) of a database file were built by the
 * rule of this app, and rebuilds them when not.
 *
 * The stamp is SQLite's `application_id`, a number in the database file's header that Room does not use. It lives
 * in the file next to the marks it describes, so it travels with a backup (`VACUUM INTO` keeps it) and a restore
 * of an old backup, which has no stamp, is recognised without any bookkeeping elsewhere. It needs no schema change.
 * Reading it is one pragma, so the check on every start costs nothing. Whoever changes the record rule changes
 * [RECORD_MARKS_STAMP], and every database is rebuilt once on its next start.
 */
internal const val RECORD_MARKS_STAMP = 0x53455401

/** The rule the marks are always built with: one pure function in the domain. */
internal val recordRule = RecordRule(PersonalRecords::recordSetIds)

/** True if the marks of this database were built (and stamped) by this app's rule. */
internal suspend fun SetsmithDatabase.marksAreCurrent(): Boolean =
    useReaderConnection { connection ->
        connection.usePrepared("PRAGMA application_id") { statement ->
            statement.step() && statement.getLong(0) == RECORD_MARKS_STAMP.toLong()
        }
    }

/**
 * Rebuilds the marks of every exercise and then stamps the database; returns how many marks changed. The stamp
 * comes last: if the process dies in between, the next start rebuilds again, which changes nothing the second time.
 */
internal suspend fun SetsmithDatabase.rebuildAndStampMarks(rule: RecordRule = recordRule): Int {
    val changed = workoutSetDao().rebuildAllMarks(rule)
    useWriterConnection { connection ->
        connection.usePrepared("PRAGMA application_id = $RECORD_MARKS_STAMP") { it.step() }
    }
    return changed
}
