package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 16 adds effort, drop sets, planned targets and planned sets (EFF-01):
 *
 * - `workout_set`: `effort` (6 to 10, NULL for none), `plan_reps_min` and `plan_reps_max` (the rep range a routine
 *   planned, both NULL for none), `plan_effort` (the routine's target effort), `drop_percent` (the percentage a drop
 *   was made with) and `is_planned` (1 for a set a routine planned that is not done yet; 0, the default, for a done
 *   set). Drops use the existing `set_type` (`DROP`) and `parent_set_id` columns.
 * - `predefined_set`: `reps_max` (a rep range's "to"), `effort` (the target effort) and `drops` (the planned drop
 *   percentages as text, largest first, such as `70,50,30`).
 *
 * The migration only adds: no existing row or value changes, every existing set reads as done with no effort and
 * nothing planned, every predefined set as planning nothing more than its values. The triggers of versions 8 and 12
 * stay as they are and SQLite's `application_id` (the record mark stamp) is not touched: no stored set can be a drop
 * or planned yet, so the stored record marks are still those of the rule that now leaves both out. Both tables keep
 * their foreign key clauses, and the added columns end their stored schemas exactly as Room creates the tables for a
 * new installation. Written out as it was at version 16 instead of reusing the entities;
 * `SetsmithDatabaseMigration15To16Test` checks it. Room runs this step once, in the transaction that also raises the
 * version, so an interrupted upgrade leaves version 15 untouched.
 */
internal object Migration15To16 : Migration(startVersion = 15, endVersion = 16) {
    /** The columns, as Room creates them at version 16. */
    private val statements =
        listOf(
            "ALTER TABLE `workout_set` ADD COLUMN `effort` INTEGER",
            "ALTER TABLE `workout_set` ADD COLUMN `plan_reps_min` INTEGER",
            "ALTER TABLE `workout_set` ADD COLUMN `plan_reps_max` INTEGER",
            "ALTER TABLE `workout_set` ADD COLUMN `plan_effort` INTEGER",
            "ALTER TABLE `workout_set` ADD COLUMN `drop_percent` INTEGER",
            "ALTER TABLE `workout_set` ADD COLUMN `is_planned` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `predefined_set` ADD COLUMN `reps_max` INTEGER",
            "ALTER TABLE `predefined_set` ADD COLUMN `effort` INTEGER",
            "ALTER TABLE `predefined_set` ADD COLUMN `drops` TEXT",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        statements.forEach { connection.execSQL(it) }
    }
}
