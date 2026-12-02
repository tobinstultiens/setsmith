package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 4 gives exercises notes and a weight unit (EXR-02): it adds `exercise.notes` (empty) and
 * `exercise.weight_unit` (`'app'`, follow the app's unit system), so every existing exercise looks and behaves
 * exactly as before.
 *
 * No row is rewritten and no other table or column is touched. The table is extended, not rebuilt: dropping and
 * recreating `exercise` would let the foreign key from `workout_set` (ON DELETE CASCADE) delete every logged set.
 * SQLite places the added columns before the table's foreign key clause, so the stored schema is the same as that
 * of a new installation; `SetsmithDatabaseMigrationTest` checks it.
 *
 * Written out as it was at version 4 instead of reusing the entities. A new installation gets the same values from
 * the column defaults when the seed inserts the starter exercises. Room runs this step once, in the transaction
 * that also raises the version, so an interrupted upgrade leaves version 3 untouched.
 */
internal object Migration3To4 : Migration(startVersion = 3, endVersion = 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `weight_unit` TEXT NOT NULL DEFAULT 'app'")
    }
}
