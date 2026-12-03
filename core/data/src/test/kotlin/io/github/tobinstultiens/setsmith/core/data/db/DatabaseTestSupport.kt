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
        builder.setDriver(AndroidSQLiteDriver()).build()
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

/** The tables that hold the user's data, every one but Room's own. */
internal val dataTables = (version4Tables + routineTables).sorted()

/** Every row of every table in [dataTables], as [dump] gives them. */
internal suspend fun SetsmithDatabase.dumpAll(): Map<String, List<List<String>>> =
    useReaderConnection { connection ->
        dataTables.associateWith { table -> connection.usePrepared("SELECT * FROM $table ORDER BY 1") { it.rows() } }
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
