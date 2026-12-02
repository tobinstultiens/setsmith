package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 3 lets the user order categories by hand (EXR-01): it adds `category.position`.
 *
 * Existing categories get the positions of the order they were shown in until now, by name ignoring case and
 * then by id (`ORDER BY name COLLATE NOCASE, id`), so switching to the manual order shows nothing moved. No other
 * table and no other column is touched; the table is extended, not rebuilt, so the foreign keys from `exercise`
 * never see the category rows go away.
 *
 * Written out as it was at version 3 instead of reusing the entities or the seed. A new installation gets the
 * same positions from the seed (the starter categories are listed alphabetically); `SetsmithDatabaseMigrationTest`
 * checks that both paths end with the same schema and the same rows. Room runs this step once, in the
 * transaction that also raises the version, so an interrupted upgrade leaves version 2 untouched.
 */
internal object Migration2To3 : Migration(startVersion = 2, endVersion = 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `category` ADD COLUMN `position` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "UPDATE category SET position = (" +
                "SELECT COUNT(*) FROM category AS earlier " +
                "WHERE earlier.name < category.name COLLATE NOCASE " +
                "OR (earlier.name = category.name COLLATE NOCASE AND earlier.id < category.id))",
        )
    }
}
