package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 11 adds the predefined sets of the routine exercises (RTN-02): the table `predefined_set`, one row per set,
 * owned by its routine exercise (deleted with it through the foreign key), with its position and one nullable column
 * per value a set can have, in the units of `workout_set` (NULL is a blank field).
 *
 * The migration only adds: no existing row or value changes, no predefined set exists afterwards, the triggers of
 * version 8 stay as they are, and SQLite's `application_id` (the record mark stamp) is not touched. A new installation
 * gets the same table from Room, so both end with the same schema. Written out as it was at version 11 instead of
 * reusing the entity; `SetsmithDatabaseMigration10To11Test` checks it.
 */
internal object Migration10To11 : Migration(startVersion = 10, endVersion = 11) {
    /** The table and its index, as Room creates them at version 11. */
    private val statements =
        listOf(
            "CREATE TABLE IF NOT EXISTS `predefined_set` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`routine_exercise_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `weight_kg` REAL, " +
                "`reps` INTEGER, `distance_m` REAL, `distance_unit` TEXT, `duration_s` INTEGER, " +
                "FOREIGN KEY(`routine_exercise_id`) REFERENCES `routine_exercise`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_predefined_set_routine_exercise_id_position` " +
                "ON `predefined_set` (`routine_exercise_id`, `position`)",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        statements.forEach { connection.execSQL(it) }
    }
}
