package io.github.tobinstultiens.setsmith.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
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

internal fun category(name: String = "Chest") = CategoryEntity(name = name, color = 0xFFE53935.toInt())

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
