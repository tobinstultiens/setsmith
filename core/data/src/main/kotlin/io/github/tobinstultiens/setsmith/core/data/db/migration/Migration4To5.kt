package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 5 adds routines (RTN-01): the tables `routine`, `routine_day` (the days of a routine, ordered by
 * `position`) and `routine_exercise` (the exercises of a day, ordered by `position`; an exercise may appear more
 * than once). The foreign keys cascade: deleting a routine deletes its days, deleting a day deletes its exercises,
 * and deleting an exercise from the database removes it from every routine.
 *
 * Only new tables are created; no existing table, column or row is touched, and a new database starts without
 * routines exactly like an upgraded one (there is no seed for them). Predefined sets (RTN-02) and supersets
 * (RTN-03) bring their own migrations.
 *
 * Written out as it was at version 5 instead of reusing the entities; `SetsmithDatabaseMigrationTest` checks that a
 * new installation and an upgraded one end with the same schema. Room runs this step once, in the transaction that
 * also raises the version, so an interrupted upgrade leaves version 4 untouched.
 */
internal object Migration4To5 : Migration(startVersion = 4, endVersion = 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `notes` TEXT NOT NULL DEFAULT '')",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine_day` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`routine_id` INTEGER NOT NULL, `name` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                "FOREIGN KEY(`routine_id`) REFERENCES `routine`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_routine_day_routine_id_position` " +
                "ON `routine_day` (`routine_id`, `position`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `routine_exercise` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`routine_day_id` INTEGER NOT NULL, `exercise_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "FOREIGN KEY(`routine_day_id`) REFERENCES `routine_day`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`exercise_id`) REFERENCES `exercise`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_routine_exercise_routine_day_id_position` " +
                "ON `routine_exercise` (`routine_day_id`, `position`)",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_routine_exercise_exercise_id` ON `routine_exercise` (`exercise_id`)",
        )
    }
}
