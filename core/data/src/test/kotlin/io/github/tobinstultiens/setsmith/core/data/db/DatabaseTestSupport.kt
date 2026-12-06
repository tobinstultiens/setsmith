package io.github.tobinstultiens.setsmith.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate

internal val context: Context get() = ApplicationProvider.getApplicationContext()

/**
 * An in-memory database with the app's configuration. Tests run on the JVM, where the
 * framework driver (backed by Robolectric) replaces the bundled native driver of the app.
 */
internal fun inMemoryDatabase(seeded: Boolean = false): SetsmithDatabase {
    val builder = Room.inMemoryDatabaseBuilder(context, SetsmithDatabase::class.java)
    return if (seeded) {
        builder.applySetsmithConfiguration(AndroidSQLiteDriver()).build()
    } else {
        // The triggers are part of the schema (LOG-11), so even an unseeded database has them.
        builder.setDriver(AndroidSQLiteDriver()).addCallback(TriggerCallback()).build()
    }
}

/** A database file in the app's database directory, configured like the app's own. */
internal fun fileDatabase(
    name: String,
    vararg extraCallbacks: RoomDatabase.Callback,
): SetsmithDatabase =
    Room
        .databaseBuilder(context, SetsmithDatabase::class.java, name)
        .applySetsmithConfiguration(AndroidSQLiteDriver())
        .apply { extraCallbacks.forEach { addCallback(it) } }
        .build()

/** Collects every emission of [flow] into a channel, so a test can wait for the next one. */
internal fun <T> CoroutineScope.emissionsOf(flow: Flow<T>): Channel<T> {
    val channel = Channel<T>(Channel.UNLIMITED)
    launch { flow.collect { channel.send(it) } }
    return channel
}

/** Receives emissions until one matches [predicate] and returns it. */
internal suspend fun <T> Channel<T>.receiveUntil(predicate: (T) -> Boolean): T {
    while (true) {
        val item = receive()
        if (predicate(item)) return item
    }
}

internal val day: LocalDate = LocalDate.of(2026, 1, 15)

internal fun category(
    name: String = "Chest",
    position: Int = 0,
) = CategoryEntity(name = name, color = 0xFFE53935.toInt(), position = position)

/** Every row of [table] ordered by its first column, each column as text (NULL as "null"). */
internal fun SQLiteConnection.dump(table: String): List<List<String>> =
    prepare("SELECT * FROM $table ORDER BY 1").use { it.rows() }

internal fun SQLiteConnection.count(table: String): Int =
    prepare("SELECT COUNT(*) FROM $table").use { statement ->
        statement.step()
        statement.getLong(0).toInt()
    }

/** The tables that hold the user's data at versions 2 to 4 (version 1 had no body tracker). */
internal val version4Tables =
    listOf("category", "exercise", "measurement", "measurement_entry", "workout_comment", "workout_set")

/** The routine tables added in version 5 (RTN-01). */
internal val routineTables = listOf("routine", "routine_day", "routine_exercise")

/** The tables that hold the user's data at versions 5 to 7. */
internal val version7Tables = (version4Tables + routineTables).sorted()

/** The superset tables added in version 8 (LOG-11). */
internal val supersetTables = listOf("superset", "superset_exercise")

/** The tables that hold the user's data at version 8. */
internal val version8Tables = (version7Tables + supersetTables).sorted()

/** The workout timer's table added in version 9 (LOG-10). */
internal const val WORKOUT_TIME_TABLE = "workout_time"

/** The tables that hold the user's data at versions 9 and 10. */
internal val version10Tables = (version8Tables + WORKOUT_TIME_TABLE).sorted()

/** The predefined sets of the routine exercises, added in version 11 (RTN-02). */
internal const val PREDEFINED_SET_TABLE = "predefined_set"

/** The tables that hold the user's data at version 11. */
internal val version11Tables = (version10Tables + PREDEFINED_SET_TABLE).sorted()

/** The supersets of routine days, added in version 12 (RTN-03). */
internal val routineSupersetTables = listOf("routine_superset", "routine_superset_exercise")

/** The tables that hold the user's data at version 12. */
internal val version12Tables = (version11Tables + routineSupersetTables).sorted()

/** The exercise goals, added in version 13 (PRG-07). */
internal const val GOAL_TABLE = "goal"

/** The tables that hold the user's data at version 13. */
internal val version13Tables = (version12Tables + GOAL_TABLE).sorted()

/** The plates of the plate calculator, added in version 14 (TLS-03). */
internal const val PLATE_TABLE = "plate"

/** The tables that hold the user's data at version 14. */
internal val version14Tables = (version13Tables + PLATE_TABLE).sorted()

/** The tables that hold the user's data, every one but Room's own; versions 15 and 16 added columns, no table. */
internal val dataTables = version14Tables

/** The triggers of version 8 (workout supersets, LOG-11). */
internal val version8Triggers =
    listOf(
        "superset_dissolves_below_two",
        "superset_exercise_leaves_with_last_set",
        "superset_exercise_leaves_with_moved_set",
    )

/** The triggers of the routine supersets, added in version 12 (RTN-03). */
internal val version12Triggers =
    listOf(
        "routine_superset_dissolves_below_two",
        "routine_superset_exercise_leaves_with_deleted_exercise",
        "routine_superset_exercise_leaves_with_moved_exercise",
    )

/** The triggers of the current schema, by name, as `sqlite_master` lists them sorted. */
internal val currentTriggers = (version8Triggers + version12Triggers).sorted()

/** Every row of every table in [dataTables], as [dump] gives them. */
internal suspend fun SetsmithDatabase.dumpAll(): Map<String, List<List<String>>> =
    useReaderConnection { connection ->
        dataTables.associateWith { table -> connection.usePrepared("SELECT * FROM $table ORDER BY 1") { it.rows() } }
    }

/**
 * Every table of the database by name (read from `sqlite_master`, so a table added later is compared too), each as
 * its column names followed by its rows (by their first column, numbers as numbers, then by all their values, so
 * rows that share the first column come in the same order in every dump), and the database header.
 */
internal suspend fun SetsmithDatabase.dumpEverything(): Map<String, List<List<String>>> =
    useReaderConnection { connection ->
        val tables =
            connection.usePrepared("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name") {
                buildList { while (it.step()) add(it.getText(0)) }
            }
        val header =
            listOf("PRAGMA application_id", "PRAGMA user_version").associateWith { pragma ->
                connection.usePrepared(pragma) {
                    it.step()
                    listOf(listOf(it.getLong(0).toString()))
                }
            }
        header +
            tables.associateWith { table ->
                connection.usePrepared("SELECT * FROM \"$table\"") { statement ->
                    val columns = (0 until statement.getColumnCount()).map { statement.getColumnName(it) }
                    val rows =
                        statement.rows().sortedWith(
                            compareBy({ it.first().toLongOrNull() }, { it.first() }, { it.joinToString("\u0000") }),
                        )
                    listOf(columns) + rows
                }
            }
    }

/** The first column of every row [pragma] gives. */
internal suspend fun SetsmithDatabase.pragmaRows(pragma: String): List<String> =
    useReaderConnection { connection ->
        connection.usePrepared(pragma) { buildList { while (it.step()) add(it.getText(0)) } }
    }

private fun SQLiteStatement.rows(): List<List<String>> =
    buildList {
        while (step()) add((0 until getColumnCount()).map { if (isNull(it)) "null" else getText(it) })
    }

internal fun exercise(
    categoryId: Long,
    name: String = "Barbell Bench Press",
) = ExerciseEntity(name = name, categoryId = categoryId, type = "WEIGHT_AND_REPS")

internal fun set(
    exerciseId: Long,
    date: LocalDate = day,
    order: Int = 1,
    weightKg: Double = 80.0,
    reps: Int = 8,
) = WorkoutSetEntity(
    exerciseId = exerciseId,
    date = date,
    order = order,
    weightKg = weightKg,
    reps = reps,
    distanceMetres = 0.0,
    durationSeconds = 0,
    distanceUnit = "m",
    comment = "",
    isCompleted = false,
    isPersonalRecord = false,
    setType = "NORMAL",
    parentSetId = null,
)

internal fun routine(
    name: String = "Push",
    notes: String = "",
) = RoutineEntity(name = name, notes = notes)
