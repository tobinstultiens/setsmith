package io.github.tobinstultiens.setsmith.core.domain.backup

import java.time.Instant

/**
 * The folder the user chose for automatic backups (DAT-02), picked with the system folder picker.
 *
 * @property uri the folder's tree URI; the app keeps a lasting permission for it.
 * @property name the folder's name as its storage app reports it, shown to the user.
 */
data class BackupFolder(
    val uri: String,
    val name: String,
)

/**
 * A document in the backup folder as the folder lists it.
 *
 * @property id the storage app's id of the document; it names the document within the folder.
 * @property name the file name the user sees.
 */
data class FolderDocument(
    val id: String,
    val name: String,
)

/**
 * An automatic backup this app wrote into [folderUri] and verified as complete.
 *
 * @property sequence the order in which backups were written: a higher number is newer, whatever the clock
 *   said when the file name was made.
 */
data class WrittenBackup(
    val folderUri: String,
    val document: FolderDocument,
    val sequence: Long,
)

/**
 * A document created for an automatic backup whose content is not written and verified yet. If the run stops
 * before it is verified, the next run deletes it: it was created by this app and holds no complete backup.
 */
data class PendingBackup(
    val folderUri: String,
    val document: FolderDocument,
)

/** Why the backup folder cannot be used. The user has to choose it again. */
enum class FolderProblem {
    /** The folder no longer exists, or its storage app no longer offers it. */
    MISSING,

    /** The app's permission to write to the folder was taken away. */
    PERMISSION_LOST,
}

/** How one run of an automatic backup ended. */
enum class AutomaticBackupOutcome {
    /** A new backup was written and verified; old automatic backups beyond the newest five were removed. */
    WRITTEN,

    /** The folder is gone; nothing was written or deleted. */
    FOLDER_MISSING,

    /** The permission for the folder is lost; nothing was written or deleted. */
    PERMISSION_LOST,

    /** The backup could not be written completely; nothing else in the folder was deleted. */
    WRITE_FAILED,
    ;

    /** The folder problem behind this outcome, or null if the folder itself was usable. */
    val folderProblem: FolderProblem?
        get() =
            when (this) {
                FOLDER_MISSING -> FolderProblem.MISSING
                PERMISSION_LOST -> FolderProblem.PERMISSION_LOST
                WRITTEN, WRITE_FAILED -> null
            }

    companion object {
        fun of(problem: FolderProblem): AutomaticBackupOutcome =
            when (problem) {
                FolderProblem.MISSING -> FOLDER_MISSING
                FolderProblem.PERMISSION_LOST -> PERMISSION_LOST
            }
    }
}

/** When an automatic backup ran and how it ended. */
data class AutomaticBackupAttempt(
    val at: Instant,
    val outcome: AutomaticBackupOutcome,
)

/**
 * What is stored about automatic backup.
 *
 * @property folder the chosen folder, or null while automatic backup is off.
 * @property lastAttempt the last run for [folder], or null if none ran yet.
 * @property lastSuccessAt when the last backup into [folder] was written, or null if none was.
 */
data class AutomaticBackupStatus(
    val folder: BackupFolder? = null,
    val lastAttempt: AutomaticBackupAttempt? = null,
    val lastSuccessAt: Instant? = null,
)

/** What the user is told about automatic backup, decided by [AutomaticBackupRules.health]. */
sealed interface AutomaticBackupHealth {
    /** No folder is chosen: automatic backup is off. */
    data object NotSetUp : AutomaticBackupHealth

    /** A folder is chosen and no backup has run into it yet. */
    data object NoBackupYet : AutomaticBackupHealth

    /** The last backup was written at [at]. */
    data class Succeeded(
        val at: Instant,
    ) : AutomaticBackupHealth

    /**
     * The last backup, at [at], could not be written; [lastSuccessAt] is the last one that was. [willRetry] is true
     * while a run is waiting or running; once the retries are used up it is false, and the next try comes only with
     * the next change to the log or "Back up now".
     */
    data class Failed(
        val at: Instant,
        val lastSuccessAt: Instant?,
        val willRetry: Boolean,
    ) : AutomaticBackupHealth

    /** The folder cannot be used for [problem]; no backup is written until the user chooses a folder again. */
    data class FolderUnavailable(
        val problem: FolderProblem,
        val lastSuccessAt: Instant?,
    ) : AutomaticBackupHealth
}

/** Whether an automatic backup is running and when the next one is due. */
data class AutomaticBackupSchedule(
    val running: Boolean = false,
    val nextRunAt: Instant? = null,
)
