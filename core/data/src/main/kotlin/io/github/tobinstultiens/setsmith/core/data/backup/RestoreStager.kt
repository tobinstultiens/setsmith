package io.github.tobinstultiens.setsmith.core.data.backup

import android.annotation.SuppressLint
import androidx.sqlite.SQLiteDriver
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.rebuildAndStampMarks
import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import kotlinx.coroutines.CoroutineDispatcher
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipFile

/**
 * Copies a backup file into `restore/staging` and checks all of it, in this order, stopping at the first
 * failure:
 *
 * 1. Copy the picked document to a private file (an interrupted copy or a full disk stops here).
 * 2. It must be a zip archive with a manifest of the Setsmith format; [BackupRules] decide on its versions.
 * 3. The database and settings entries must exist; there must be room to extract and migrate them.
 * 4. Each entry is extracted with its recorded length and CRC verified.
 * 5. The database header must report the manifest's schema version, pass `PRAGMA integrity_check`, and
 *    contain Room's master table.
 * 6. Room opens it, which runs the registered migrations (there is no destructive fallback) and validates
 *    the resulting schema; a compact copy at the app's version becomes the staged database.
 * 7. The settings must be readable by DataStore.
 *
 * Nothing outside the staging directory is written. The caller deletes the staging directory on a refusal.
 */
internal class RestoreStager(
    private val locations: BackupLocations,
    private val documents: BackupDocuments,
    private val driver: SQLiteDriver,
    private val openDatabase: (File) -> SetsmithDatabase,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val incoming get() = File(locations.stagingDir, INCOMING_NAME)
    private val extracted get() = File(locations.stagingDir, EXTRACTED_NAME)

    @Suppress("ReturnCount") // One refusal per check, in the documented order.
    suspend fun stage(sourceUri: String): RestorePreparation {
        try {
            documents.openInput(sourceUri).use { input ->
                FileOutputStream(incoming).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
            }
        } catch (failure: IOException) {
            DataLog.warn(BACKUP_LOG_TAG, "Could not copy the restore source", failure)
            return refused(if (failure.isOutOfSpace()) RestoreRefusal.NOT_ENOUGH_SPACE else RestoreRefusal.UNREADABLE)
        }
        if (!BackupArchive.looksLikeZip(incoming)) return refused(RestoreRefusal.NOT_A_BACKUP)
        val zip = guarded("open archive") { ZipFile(incoming) } ?: return refused(RestoreRefusal.DAMAGED)
        return try {
            zip.use { stageArchive(it) }
        } finally {
            deleteWorkFiles()
        }
    }

    // usableSpace ignores cache the system could clear: it can only refuse too early, never let a restore
    // start that runs out of space.
    @SuppressLint("UsableSpace")
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // One refusal per check, in the documented order.
    private suspend fun stageArchive(zip: ZipFile): RestorePreparation {
        if (zip.getEntry(BackupArchive.MANIFEST_ENTRY) == null) return refused(RestoreRefusal.NOT_A_BACKUP)
        val properties =
            guarded("read manifest") { BackupArchive.readManifestProperties(zip) }
                ?: return refused(RestoreRefusal.DAMAGED)
        val manifest =
            BackupArchive.decodeManifest(properties) ?: return refused(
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

        try {
            BackupArchive.extract(zip, databaseEntry, extracted)
            BackupArchive.extract(zip, settingsEntry, locations.stagedSettings)
        } catch (failure: IOException) {
            // The source is a local copy now, so a read error means the archive itself is broken.
            DataLog.warn(BACKUP_LOG_TAG, "Could not extract the backup", failure)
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
        guarded("read settings") { readSettingsFile(locations.stagedSettings, ioDispatcher) }
            ?: return refused(RestoreRefusal.DAMAGED)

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
            // Whatever marks the backup has (none, or another version's rule) are rebuilt before it is installed,
            // so a restored database never shows marks the rule of this app would not give.
            guarded("migrate") {
                staged.rebuildAndStampMarks()
                snapshotDatabase(staged, target)
            } != null
        } finally {
            staged.close()
        }
    }

    private fun deleteWorkFiles() {
        incoming.delete()
        // Room's lock file (.lck) included: the extracted copy was opened by Room to migrate it.
        for (suffix in listOf("", "-wal", "-shm", "-journal", ".lck")) File(extracted.path + suffix).delete()
    }

    private fun refused(reason: RestoreRefusal) = RestorePreparation.Refused(reason)

    private companion object {
        const val INCOMING_NAME = "incoming.setsmith"
        const val EXTRACTED_NAME = "extracted.db"
        const val SPACE_MARGIN_BYTES = 8L * 1024 * 1024
        const val ROOM_MASTER_TABLE_QUERY =
            "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'room_master_table'"
    }
}
