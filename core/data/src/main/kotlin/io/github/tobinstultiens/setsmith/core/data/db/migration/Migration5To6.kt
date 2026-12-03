package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 6 lets the user change the order of a day's exercises (LOG-07): it adds `workout_set.exercise_position`,
 * the place of the set's exercise among the exercises of its date, the same for every set of that exercise on that
 * date.
 *
 * Until now a day listed its exercises in the order they were first logged (the lowest set id of each exercise on
 * that date). Every existing set gets the rank of its exercise in exactly that order, 0 for the first exercise of
 * the day, 1 for the next, and so on, so every day shows its exercises and sets as it did before. The rank of an
 * exercise is the number of other exercises of the same date whose first set has a lower id; it is counted with
 * plain subqueries (no window functions), which every SQLite version runs.
 *
 * No other column, no other table and no existing value is changed; the table is extended, not rebuilt, and SQLite
 * places the added column before the table's foreign key clauses, so the stored schema is the same as that of a new
 * installation. The order of the sets within an exercise (`set_order`) stays as it is.
 *
 * Written out as it was at version 6 instead of reusing the entities. `SetsmithDatabaseMigrationTest` checks that
 * every row is kept, that every day keeps its order, and that a new installation and an upgraded one end with the
 * same schema. Room runs this step once, in the transaction that also raises the version, so an interrupted
 * upgrade leaves version 5 untouched.
 */
internal object Migration5To6 : Migration(startVersion = 5, endVersion = 6) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `workout_set` ADD COLUMN `exercise_position` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "UPDATE workout_set SET exercise_position = (" +
                "SELECT COUNT(DISTINCT other.exercise_id) FROM workout_set AS other " +
                "WHERE other.date = workout_set.date " +
                "AND other.exercise_id != workout_set.exercise_id " +
                "AND other.id < (" +
                "SELECT MIN(mine.id) FROM workout_set AS mine " +
                "WHERE mine.date = workout_set.date AND mine.exercise_id = workout_set.exercise_id))",
        )
    }
}
