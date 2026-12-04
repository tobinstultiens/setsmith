package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 14 adds the plate calculator (TLS-03): the column `bar_weight_kg` of `exercise` (an exercise's own bar weight
 * in kilograms, NULL for the default bar), the table `plate` (a weight in the plate's own unit, the unit's code `kg` or
 * `lb`, a colour, the quantity owned, on or off, a position and whether it is a default plate), and the default plates
 * of both units.
 *
 * The migration only adds: no existing row or value changes, every exercise reads as "default bar", the triggers of
 * versions 8 and 12 stay as they are, and SQLite's `application_id` (the record mark stamp) is not touched. SQLite
 * places the added column before the table's foreign key clause, so the stored schema is that of a new installation,
 * which gets the same table from Room and the same plates from `StarterPlates`. Written out as it was at version 14
 * instead of reusing the entities or the defaults of the domain; `SetsmithDatabaseMigration13To14Test` checks it,
 * including that both paths end with the same plates. Room runs this step once, in the transaction that also raises
 * the version, so an interrupted upgrade leaves version 13 untouched.
 */
internal object Migration13To14 : Migration(startVersion = 13, endVersion = 14) {
    /** The column and the table, as Room creates them at version 14. */
    private val statements =
        listOf(
            "ALTER TABLE `exercise` ADD COLUMN `bar_weight_kg` REAL",
            "CREATE TABLE IF NOT EXISTS `plate` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`weight` REAL NOT NULL, `unit` TEXT NOT NULL, `color` INTEGER NOT NULL, " +
                "`quantity` INTEGER NOT NULL, `is_enabled` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                "`is_default` INTEGER NOT NULL)",
        )

    /** The default plates at version 14: weight, unit code, colour, quantity, enabled, position, default. */
    private val DEFAULT_PLATES =
        listOf(
            "(50.0, 'kg', -11243910, 10, 1, 0, 1)",
            "(25.0, 'kg', -1754827, 10, 1, 1, 1)",
            "(20.0, 'kg', -14776091, 10, 1, 2, 1)",
            "(15.0, 'kg', -415707, 10, 1, 3, 1)",
            "(10.0, 'kg', -12345273, 10, 1, 4, 1)",
            "(5.0, 'kg', -10720320, 10, 1, 5, 1)",
            "(2.5, 'kg', -2614432, 10, 1, 6, 1)",
            "(1.25, 'kg', -16732991, 10, 1, 7, 1)",
            "(1.0, 'kg', -8227049, 10, 1, 8, 1)",
            "(0.5, 'kg', -765666, 10, 1, 9, 1)",
            "(0.25, 'kg', -7461718, 10, 1, 10, 1)",
            "(100.0, 'lb', -11243910, 10, 1, 0, 1)",
            "(55.0, 'lb', -1754827, 10, 1, 1, 1)",
            "(45.0, 'lb', -14776091, 10, 1, 2, 1)",
            "(35.0, 'lb', -415707, 10, 1, 3, 1)",
            "(25.0, 'lb', -12345273, 10, 1, 4, 1)",
            "(10.0, 'lb', -10720320, 10, 1, 5, 1)",
            "(5.0, 'lb', -2614432, 10, 1, 6, 1)",
            "(2.5, 'lb', -16732991, 10, 1, 7, 1)",
            "(1.25, 'lb', -8227049, 10, 1, 8, 1)",
            "(1.0, 'lb', -291840, 10, 1, 9, 1)",
            "(0.5, 'lb', -765666, 10, 1, 10, 1)",
            "(0.25, 'lb', -7461718, 10, 1, 11, 1)",
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        statements.forEach { connection.execSQL(it) }
        connection.execSQL(
            "INSERT INTO plate (weight, unit, color, quantity, is_enabled, position, is_default) VALUES " +
                DEFAULT_PLATES.joinToString(", "),
        )
    }
}
