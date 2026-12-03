package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 9 adds the workout timer (LOG-10): the table `workout_time`, at most one row per day (the date is the key)
 * with the start and the optional end of that day's workout, each as UTC epoch milliseconds and the UTC offset in
 * seconds the device had then. A running timer is a row without an end.
 *
 * The migration only adds: no existing row or value changes, the new table starts empty, the triggers of version 8
 * stay as they are (none is added; [SupersetTriggers] still names version 8's) and SQLite's `application_id` (the
 * record mark stamp) is not touched. A new installation gets the same table from Room. Written out as it was at
 * version 9 instead of reusing the entity; `SetsmithDatabaseMigration8To9Test` checks it.
 */
internal object Migration8To9 : Migration(startVersion = 8, endVersion = 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_time` (`date` TEXT NOT NULL, `start_utc_ms` INTEGER NOT NULL, " +
                "`start_offset_s` INTEGER NOT NULL, `end_utc_ms` INTEGER, `end_offset_s` INTEGER, " +
                "PRIMARY KEY(`date`))",
        )
    }
}
