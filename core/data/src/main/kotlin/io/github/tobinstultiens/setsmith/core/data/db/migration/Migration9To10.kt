package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 10 adds a superset's rest timer option (TLS-01): the column `rest_after_full_round` of `superset`, whether
 * the rest timer starts automatically only after a full round of the superset. It is off (0) for every existing
 * superset, as for a new one.
 *
 * The migration only adds: `ALTER TABLE ... ADD COLUMN` keeps every row and value, and appends the column to the
 * stored table definition, where a new installation's table (from the entity) has it too, so both end with the same
 * schema. The triggers of version 8 stay as they are ([SupersetTriggers] still names version 8's): adding a column
 * to `superset` does not touch them, and none of them reads the column list. SQLite's `application_id` (the record
 * mark stamp) is not touched. Written out as it was at version 10 instead of reusing the entity;
 * `SetsmithDatabaseMigration9To10Test` checks it.
 */
internal object Migration9To10 : Migration(startVersion = 9, endVersion = 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `superset` ADD COLUMN `rest_after_full_round` INTEGER NOT NULL DEFAULT 0",
        )
    }
}
