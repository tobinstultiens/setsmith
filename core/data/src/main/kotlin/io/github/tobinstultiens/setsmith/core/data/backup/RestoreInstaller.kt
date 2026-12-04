package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.data.log.DataLog
import java.io.File
import java.util.Properties

/**
 * Puts a committed restore in place. Runs once per process, before the database or the settings are
 * opened (the Hilt providers of both call [installPendingRestore] first), so nothing holds the files open.
 *
 * The install is a journal of atomic renames, recorded in `restore/state`, and resumes where it stopped if
 * the process dies at any point:
 *
 * 1. `READY` (written by the commit): the checked backup waits in `staging`. Every live file is renamed
 *    into `previous`; then the state becomes `SAVED`. Until then the live data is only moved, never changed.
 * 2. `SAVED`: the staged database and settings are renamed into the live places and checked (length,
 *    SQLite header, schema version). Then the state file is deleted: that is the moment the restore counts
 *    as done. Only after it `previous` and `staging` are deleted.
 * 3. If a step throws, the install rolls back: `ROLLBACK_SAVED` deletes the half-installed new files,
 *    `ROLLBACK_READY` renames everything in `previous` back to its live place. The failure is recorded for
 *    the backup screen, and the app opens with the data from before the restore.
 *
 * A missing state file means nothing is pending; leftovers of an unfinished preparation or of a finished
 * install are deleted.
 */
internal class RestoreInstaller(
    private val locations: BackupLocations,
    private val mover: FileMover = FileMover.Atomic,
) {
    enum class Outcome { NOTHING_PENDING, INSTALLED, ROLLED_BACK }

    private var finished = false

    /** Installs a committed restore if there is one; does nothing on every later call in this process. */
    @Synchronized
    fun installPendingRestore(): Outcome {
        if (finished) return Outcome.NOTHING_PENDING
        val outcome = run()
        finished = true
        return outcome
    }

    private fun run(): Outcome {
        val journal = Journal.read(locations.stateFile)
        return when (journal?.phase) {
            null -> {
                deleteLeftovers()
                Outcome.NOTHING_PENDING
            }

            Phase.ROLLBACK_SAVED, Phase.ROLLBACK_READY -> {
                rollBack(journal)
                Outcome.ROLLED_BACK
            }

            Phase.READY, Phase.SAVED -> {
                install(journal)
            }
        }
    }

    private fun install(journal: Journal): Outcome {
        var current = journal
        @Suppress("TooGenericExceptionCaught") // Any failure must end in a rollback, never in mixed data.
        return try {
            if (current.phase == Phase.READY) {
                moveLiveFilesAside()
                current = current.copy(phase = Phase.SAVED)
                current.write(locations.stateFile)
            }
            installStagedFiles(current)
            // The commit point: from here on the restored data is the app's data.
            locations.stateFile.delete()
            deleteLeftovers()
            Outcome.INSTALLED
        } catch (failure: Exception) {
            val rollback =
                current.copy(phase = if (current.phase == Phase.SAVED) Phase.ROLLBACK_SAVED else Phase.ROLLBACK_READY)
            rollback.write(locations.stateFile)
            DataLog.warn(TAG, "Restore could not be installed; the previous data is put back", failure)
            rollBack(rollback)
            Outcome.ROLLED_BACK
        }
    }

    private fun moveLiveFilesAside() {
        locations.previousDir.mkdirs()
        for ((name, live) in locations.liveFiles) {
            if (live.exists()) mover.move(live, File(locations.previousDir, name))
        }
    }

    private fun installStagedFiles(journal: Journal) {
        // Every live file was moved aside in phase 1, so anything found in a live place now is not old data.
        // Side files are removed first so the new database can never be paired with a stray WAL file.
        locations.liveFiles.values
            .filter { it != locations.databaseFile && it != locations.settingsFile }
            .forEach { it.delete() }
        moveIntoPlace(locations.stagedDatabase, locations.databaseFile)
        moveIntoPlace(locations.stagedSettings, locations.settingsFile)

        val database = locations.databaseFile
        check(database.length() == journal.databaseLength) { "Installed database has the wrong length" }
        check(SqliteHeader.userVersion(database) == journal.schemaVersion) { "Installed database is not readable" }
        check(locations.settingsFile.length() == journal.settingsLength) { "Installed settings have the wrong length" }
    }

    /** Renames [staged] to [live] unless an earlier, interrupted run already did. */
    private fun moveIntoPlace(
        staged: File,
        live: File,
    ) {
        if (!staged.exists()) {
            check(live.exists()) { "Staged file ${staged.name} is missing" }
            return
        }
        live.parentFile?.mkdirs()
        if (live.exists()) live.delete()
        mover.move(staged, live)
    }

    /**
     * Undoes an install. In `ROLLBACK_SAVED` every live file is new (the old ones are all in `previous`), so
     * they are deleted; then `ROLLBACK_READY` moves the old files back. Both steps can be repeated safely.
     */
    private fun rollBack(journal: Journal) {
        var current = journal
        if (current.phase == Phase.ROLLBACK_SAVED) {
            locations.liveFiles.values.forEach { it.delete() }
            current = current.copy(phase = Phase.ROLLBACK_READY)
            current.write(locations.stateFile)
        }
        for ((name, live) in locations.liveFiles) {
            val saved = File(locations.previousDir, name)
            if (!saved.exists()) continue
            // Both existing would mean the journal is wrong; keep everything rather than guess.
            check(!live.exists()) { "Cannot roll back $name: both the old and a live copy exist" }
            mover.move(saved, live)
        }
        locations.failureFile.parentFile?.mkdirs()
        locations.failureFile.createNewFile()
        locations.stateFile.delete()
        deleteLeftovers()
    }

    private fun deleteLeftovers() {
        locations.stagingDir.deleteRecursively()
        locations.previousDir.deleteRecursively()
        File(locations.stateFile.path + ".tmp").delete()
    }

    private companion object {
        const val TAG = "RestoreInstaller"
    }

    enum class Phase { READY, SAVED, ROLLBACK_SAVED, ROLLBACK_READY }

    /** The content of `restore/state`: the phase and what the installed files must look like. */
    data class Journal(
        val phase: Phase,
        val databaseLength: Long,
        val settingsLength: Long,
        val schemaVersion: Int,
    ) {
        fun write(file: File) {
            writeAtomically(
                file,
                Properties().apply {
                    setProperty(PHASE, phase.name)
                    setProperty(DATABASE_LENGTH, databaseLength.toString())
                    setProperty(SETTINGS_LENGTH, settingsLength.toString())
                    setProperty(SCHEMA_VERSION, schemaVersion.toString())
                },
            )
        }

        companion object {
            private const val PHASE = "phase"
            private const val DATABASE_LENGTH = "databaseLength"
            private const val SETTINGS_LENGTH = "settingsLength"
            private const val SCHEMA_VERSION = "schemaVersion"

            /**
             * The journal in [file], or null if there is none. The file is only ever replaced by an atomic
             * rename, so an unreadable one means the storage itself is broken: that throws, and the app stops
             * rather than open with data in an unknown state.
             */
            fun read(file: File): Journal? {
                if (!file.exists()) return null
                val properties = readProperties(file)
                return Journal(
                    phase = Phase.valueOf(checkNotNull(properties.getProperty(PHASE))),
                    databaseLength = checkNotNull(properties.getProperty(DATABASE_LENGTH)).toLong(),
                    settingsLength = checkNotNull(properties.getProperty(SETTINGS_LENGTH)).toLong(),
                    schemaVersion = checkNotNull(properties.getProperty(SCHEMA_VERSION)).toInt(),
                )
            }
        }
    }
}
