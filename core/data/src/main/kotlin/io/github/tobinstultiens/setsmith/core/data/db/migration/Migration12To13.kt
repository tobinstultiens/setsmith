package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 13 adds exercise goals (PRG-07): the table `goal` (an exercise, a goal type code, a target in kilograms,
 * reps, metres or seconds, an optional start and end date, and a position in the goal list), whose rows are deleted
 * with their exercise through the foreign key, and its index on `exercise_id`.
 *
 * The migration only adds: no existing row or value changes, no goal exists afterwards, the triggers of versions 8
 * and 12 stay as they are, and SQLite's `application_id` (the record mark stamp) is not touched. A new installation
 * gets the same table from Room, so both end with the same schema. Written out as it was at version 13 instead of
 * reusing the entity; `SetsmithDatabaseMigration12To13Test` checks it.
 */
internal object Migration12To13 : Migration(startVersion = 12, endVersion = 13) {
    /** The table and its index, as Room creates them at version 13. */
    private val statements =
        listOf(
            "CREATE TABLE IF NOT EXISTS `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exercise_id` INTEGER NOT NULL, `goal_type` TEXT NOT NULL, `target` REAL NOT NULL, " +
                "`start_date` TEXT, `end_date` TEXT, `position` INTEGER NOT NULL, " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercise`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_goal_exercise_id` ON `goal` (`exercise_id`)",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        statements.forEach { connection.execSQL(it) }
    }
}
