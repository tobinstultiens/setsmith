package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import io.github.tobinstultiens.setsmith.core.data.db.migration.Migration11To12
import io.github.tobinstultiens.setsmith.core.data.db.migration.Migration7To8

// What installations of earlier schema versions hold, for the migration tests: each version's data builds on
// the one before. The SQL is frozen at the version it describes.

/**
 * What a version 16 installation holds: version 15's data with EFF-01's: an effort on the heaviest set and a drop of
 * 70 % under it, a planned set with a rep range and a target effort on a later day, and a plan (a rep range's top, an
 * effort and drops) on the first predefined set.
 */
internal fun SQLiteConnection.fillLikeAVersion16Installation() {
    fillLikeAVersion15Installation()
    val heaviest = "(SELECT id FROM workout_set ORDER BY weight_kg DESC, id LIMIT 1)"
    execSQL("UPDATE workout_set SET effort = 9 WHERE id = $heaviest")
    execSQL(
        "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, set_type, parent_set_id, " +
            "exercise_position, drop_percent) " +
            "SELECT exercise_id, date, set_order, weight_kg * 0.7, reps, 'DROP', id, exercise_position, 70 " +
            "FROM workout_set WHERE id = $heaviest",
    )
    execSQL(
        "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, plan_reps_min, plan_reps_max, " +
            "plan_effort, is_planned) SELECT id, '2026-02-10', 1, 100.0, 0, 5, 8, 8, 1 FROM exercise " +
            "WHERE name = 'Barbell Squat'",
    )
    execSQL(
        "UPDATE predefined_set SET reps_max = 8, effort = 8, drops = '70,50' " +
            "WHERE id = (SELECT MIN(id) FROM predefined_set)",
    )
}

/**
 * What a version 15 installation holds: version 14's data with body tracker goals (BDY-02): body weight to decrease
 * and the waist to a specific value with its start, and a set with a comment that is completed on the squat's day.
 */
internal fun SQLiteConnection.fillLikeAVersion15Installation() {
    fillLikeAVersion14Installation()
    execSQL("UPDATE measurement SET goal_kind = 'decrease' WHERE id = 1")
    execSQL("UPDATE measurement SET goal_kind = 'value', goal_value = 81.28, goal_start = 86.36 WHERE id = 4")
    execSQL(
        "UPDATE workout_set SET is_completed = 1, comment = 'paused reps' WHERE id = " +
            "(SELECT MAX(id) FROM workout_set WHERE weight_kg > 0)",
    )
}

/**
 * What a version 14 installation holds: version 13's data (with the body tracker's measurements and entries of version
 * 2), two default plates and a custom one switched off, an exercise's own bar weight (TLS-03), and more
 * body tracker data the way people log it: several weigh-ins on one day, a body fat series, a custom measurement in
 * its own pounds that was switched off, and the waist switched on with entries.
 */
internal fun SQLiteConnection.fillLikeAVersion14Installation() {
    fillLikeAVersion13Installation()
    execSQL(
        "INSERT INTO plate (weight, unit, color, quantity, is_enabled, position, is_default) VALUES " +
            "(20.0, 'kg', -14776091, 10, 1, 0, 1), (7.5, 'kg', -1754827, 2, 0, 1, 0), " +
            "(45.0, 'lb', -14776091, 6, 1, 0, 1)",
    )
    execSQL("UPDATE exercise SET bar_weight_kg = 15.0 WHERE name = 'Barbell Squat'")
    execSQL(
        "INSERT INTO measurement (name, unit, custom_unit, built_in, is_enabled, position) VALUES " +
            "('Waist', 'length', '', 'WAIST', 1, 3), ('Backpack', 'lb', '', NULL, 0, 4)",
    )
    execSQL(
        "INSERT INTO measurement_entry (measurement_id, date_time, value, comment) VALUES " +
            "(1, '2026-01-17T07:30', 81.0, 'before breakfast'), (1, '2026-01-17T21:15', 82.1, 'evening'), " +
            "(1, '2026-01-17T21:15', 82.0, 'same minute'), (2, '2026-01-15T07:30', 18.5, ''), " +
            "(2, '2026-02-15T07:30', 17.9, ''), (4, '2026-01-20T08:00', 86.36, 'navel'), " +
            "(5, '2026-01-20T08:00', 13.6078, '30 lb')",
    )
}

/**
 * What a version 13 installation holds: version 12's data and two exercise goals (PRG-07), a max weight goal of the
 * squat with a start date and a workout reps goal of the row without dates, put in the other order by hand.
 */
internal fun SQLiteConnection.fillLikeAVersion13Installation() {
    fillLikeAVersion12Installation()
    execSQL(
        "INSERT INTO goal (exercise_id, goal_type, target, start_date, end_date, position) " +
            "SELECT id, 'MAX_WEIGHT', 140.0, '2026-01-01', NULL, 1 FROM exercise WHERE name = 'Barbell Squat'",
    )
    execSQL(
        "INSERT INTO goal (exercise_id, goal_type, target, start_date, end_date, position) " +
            "SELECT id, 'WORKOUT_REPS', 50.0, NULL, NULL, 0 FROM exercise WHERE name = 'Barbell Row'",
    )
}

/**
 * What a version 12 installation holds: version 11's data, the triggers version 12 created (the exported schema the
 * test helper creates the file from has none), and a superset (RTN-03) of the first two exercises of the first
 * routine's lower day, named "Legs", with the rest after the full round.
 */
internal fun SQLiteConnection.fillLikeAVersion12Installation() {
    fillLikeAVersion11Installation()
    Migration11To12.triggers.forEach { execSQL(it) }
    execSQL(
        "INSERT INTO routine_superset (routine_day_id, name, color, rest_after_full_round) " +
            "VALUES (2, 'Legs', -1739917, 1)",
    )
    execSQL(
        "INSERT INTO routine_superset_exercise (routine_exercise_id, superset_id) " +
            "SELECT id, (SELECT MAX(id) FROM routine_superset) FROM routine_exercise WHERE routine_day_id = 2 " +
            "ORDER BY position, id LIMIT 2",
    )
}

/**
 * What a version 11 installation holds: version 10's data with predefined sets (RTN-02) on the first routine's lower
 * day: the squat with a fixed and a blank set, the run with a distance in kilometres, the hip opener with a time, and
 * the copy's squat with one set of its own.
 */
internal fun SQLiteConnection.fillLikeAVersion11Installation() {
    fillLikeAVersion10Installation()
    val lowerSquat = "(SELECT MIN(id) FROM routine_exercise WHERE routine_day_id = 2)"
    val lower = "(SELECT id FROM routine_exercise WHERE routine_day_id = 2 AND position ="
    val sets =
        listOf(
            "$lowerSquat, 0, 100.0, 5, NULL, NULL, NULL",
            "$lowerSquat, 1, NULL, NULL, NULL, NULL, NULL",
            "$lower 1), 0, NULL, NULL, NULL, NULL, 60",
            "$lower 2), 0, NULL, NULL, 5000.0, 'km', NULL",
            "(SELECT MAX(id) FROM routine_exercise), 0, 80.0, 8, NULL, NULL, NULL",
        )
    sets.forEach { values ->
        execSQL(
            "INSERT INTO predefined_set " +
                "(routine_exercise_id, position, weight_kg, reps, distance_m, distance_unit, duration_s) " +
                "VALUES ($values)",
        )
    }
}

/**
 * What a version 10 installation holds: version 9's data with the superset's rest option (TLS-01) on, and routines
 * the way people build them (RTN-01): the first routine gets a second day with a weight-and-reps, a time and a
 * distance exercise, the same exercise twice, the days reordered, and the routine copied.
 */
internal fun SQLiteConnection.fillLikeAVersion10Installation() {
    fillLikeAVersion9Installation()
    execSQL("UPDATE superset SET rest_after_full_round = 1 WHERE id = 1")
    execSQL("INSERT INTO routine_day (routine_id, name, position) VALUES (1, 'Lower', 1)")
    listOf("Barbell Squat", "Hip Opener", "Running", "Barbell Squat").forEachIndexed { position, name ->
        execSQL(
            "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
                "SELECT 2, id, $position FROM exercise WHERE name = '$name'",
        )
    }
    execSQL("UPDATE routine_day SET position = 1 - position WHERE routine_id = 1")
    execSQL("INSERT INTO routine (name, notes) VALUES ('Upper / Lower (copy)', 'Deload\nweek')")
    execSQL("INSERT INTO routine_day (routine_id, name, position) SELECT 2, name, position FROM routine_day")
    execSQL(
        "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
            "SELECT copy.id, routine_exercise.exercise_id, routine_exercise.position FROM routine_exercise " +
            "JOIN routine_day AS original ON original.id = routine_exercise.routine_day_id " +
            "JOIN routine_day AS copy ON copy.routine_id = 2 AND copy.name = original.name",
    )
}

/**
 * What a version 9 installation holds: version 8's data (with its superset and triggers) and two workout times
 * (LOG-10): a finished one on 3 February 2026 and one still running on 4 February, each with its UTC offset.
 */
internal fun SQLiteConnection.fillLikeAVersion9Installation() {
    fillLikeAVersion8Installation()
    execSQL(
        "INSERT INTO workout_time (date, start_utc_ms, start_offset_s, end_utc_ms, end_offset_s) VALUES " +
            "('2026-02-03', 1770138000250, 3600, 1770142200000, 3600), " +
            "('2026-02-04', 1770224400000, 3600, NULL, NULL)",
    )
}

/**
 * What a version 8 installation holds: version 7's data, the triggers version 8 created (the exported schema the
 * test helper builds from has none) and a superset (LOG-11) of the first two exercises of 3 February 2026, with its
 * jump option turned off.
 */
internal fun SQLiteConnection.fillLikeAVersion8Installation() {
    fillLikeAVersion7Installation()
    Migration7To8.triggers.forEach { execSQL(it) }
    execSQL(
        "INSERT INTO superset (id, date, name, color, jump_between_exercises) " +
            "VALUES (1, '2026-02-03', 'Superset 1', -1739917, 0)",
    )
    execSQL(
        "INSERT INTO superset_exercise (superset_id, date, exercise_id) " +
            "SELECT 1, date, exercise_id FROM (SELECT DISTINCT date, exercise_id FROM workout_set " +
            "WHERE date = '2026-02-03' ORDER BY exercise_id LIMIT 2)",
    )
}

/**
 * What a version 7 installation holds: version 6's data and the permanent extras of an exercise (EXR-03): a link, an
 * own increment, a rest time, a default graph and a star.
 */
internal fun SQLiteConnection.fillLikeAVersion7Installation() {
    fillLikeAVersion6Installation()
    execSQL(
        "UPDATE exercise SET link = 'https://example.com/squat', weight_increment_kg = 1.25, rest_seconds = 150, " +
            "default_graph = 'estimated_1rm', is_favourite = 1 WHERE name = 'Barbell Squat'",
    )
}

/**
 * What a version 6 installation holds: version 5's data, a day whose exercises were put in another order by hand
 * (LOG-07), notes on a starter exercise and the record stamp in the file header.
 */
internal fun SQLiteConnection.fillLikeAVersion6Installation() {
    fillLikeAVersion5Installation()
    // Version 5 sets get the positions Migration5To6 gave them; then the user reversed the order of 2026-02-03.
    execSQL(
        "UPDATE workout_set SET exercise_position = (" +
            "SELECT COUNT(DISTINCT other.exercise_id) FROM workout_set AS other " +
            "WHERE other.date = workout_set.date AND other.exercise_id != workout_set.exercise_id " +
            "AND other.id < (SELECT MIN(mine.id) FROM workout_set AS mine " +
            "WHERE mine.date = workout_set.date AND mine.exercise_id = workout_set.exercise_id))",
    )
    execSQL("UPDATE workout_set SET exercise_position = 2 - exercise_position WHERE date = '2026-02-03'")
    execSQL("UPDATE exercise SET notes = 'Knees out\nbrace' WHERE name = 'Barbell Squat'")
    execSQL("PRAGMA application_id = 1397052417")
}

/**
 * What a version 5 installation holds: version 4's data, a routine, and workouts logged the way people log:
 * exercises interleaved, a day continued later, a set deleted (so an exercise's first set moves), set orders
 * with a gap, comments and ticks.
 */
internal fun SQLiteConnection.fillLikeAVersion5Installation() {
    fillLikeAVersion4Installation()
    execSQL("INSERT INTO routine (name) VALUES ('Upper / Lower')")
    execSQL("INSERT INTO routine_day (routine_id, name, position) VALUES (1, 'Upper', 0)")
    execSQL(
        "INSERT INTO routine_exercise (routine_day_id, exercise_id, position) " +
            "SELECT 1, id, 0 FROM exercise WHERE name = 'Barbell Row'",
    )
    val log =
        listOf(
            "2026-02-01" to "Barbell Squat",
            "2026-02-01" to "Barbell Bench Press",
            "2026-02-01" to "Barbell Squat",
            "2026-02-03" to "Barbell Row",
            "2026-02-01" to "Barbell Row",
            "2026-02-01" to "Barbell Bench Press",
            "2026-02-03" to "Barbell Squat",
            "2026-02-01" to "Deadlift",
            "2026-02-01" to "Barbell Bench Press",
            "2026-02-03" to "Barbell Bench Press",
            "2026-02-03" to "Barbell Squat",
            "2026-02-01" to "Barbell Squat",
            "2026-02-01" to "Deadlift",
            "2026-02-03" to "Barbell Row",
            "2026-02-01" to "Barbell Row",
            "2026-02-03" to "Barbell Bench Press",
            "2026-02-01" to "Barbell Bench Press",
            "2026-02-03" to "Barbell Row",
            "2026-02-01" to "Barbell Squat",
            "2026-02-03" to "Barbell Squat",
        )
    log.forEachIndexed { index, (date, name) ->
        execSQL(
            "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, comment, is_completed) " +
                "SELECT id, '$date', " +
                "(SELECT COUNT(*) + 1 FROM workout_set WHERE date = '$date' AND exercise_id = exercise.id), " +
                "${60 + index * 2.5}, ${5 + index % 4}, '${if (index % 5 == 0) "note $index" else ""}', " +
                "${if (index % 3 == 0) 1 else 0} FROM exercise WHERE name = '$name'",
        )
    }
    // The first squat set of 2026-02-01 is deleted: from then on the bench press was logged first that day.
    execSQL(
        "DELETE FROM workout_set WHERE id = (SELECT MIN(workout_set.id) FROM workout_set " +
            "JOIN exercise ON exercise.id = workout_set.exercise_id " +
            "WHERE date = '2026-02-01' AND exercise.name = 'Barbell Squat')",
    )
}

/** What a version 4 installation holds: version 3's data, and exercises with notes and their own unit. */
internal fun SQLiteConnection.fillLikeAVersion4Installation() {
    fillLikeAVersion3Installation()
    execSQL("UPDATE exercise SET notes = 'Slow', weight_unit = 'lb' WHERE name = 'Wrist Curl'")
    execSQL("UPDATE exercise SET weight_unit = 'kg' WHERE name = 'Barbell Bench Press'")
}

/** What a version 3 installation holds: version 2's data, its categories ordered, and sets with comments. */
internal fun SQLiteConnection.fillLikeAVersion3Installation() {
    fillLikeAVersion2Installation()
    execSQL(
        "UPDATE category SET position = (SELECT COUNT(*) FROM category AS earlier WHERE earlier.id < category.id)",
    )
}

/**
 * What a version 2 installation holds: the starter data, a user's own categories (one in lower case, to
 * check the order ignores case), exercises, sets and a comment, and body tracker measurements with entries.
 */
internal fun SQLiteConnection.fillLikeAVersion2Installation() {
    fillLikeAVersion1Installation()
    execSQL("INSERT INTO category (name, color) VALUES ('arms', -1)")
    execSQL(
        "INSERT INTO exercise (name, category_id, type) " +
            "SELECT 'Wrist Curl', MAX(id), 'WEIGHT_AND_REPS' FROM category",
    )
    execSQL(
        "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps) " +
            "SELECT id, '2026-01-17', 1, 12.5, 15 FROM exercise WHERE name = 'Wrist Curl'",
    )
    execSQL(
        "INSERT INTO measurement (name, unit, custom_unit, built_in, is_enabled, position) VALUES " +
            "('Body Weight', 'weight', '', 'BODY_WEIGHT', 1, 0), ('Body Fat', '%', '', 'BODY_FAT', 1, 1), " +
            "('Resting pulse', 'custom', 'bpm', NULL, 1, 2)",
    )
    execSQL(
        "INSERT INTO measurement_entry (measurement_id, date_time, value, comment) VALUES " +
            "(1, '2026-01-15T07:30', 81.5, 'morning'), (1, '2026-01-16T07:30', 81.2, ''), " +
            "(3, '2026-01-16T07:31', 52, '')",
    )
}

/**
 * Starter data as version 1 seeded it ([insertStarterDataAsVersion1Did], frozen in [FirstEditionStarterData]), plus a
 * user's own category, sets and comment.
 */
internal fun SQLiteConnection.fillLikeAVersion1Installation() {
    insertStarterDataAsVersion1Did()
    execSQL("INSERT INTO category (name, color) VALUES ('Mobility', -16777216)")
    execSQL("INSERT INTO exercise (name, category_id, type) SELECT 'Hip Opener', MAX(id), 'TIME' FROM category")
    for (order in 1..8) {
        execSQL(
            "INSERT INTO workout_set " +
                "(exercise_id, date, set_order, weight_kg, reps, comment, is_personal_record) " +
                "SELECT id, '2026-01-15', $order, ${80 + order * 2.5}, 8, 'set $order', ${order % 2} " +
                "FROM exercise WHERE name = 'Barbell Bench Press'",
        )
    }
    execSQL(
        "INSERT INTO workout_set (exercise_id, date, set_order, duration_s) " +
            "SELECT id, '2026-01-16', 1, 90 FROM exercise WHERE name = 'Hip Opener'",
    )
    execSQL("INSERT INTO workout_comment (date, comment) VALUES ('2026-01-15', 'felt strong')")
}

internal suspend fun SetsmithDatabase.schema(): List<List<String>> =
    useReaderConnection { connection ->
        connection.usePrepared(
            "SELECT type, name, tbl_name, sql FROM sqlite_master " +
                "WHERE name NOT IN ('room_master_table', 'android_metadata', 'sqlite_sequence') " +
                "AND sql IS NOT NULL ORDER BY name",
        ) { statement ->
            buildList {
                while (statement.step()) add((0..3).map { statement.getText(it) })
            }
        }
    }

internal fun SQLiteConnection.tableNames(): List<String> =
    prepare(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
            "AND name NOT IN ('room_master_table', 'android_metadata') ORDER BY name",
    ).use { statement ->
        buildList { while (statement.step()) add(statement.getText(0)) }
    }
