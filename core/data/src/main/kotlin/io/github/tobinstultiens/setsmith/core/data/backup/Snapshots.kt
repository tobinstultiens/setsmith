package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room3.useWriterConnection
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException

internal const val BACKUP_LOG_TAG = "Backup"

/**
 * Writes a consistent copy of [database] to [target] with `VACUUM INTO`, on Room's writer connection.
 *
 * SQLite builds the copy inside one read transaction, so it is a snapshot of everything committed so far,
 * including what still sits in the WAL file, while the app keeps the database open. Holding the writer
 * connection also keeps app writes waiting until the copy is done. The copy is a single file: no WAL.
 */
internal suspend fun snapshotDatabase(
    database: SetsmithDatabase,
    target: File,
) {
    target.delete()
    database.useWriterConnection { connection ->
        connection.usePrepared("VACUUM INTO ?") { statement ->
            statement.bindText(1, target.absolutePath)
            statement.step()
        }
    }
}

/** Writes [preferences] to [file] in DataStore's format, through a short-lived DataStore of its own. */
internal suspend fun writeSettingsFile(
    file: File,
    preferences: Preferences,
    dispatcher: CoroutineDispatcher,
) {
    withTemporaryStore(file, dispatcher) { store -> store.updateData { preferences } }
    // DataStore writes nothing for empty settings; an empty file reads back as empty settings.
    if (!file.exists()) file.createNewFile()
}

/** Reads the settings in [file]; throws an [IOException] (DataStore's CorruptionException) if it is damaged. */
internal suspend fun readSettingsFile(
    file: File,
    dispatcher: CoroutineDispatcher,
): Preferences = withTemporaryStore(file, dispatcher) { it.data.first() }

private suspend fun <T> withTemporaryStore(
    file: File,
    dispatcher: CoroutineDispatcher,
    block: suspend (DataStore<Preferences>) -> T,
): T {
    val job = Job()
    try {
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(dispatcher + job)) { file }
        return block(store)
    } finally {
        // DataStore allows one instance per file; the next one may only start after this one has stopped.
        job.cancelAndJoin()
    }
}

/**
 * Runs [block] and returns null instead of throwing: a backup or restore that fails for any reason reports
 * the failure and leaves the data as it was; it never crashes the app. Cancellation still cancels.
 */
@Suppress("TooGenericExceptionCaught")
internal inline fun <T> guarded(
    step: String,
    block: () -> T,
): T? =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (failure: Exception) {
        DataLog.warn(BACKUP_LOG_TAG, "Backup step '$step' failed", failure)
        null
    }

/** True if this failure, or one of its causes, is the storage being full. */
internal fun IOException.isOutOfSpace(): Boolean =
    generateSequence<Throwable>(this) { it.cause }
        .any { it.message?.contains("ENOSPC") == true || it.message?.contains("No space left") == true }
