package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 7 keeps permanent extras with an exercise (EXR-03): a link, its own weight increment (kilograms), a default
 * rest time (seconds), a default graph (the stored code of a graph metric) and whether it is starred.
 *
 * Every column is added with the value that means "not set": an empty link, NULL for the increment, the rest time and
 * the graph (the app's defaults), and 0 for the star. So every existing exercise, starter or the user's own, reads
 * exactly as it did, and no existing value of any table changes: the table is extended, not rebuilt. SQLite places
 * added columns before the table's foreign key clause, so the stored schema is the same as that of a new
 * installation. SQLite's `application_id` (the record mark stamp) is not touched.
 *
 * Written out as it was at version 7 instead of reusing the entities. `SetsmithDatabaseMigration6To7Test` checks
 * that every row and value is kept, that the new columns read as "not set", and that a new installation and an
 * upgraded one end with the same schema. Room runs this step once, in the transaction that also raises the version,
 * so an interrupted upgrade leaves version 6 untouched.
 */
internal object Migration6To7 : Migration(startVersion = 6, endVersion = 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `link` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `weight_increment_kg` REAL")
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `rest_seconds` INTEGER")
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `default_graph` TEXT")
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `is_favourite` INTEGER NOT NULL DEFAULT 0")
    }
}
