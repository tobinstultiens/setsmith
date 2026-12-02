package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 2 adds the body tracker (BDY-01): the `measurement` and `measurement_entry` tables, and
 * the built-in measurements for a database that was created at version 1.
 *
 * Everything here is written out as it was at version 2 instead of reusing the entities or the seed,
 * so later changes to those cannot change what this step does. The rows are the same as the ones
 * `StarterMeasurements` gives a new installation; `SetsmithDatabaseMigrationTest` checks that both
 * paths end with the same schema and the same rows. Room runs this step once, in the transaction
 * that also raises the version, so an interrupted upgrade leaves version 1 untouched.
 */
internal object Migration1To2 : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `measurement` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `unit` TEXT NOT NULL, " +
                "`custom_unit` TEXT NOT NULL DEFAULT '', `built_in` TEXT, " +
                "`is_enabled` INTEGER NOT NULL DEFAULT 1, `position` INTEGER NOT NULL)",
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_measurement_built_in` ON `measurement` (`built_in`)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `measurement_entry` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `measurement_id` INTEGER NOT NULL, " +
                "`date_time` TEXT NOT NULL, `value` REAL NOT NULL, `comment` TEXT NOT NULL DEFAULT '', " +
                "FOREIGN KEY(`measurement_id`) REFERENCES `measurement`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_measurement_entry_measurement_id_date_time` " +
                "ON `measurement_entry` (`measurement_id`, `date_time`)",
        )
        connection.execSQL(
            "INSERT INTO measurement (name, unit, custom_unit, built_in, is_enabled, position) VALUES " +
                BUILT_IN_MEASUREMENTS.joinToString(", "),
        )
    }

    /** The built-in measurements at version 2: name, unit code, built-in code, enabled, position. */
    private val BUILT_IN_MEASUREMENTS =
        listOf(
            "('Body Weight', 'weight', '', 'BODY_WEIGHT', 1, 0)",
            "('Body Fat', '%', '', 'BODY_FAT', 1, 1)",
            "('Neck', 'length', '', 'NECK', 0, 2)",
            "('Shoulders', 'length', '', 'SHOULDERS', 0, 3)",
            "('Chest', 'length', '', 'CHEST', 0, 4)",
            "('Upper Arm', 'length', '', 'UPPER_ARM', 0, 5)",
            "('Forearm', 'length', '', 'FOREARM', 0, 6)",
            "('Waist', 'length', '', 'WAIST', 0, 7)",
            "('Hips', 'length', '', 'HIPS', 0, 8)",
            "('Thigh', 'length', '', 'THIGH', 0, 9)",
            "('Calf', 'length', '', 'CALF', 0, 10)",
        )
}
