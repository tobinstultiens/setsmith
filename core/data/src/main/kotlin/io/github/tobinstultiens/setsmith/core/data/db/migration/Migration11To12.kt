package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 12 adds the supersets of routine days (RTN-03): the tables `routine_superset` (a day's superset with its
 * name, colour and the rest-after-full-round option) and `routine_superset_exercise` (its routine exercises, each in
 * at most one superset), and three triggers that keep them consistent whatever write changes the routine exercises:
 *
 * - `routine_superset_exercise_leaves_with_moved_exercise`: a routine exercise moved to another day leaves its
 *   superset. A member is always in its superset's day.
 * - `routine_superset_exercise_leaves_with_deleted_exercise`: a deleted routine exercise leaves its superset (the
 *   foreign key does the same; the trigger keeps the rule on a connection with foreign keys off).
 * - `routine_superset_dissolves_below_two`: a superset left with fewer than two members (`SupersetRules.MIN_EXERCISES`)
 *   is deleted with its last member row; the routine exercises and their predefined sets stay.
 *
 * The migration only adds: no existing row or value changes, no routine superset exists afterwards, the triggers of
 * version 8 stay as they are, and SQLite's `application_id` (the record mark stamp) is not touched. A new installation
 * gets the same tables from Room and the same triggers from [SupersetTriggers] when it is opened, so both end with the
 * same schema. Written out as it was at version 12 instead of reusing the entities; `SetsmithDatabaseMigration11To12Test`
 * checks it.
 */
internal object Migration11To12 : Migration(startVersion = 11, endVersion = 12) {
    /** The two tables and their indices, as Room creates them at version 12. */
    private val tables =
        listOf(
            "CREATE TABLE IF NOT EXISTS `routine_superset` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`routine_day_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `color` INTEGER NOT NULL, " +
                "`rest_after_full_round` INTEGER NOT NULL DEFAULT 0, " +
                "FOREIGN KEY(`routine_day_id`) REFERENCES `routine_day`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_routine_superset_routine_day_id` " +
                "ON `routine_superset` (`routine_day_id`)",
            "CREATE TABLE IF NOT EXISTS `routine_superset_exercise` (`routine_exercise_id` INTEGER NOT NULL, " +
                "`superset_id` INTEGER NOT NULL, PRIMARY KEY(`routine_exercise_id`), " +
                "FOREIGN KEY(`superset_id`) REFERENCES `routine_superset`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`routine_exercise_id`) REFERENCES `routine_exercise`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_routine_superset_exercise_superset_id` " +
                "ON `routine_superset_exercise` (`superset_id`)",
        )

    /** The triggers added in version 12, also created on a new installation ([SupersetTriggers]). */
    val triggers: List<String> =
        listOf(
            "CREATE TRIGGER IF NOT EXISTS `routine_superset_exercise_leaves_with_moved_exercise` " +
                "AFTER UPDATE OF `routine_day_id` ON `routine_exercise` " +
                "WHEN OLD.`routine_day_id` != NEW.`routine_day_id` BEGIN " +
                "DELETE FROM `routine_superset_exercise` WHERE `routine_exercise_id` = OLD.`id`; END",
            "CREATE TRIGGER IF NOT EXISTS `routine_superset_exercise_leaves_with_deleted_exercise` " +
                "AFTER DELETE ON `routine_exercise` BEGIN " +
                "DELETE FROM `routine_superset_exercise` WHERE `routine_exercise_id` = OLD.`id`; END",
            "CREATE TRIGGER IF NOT EXISTS `routine_superset_dissolves_below_two` " +
                "AFTER DELETE ON `routine_superset_exercise` BEGIN " +
                "DELETE FROM `routine_superset_exercise` WHERE `superset_id` = OLD.`superset_id` " +
                "AND (SELECT COUNT(*) FROM `routine_superset_exercise` WHERE `superset_id` = OLD.`superset_id`) < 2; " +
                "DELETE FROM `routine_superset` WHERE `id` = OLD.`superset_id` " +
                "AND NOT EXISTS (SELECT 1 FROM `routine_superset_exercise` " +
                "WHERE `superset_id` = OLD.`superset_id`); END",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        (tables + triggers).forEach { connection.execSQL(it) }
    }
}
