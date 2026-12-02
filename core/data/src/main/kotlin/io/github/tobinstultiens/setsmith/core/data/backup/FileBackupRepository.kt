package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.repository.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Backup and restore with files. [BackupArchive] describes the file, [RestoreStager] how a file is checked
 * before anything is replaced, and [RestoreInstaller] how a committed restore replaces the live data at the
 * next start of the app.
 *
 * A backup holds a `VACUUM INTO` snapshot of the open database ([snapshotDatabase]) and the settings as the
 * live DataStore reports them, written in DataStore's own format.
 *
 * All functions run one at a time (a mutex) on [ioDispatcher], so a backup never overlaps a restore check
 * or a commit.
 */
internal class FileBackupRepository(
    private val database: SetsmithDatabase,
    private val settings: DataStore<Preferences>,
    private val locations: BackupLocations,
    private val documents: BackupDocuments,
    private val stager: RestoreStager,
    private val manifests: ManifestFactory,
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
            // Only the name counts: a path in it cannot place the file elsewhere.
            val file = File(directory, File(fileName).name)
            val uri =
                if (writeBackupTo {
                        FileOutputStream(
                            file,
                        )
                    }
                ) {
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
                RestorePreparation.Refused(RestoreRefusal.RESTORE_PENDING)
            } else {
                locations.stagingDir.deleteRecursively()
                locations.stagingDir.mkdirs()
                val result =
                    guarded("prepare") { stager.stage(sourceUri) }
                        ?: RestorePreparation.Refused(RestoreRefusal.UNREADABLE)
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
            val ready = prepared != null && version != null && locations.stagedSettings.isFile
            prepared = null
            ready &&
                guarded("commit") {
                    RestoreInstaller
                        .Journal(
                            phase = RestoreInstaller.Phase.READY,
                            databaseLength = staged.length(),
                            settingsLength = locations.stagedSettings.length(),
                            schemaVersion = checkNotNull(version),
                        ).write(locations.stateFile)
                } != null
        }

    override suspend fun discardPreparedRestore() {
        serialized {
            prepared = null
            if (!locations.stateFile.exists()) locations.stagingDir.deleteRecursively()
        }
    }

    override suspend fun takeFailedRestore(): Boolean = serialized { locations.failureFile.delete() }

    /**
     * Writes a complete backup to a private file, checks that it reads back complete, and hands it to [deliver]
     * (automatic backup copies it to the user's folder). All of it runs under the same lock as every other backup
     * and restore step, so it never overlaps a manual backup, a restore check or a commit. The file is deleted
     * afterwards. Returns false, without calling [deliver], if the backup could not be written or checked.
     */
    suspend fun withCheckedBackupFile(deliver: suspend (File) -> Boolean): Boolean =
        serialized {
            val file = locations.automaticFile
            try {
                locations.automaticDir.deleteRecursively()
                locations.automaticDir.mkdirs()
                val checked =
                    writeBackupTo { FileOutputStream(file) } &&
                        guarded("check automatic backup") {
                            syncFile(file)
                            BackupCompleteness.isComplete(file, SetsmithDatabase.VERSION)
                        } == true
                checked && deliver(file)
            } finally {
                locations.automaticDir.deleteRecursively()
            }
        }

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
                writeSettingsFile(settingsCopy, settings.data.first(), ioDispatcher)
                val manifest = manifests.create(schemaVersion = checkNotNull(SqliteHeader.userVersion(databaseCopy)))
                openOutput().use { BackupArchive.write(it, manifest, databaseCopy, settingsCopy) }
            } != null
        } finally {
            scratch.deleteRecursively()
        }
    }
}
