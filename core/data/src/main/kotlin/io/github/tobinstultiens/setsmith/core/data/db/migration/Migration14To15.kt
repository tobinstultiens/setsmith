package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 15 adds the goal of a body tracker measurement (BDY-02): the columns `goal_kind` of `measurement` (the code
 * of the goal's kind, `none`, `increase`, `decrease` or `value`; `none` by default) and `goal_value` (a specific value
 * in the stored unit, like an entry's value; NULL otherwise) and `goal_start` (for a specific value, the latest entry's
 * value when the goal was saved, NULL without entries or for any other kind).
 *
 * The migration only adds: no existing row or value changes, every measurement reads as "no goal", the triggers of
 * versions 8 and 12 stay as they are, and SQLite's `application_id` (the record mark stamp) is not touched.
 * `measurement` has no foreign key clause, so the added columns end its stored schema exactly as Room creates the table
 * for a new installation. Written out as it was at version 15 instead of reusing the entity or the storage codes;
 * `SetsmithDatabaseMigration14To15Test` checks it. Room runs this step once, in the transaction that also raises the
 * version, so an interrupted upgrade leaves version 14 untouched.
 */
internal object Migration14To15 : Migration(startVersion = 14, endVersion = 15) {
    /** The columns, as Room creates them at version 15. */
    private val statements =
        listOf(
            "ALTER TABLE `measurement` ADD COLUMN `goal_kind` TEXT NOT NULL DEFAULT 'none'",
            "ALTER TABLE `measurement` ADD COLUMN `goal_value` REAL",
            "ALTER TABLE `measurement` ADD COLUMN `goal_start` REAL",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        statements.forEach { connection.execSQL(it) }
    }
}
