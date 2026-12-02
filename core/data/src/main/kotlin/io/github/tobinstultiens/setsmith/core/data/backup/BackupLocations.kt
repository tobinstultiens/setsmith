package io.github.tobinstultiens.setsmith.core.data.backup

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.settings.SETTINGS_STORE_NAME
import java.io.File

/**
 * Every file backup and restore reads or writes. All of them are in the app's private storage on one
 * file system, so a rename between them is atomic.
 *
 * - The live data: the database file with its side files, and the settings file.
 * - `restore/staging`: a backup copied in and checked by `prepareRestore`, ready to be installed.
 * - `restore/previous`: the live data moved aside while a restore is installed, until the new data is
 *   confirmed in place.
 * - `restore/state`: the install journal; it exists from the commit until the install has finished.
 * - `automatic`: an automatic backup (DAT-02) while it is written and checked, before it is copied to the
 *   user's folder.
 *
 * Everything but the live data is under `no_backup`, which Android's own backup never copies.
 */
internal class BackupLocations(
    val databaseFile: File,
    val settingsFile: File,
    private val workDir: File,
    val shareDir: File,
) {
    /** The live files a restore replaces, by the name they get in the `previous` directory. */
    val liveFiles: Map<String, File> =
        linkedMapOf(
            DATABASE_NAME to databaseFile,
            "$DATABASE_NAME-wal" to File(databaseFile.path + "-wal"),
            "$DATABASE_NAME-shm" to File(databaseFile.path + "-shm"),
            "$DATABASE_NAME-journal" to File(databaseFile.path + "-journal"),
            SETTINGS_NAME to settingsFile,
        )

    val restoreDir = File(workDir, "restore")
    val stagingDir = File(restoreDir, "staging")
    val previousDir = File(restoreDir, "previous")
    val stateFile = File(restoreDir, "state")
    val failureFile = File(restoreDir, "failed")

    /** The checked, migrated database and the checked settings, as they will be installed. */
    val stagedDatabase = File(stagingDir, DATABASE_NAME)
    val stagedSettings = File(stagingDir, SETTINGS_NAME)

    /** Temporary files while a backup is written. */
    val scratchDir = File(workDir, "scratch")

    /** An automatic backup between being written and being copied to the backup folder. */
    val automaticDir = File(workDir, "automatic")
    val automaticFile = File(automaticDir, "outgoing.setsmith")

    companion object {
        const val DATABASE_NAME = "database.db"
        const val SETTINGS_NAME = "settings.preferences_pb"

        fun of(context: Context): BackupLocations =
            BackupLocations(
                databaseFile = context.getDatabasePath(SetsmithDatabase.FILE_NAME),
                settingsFile = context.preferencesDataStoreFile(SETTINGS_STORE_NAME),
                workDir = File(context.noBackupFilesDir, "backup"),
                shareDir = File(context.cacheDir, SHARE_DIR_NAME),
            )

        /** Also named in `res/xml/backup_share_paths.xml`. */
        const val SHARE_DIR_NAME = "shared_backups"
    }
}
