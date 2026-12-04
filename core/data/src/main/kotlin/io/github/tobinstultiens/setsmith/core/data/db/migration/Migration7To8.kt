package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 8 adds supersets (LOG-11): the table `superset` (one row per superset of a day: name, colour, the jump
 * option) and `superset_exercise` (its exercises on that day), and three triggers that keep them consistent with the
 * logged sets whatever write changes those:
 *
 * - `superset_exercise_leaves_with_last_set` and `superset_exercise_leaves_with_moved_set`: an exercise whose last set
 *   of a day is deleted, or moved to another day or exercise (a move, a replace), is no longer a member of a superset
 *   on that day. A member always has a set that day.
 * - `superset_dissolves_below_two`: a superset left with fewer than two members (`SupersetRules.MIN_EXERCISES`) is
 *   deleted with its last member row; the exercises and their sets stay. The trigger deletes both itself, so the
 *   rule holds even on a connection with foreign keys off.
 *
 * Deleting an exercise or a category deletes its sets and its member rows through the foreign keys, and the triggers
 * run for those deletes too. This is the one place that keeps the rule "a superset has at least two exercises, each
 * with a set that day" for every write path, including those that do not know about supersets (deleting a set, an
 * exercise, a category, a type change that removes sets, a bulk delete of history).
 *
 * The migration only adds: no existing row or value changes, no superset exists afterwards, and SQLite's
 * `application_id` (the record mark stamp) is not touched. A new installation gets the same tables from Room and the
 * same triggers from [SupersetTriggers] at creation, so both end with the same schema. Written out as it was at
 * version 8 instead of reusing the entities; `SetsmithDatabaseMigration7To8Test` checks it.
 */
internal object Migration7To8 : Migration(startVersion = 7, endVersion = 8) {
    /** The two tables and their indices, as Room creates them at version 8. */
    private val tables =
        listOf(
            "CREATE TABLE IF NOT EXISTS `superset` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` TEXT NOT NULL, `name` TEXT NOT NULL, `color` INTEGER NOT NULL, " +
                "`jump_between_exercises` INTEGER NOT NULL DEFAULT 1)",
            "CREATE INDEX IF NOT EXISTS `index_superset_date` ON `superset` (`date`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_superset_id_date` ON `superset` (`id`, `date`)",
            "CREATE TABLE IF NOT EXISTS `superset_exercise` (`superset_id` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`exercise_id` INTEGER NOT NULL, PRIMARY KEY(`date`, `exercise_id`), " +
                "FOREIGN KEY(`superset_id`, `date`) REFERENCES `superset`(`id`, `date`) " +
                "ON UPDATE CASCADE ON DELETE CASCADE , " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercise`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_superset_exercise_superset_id_date` " +
                "ON `superset_exercise` (`superset_id`, `date`)",
            "CREATE INDEX IF NOT EXISTS `index_superset_exercise_exercise_id` ON `superset_exercise` (`exercise_id`)",
        )

    /** The triggers of version 8, also created on a new installation ([SupersetTriggers]). */
    val triggers: List<String> =
        listOf(
            "CREATE TRIGGER IF NOT EXISTS `superset_exercise_leaves_with_last_set` " +
                "AFTER DELETE ON `workout_set` BEGIN " +
                "DELETE FROM `superset_exercise` WHERE `date` = OLD.`date` AND `exercise_id` = OLD.`exercise_id` " +
                "AND NOT EXISTS (SELECT 1 FROM `workout_set` " +
                "WHERE `date` = OLD.`date` AND `exercise_id` = OLD.`exercise_id`); END",
            "CREATE TRIGGER IF NOT EXISTS `superset_exercise_leaves_with_moved_set` " +
                "AFTER UPDATE OF `date`, `exercise_id` ON `workout_set` " +
                "WHEN OLD.`date` != NEW.`date` OR OLD.`exercise_id` != NEW.`exercise_id` BEGIN " +
                "DELETE FROM `superset_exercise` WHERE `date` = OLD.`date` AND `exercise_id` = OLD.`exercise_id` " +
                "AND NOT EXISTS (SELECT 1 FROM `workout_set` " +
                "WHERE `date` = OLD.`date` AND `exercise_id` = OLD.`exercise_id`); END",
            "CREATE TRIGGER IF NOT EXISTS `superset_dissolves_below_two` " +
                "AFTER DELETE ON `superset_exercise` BEGIN " +
                "DELETE FROM `superset_exercise` WHERE `superset_id` = OLD.`superset_id` " +
                "AND (SELECT COUNT(*) FROM `superset_exercise` WHERE `superset_id` = OLD.`superset_id`) < 2; " +
                "DELETE FROM `superset` WHERE `id` = OLD.`superset_id` " +
                "AND NOT EXISTS (SELECT 1 FROM `superset_exercise` WHERE `superset_id` = OLD.`superset_id`); END",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        (tables + triggers).forEach { connection.execSQL(it) }
    }
}

/**
 * The triggers of the current schema version, created with the tables on a new installation, so it ends with the
 * same schema as an upgraded one. A later version that changes them adds its own migration and points this at it:
 * version 12 adds those of the routine supersets ([Migration11To12.triggers]).
 */
internal object SupersetTriggers {
    val current: List<String> get() = Migration7To8.triggers + Migration11To12.triggers
}
