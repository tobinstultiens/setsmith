package io.github.tobinstultiens.setsmith.core.data.backup

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteDriver
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.util.zip.ZipFile

/**
 * Backup and restore with files: see [BackupArchive] for the file, [RestoreInstaller] for how a committed
 * restore replaces the live data.
 *
 * A backup copies the database with `VACUUM INTO` on Room's writer connection. SQLite builds the copy
 * inside one read transaction, so it is a consistent snapshot that includes everything committed so far,
 * also what still sits in the WAL file, while the app keeps the database open. Settings are read from the
 * live DataStore and written to a file in DataStore's own format.
 *
 * [prepareRestore] works only inside `restore/staging`: it copies the picked file in, checks the manifest
 * against [BackupRules], verifies every entry's length and CRC, checks the database's header and integrity,
 * opens it with Room so the registered migrations run (never a destructive fallback) and Room validates
 * the resulting schema, and reads the settings. Any failure deletes the staging directory and leaves the
 * live data untouched.
 *
 * All functions run one at a time on [ioDispatcher].
 */
internal class FileBackupRepository(
    private val database: SetsmithDatabase,
    private val settings: DataStore<Preferences>,
    private val locations: BackupLocations,
    private val documents: BackupDocuments,
    private val driver: SQLiteDriver,
    private val openDatabase: (File) -> SetsmithDatabase,
    private val appVersion: String,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {
    private val mutex = Mutex()

    /** The summary of the backup waiting in staging, if this process prepared one. */
    private var prepared: BackupSummary? = null

    override suspend fun writeBackup(destinationUri: String): Boolean =
        serialized { writeBackupTo { documents.openOutput(destinationUri) } }

    override suspend fun writeShareableBackup(fileName: String): String? =
        serialized {
            val directory = locations.shareDir
            // Only the latest shared backup is kept; older ones were handed out already.
            directory.deleteRecursively()
            directory.mkdirs()
            val file = File(directory, File(fileName).name)
            val uri =
                if (writeBackupTo { FileOutputStream(file) }) {
                    guarded("share") { documents.shareableUri(file) }
                } else {
                    null
                }
            if (uri == null) file.delete()
            uri
        }

    override suspend fun prepareRestore(sourceUri: String): RestorePreparation =
        serialized {
            prepared = null
            if (locations.stateFile.exists()) {
                // A committed restore waits for the restart; its staged files must not be touched.
                RestorePreparation.Refused(RestoreRefusal.UNREADABLE)
            } else {
                locations.stagingDir.deleteRecursively()
                locations.stagingDir.mkdirs()
                val result = guarded("prepare") { stage(sourceUri) } ?: refused(RestoreRefusal.UNREADABLE)
                deleteStagingWork()
                if (result is RestorePreparation.Ready) {
                    prepared = result.summary
                } else {
                    locations.stagingDir.deleteRecursively()
                }
                result
            }
        }

    override suspend fun commitRestore(): Boolean =
        serialized {
            val staged = locations.stagedDatabase
            val version = SqliteHeader.userVersion(staged)
            if (prepared == null || version == null || !locations.stagedSettings.isFile) {
                false
            } else {
                prepared = null
                guarded("commit") {
                    RestoreInstaller
                        .Journal(
                            phase = RestoreInstaller.Phase.READY,
                            databaseLength = staged.length(),
                            settingsLength = locations.stagedSettings.length(),
                            schemaVersion = version,
                        ).write(locations.stateFile)
                    true
                } ?: false
            }
        }

    override suspend fun discardPreparedRestore() {
        serialized {
            prepared = null
            if (!locations.stateFile.exists()) locations.stagingDir.deleteRecursively()
        }
    }

    override suspend fun takeFailedRestore(): Boolean = serialized { locations.failureFile.delete() }

    private suspend fun <T> serialized(block: suspend () -> T): T =
        withContext(ioDispatcher) { mutex.withLock { block() } }

    private suspend fun writeBackupTo(openOutput: () -> OutputStream): Boolean {
        val scratch = locations.scratchDir
        scratch.deleteRecursively()
        scratch.mkdirs()
        return try {
            guarded("backup") {
                val databaseCopy = File(scratch, BackupLocations.DATABASE_NAME)
                snapshotDatabase(database, databaseCopy)
                val settingsCopy = File(scratch, BackupLocations.SETTINGS_NAME)
                writeSettingsFile(settingsCopy, settings.data.first())
                val manifest =
                    BackupManifest(
                        format = BackupRules.FORMAT,
                        formatVersion = BackupRules.FORMAT_VERSION,
                        schemaVersion = checkNotNull(SqliteHeader.userVersion(databaseCopy)),
                        appVersion = appVersion,
                        createdAt = clock.instant(),
                    )
                openOutput().use { BackupArchive.write(it, manifest, databaseCopy, settingsCopy) }
                true
            } ?: false
        } finally {
            scratch.deleteRecursively()
        }
    }

    /** Copies the restore source in and checks it; returns why it is refused, or the summary if it passed. */
    @Suppress("ReturnCount") // Each check refuses on its own line; nesting them would hide the order.
    private suspend fun stage(sourceUri: String): RestorePreparation {
        val incoming = File(locations.stagingDir, INCOMING_NAME)
        try {
            documents.openInput(sourceUri).use { input ->
                FileOutputStream(incoming).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
        } catch (failure: IOException) {
            Log.w(TAG, "Could not copy the restore source", failure)
            return refused(if (failure.isOutOfSpace()) RestoreRefusal.NOT_ENOUGH_SPACE else RestoreRefusal.UNREADABLE)
        }
        if (!BackupArchive.looksLikeZip(incoming)) return refused(RestoreRefusal.NOT_A_BACKUP)
        val zip =
            try {
                ZipFile(incoming)
            } catch (_: IOException) {
                return refused(RestoreRefusal.DAMAGED)
            }
        return zip.use { stageArchive(it) }
    }

    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    private suspend fun stageArchive(zip: ZipFile): RestorePreparation {
        val properties =
            try {
                BackupArchive.readManifestProperties(zip)
            } catch (_: IOException) {
                return refused(RestoreRefusal.DAMAGED)
            } catch (_: IllegalArgumentException) {
                return refused(RestoreRefusal.DAMAGED)
            } ?: return refused(RestoreRefusal.NOT_A_BACKUP)
        val manifest =
            BackupArchive.decodeManifest(properties)
                ?: return refused(
                    if (properties.getProperty("format") == BackupRules.FORMAT) {
                        RestoreRefusal.DAMAGED
                    } else {
                        RestoreRefusal.NOT_A_BACKUP
                    },
                )
        val appSchemaVersion = SetsmithDatabase.VERSION
        BackupRules.check(manifest, appSchemaVersion)?.let { return refused(it) }

        val databaseEntry = zip.getEntry(BackupArchive.DATABASE_ENTRY) ?: return refused(RestoreRefusal.DAMAGED)
        val settingsEntry = zip.getEntry(BackupArchive.SETTINGS_ENTRY) ?: return refused(RestoreRefusal.DAMAGED)
        if (databaseEntry.size < 0 || settingsEntry.size < 0) return refused(RestoreRefusal.DAMAGED)
        // The extracted database, its migrated copy and the settings, with room to spare.
        val needed = databaseEntry.size * 2 + settingsEntry.size + SPACE_MARGIN_BYTES
        if (locations.stagingDir.usableSpace < needed) return refused(RestoreRefusal.NOT_ENOUGH_SPACE)

        val extracted = File(locations.stagingDir, EXTRACTED_NAME)
        try {
            BackupArchive.extract(zip, databaseEntry, extracted)
            BackupArchive.extract(zip, settingsEntry, locations.stagedSettings)
        } catch (failure: IOException) {
            // The source is a local copy now, so a read error means the archive itself is broken.
            return refused(if (failure.isOutOfSpace()) RestoreRefusal.NOT_ENOUGH_SPACE else RestoreRefusal.DAMAGED)
        }

        val databaseVersion = SqliteHeader.userVersion(extracted) ?: return refused(RestoreRefusal.DAMAGED)
        BackupRules.checkDatabase(manifest, databaseVersion, appSchemaVersion)?.let { return refused(it) }
        if (!isIntactRoomDatabase(extracted)) return refused(RestoreRefusal.DAMAGED)
        if (!migrateInto(extracted, locations.stagedDatabase)) return refused(RestoreRefusal.DAMAGED)
        if (SqliteHeader.userVersion(locations.stagedDatabase) != appSchemaVersion) {
            return refused(RestoreRefusal.DAMAGED)
        }
        syncFile(locations.stagedDatabase)

        try {
            readSettingsFile(locations.stagedSettings)
        } catch (failure: IOException) {
            Log.w(TAG, "Backup settings are unreadable", failure)
            return refused(RestoreRefusal.DAMAGED)
        }

        return RestorePreparation.Ready(
            BackupSummary(
                createdAt = manifest.createdAt,
                appVersion = manifest.appVersion,
                schemaVersion = manifest.schemaVersion,
                needsMigration = BackupRules.needsMigration(manifest.schemaVersion, appSchemaVersion),
            ),
        )
    }

    /** True if [file] passes SQLite's full integrity check and was written by Room. */
    private fun isIntactRoomDatabase(file: File): Boolean =
        guarded("integrity check") {
            driver.open(file.absolutePath).use { connection ->
                val intact =
                    connection.prepare("PRAGMA integrity_check").use { statement ->
                        statement.step() && statement.getText(0) == "ok" && !statement.step()
                    }
                val writtenByRoom =
                    connection.prepare(ROOM_MASTER_TABLE_QUERY).use { statement ->
                        statement.step() && statement.getLong(0) == 1L
                    }
                intact && writtenByRoom
            }
        } ?: false

    /**
     * Opens [source] with Room, which runs the registered migrations up to the app's version and validates
     * the schema, then writes a compact copy to [target]. False if Room refuses the database.
     */
    private suspend fun migrateInto(
        source: File,
        target: File,
    ): Boolean {
        val staged = openDatabase(source)
        return try {
            guarded("migrate") {
                snapshotDatabase(staged, target)
                true
            } ?: false
        } finally {
            staged.close()
        }
    }

    private suspend fun snapshotDatabase(
        from: SetsmithDatabase,
        target: File,
    ) {
        target.delete()
        from.useWriterConnection { connection ->
            connection.usePrepared("VACUUM INTO ?") { statement ->
                statement.bindText(1, target.absolutePath)
                statement.step()
            }
        }
    }

    /** Writes [preferences] to [file] in DataStore's format, through a short-lived DataStore of its own. */
    private suspend fun writeSettingsFile(
        file: File,
        preferences: Preferences,
    ) {
        withTemporaryStore(file) { store -> store.updateData { preferences } }
        // DataStore writes nothing for empty settings; an empty file reads back as empty settings.
        if (!file.exists()) file.createNewFile()
    }

    /** Reads the settings in [file]; throws an [IOException] (DataStore's CorruptionException) if it is damaged. */
    private suspend fun readSettingsFile(file: File): Preferences = withTemporaryStore(file) { it.data.first() }

    private suspend fun <T> withTemporaryStore(
        file: File,
        block: suspend (DataStore<Preferences>) -> T,
    ): T {
        val job = Job()
        try {
            val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(ioDispatcher + job)) { file }
            return block(store)
        } finally {
            // DataStore allows one instance per file; the next one may only start after this one has stopped.
            job.cancelAndJoin()
        }
    }

    private fun deleteStagingWork() {
        File(locations.stagingDir, INCOMING_NAME).delete()
        for (suffix in listOf("", "-wal", "-shm", "-journal")) {
            File(locations.stagingDir, EXTRACTED_NAME + suffix).delete()
        }
    }

    private fun refused(reason: RestoreRefusal) = RestorePreparation.Refused(reason)

    private fun IOException.isOutOfSpace(): Boolean =
        generateSequence<Throwable>(this) { it.cause }
            .any { it.message?.contains("ENOSPC") == true || it.message?.contains("No space left") == true }

    /**
     * Runs [block] and returns null instead of throwing: a backup or restore that fails for any reason
     * reports the failure and leaves the data as it was, it never crashes the app. Cancellation still
     * cancels.
     */
    @Suppress("TooGenericExceptionCaught")
    private inline fun <T> guarded(
        step: String,
        block: () -> T,
    ): T? =
        try {
            block()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.w(TAG, "Backup step '$step' failed", failure)
            null
        }

    private companion object {
        const val TAG = "Backup"
        const val INCOMING_NAME = "incoming.setsmith"
        const val EXTRACTED_NAME = "extracted.db"
        const val SPACE_MARGIN_BYTES = 8L * 1024 * 1024
        const val ROOM_MASTER_TABLE_QUERY =
            "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'room_master_table'"
    }
}
