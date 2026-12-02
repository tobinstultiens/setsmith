package io.github.tobinstultiens.setsmith.core.domain.backup

import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * The rules of automatic backup (DAT-02): when a backup is due, what it is called, which files may be deleted,
 * and what the user is told.
 *
 * The backup folder belongs to the user and may hold anything: manual backups, other apps' files, copies.
 * A file is only ever deleted when all of these hold:
 *
 * - its name has the automatic backup pattern ([isAutomaticBackupName]), which manual backups
 *   (`setsmith_backup_...`, see [BackupFileName]) never have;
 * - this app recorded writing it into this folder and verified it ([WrittenBackup]), and the folder still lists
 *   a document with the same id and the same name;
 * - at least [KEEP] newer recorded backups are in the folder. "Newer" is the order of writing, never the time in
 *   the name, so a clock that jumped back cannot make a new backup look old.
 *
 * Old backups are only pruned after a new one was written and verified; a failed run deletes nothing.
 */
object AutomaticBackupRules {
    /** How many automatic backups are kept. */
    const val KEEP = 5

    /** How long after the last change to the workout data the backup runs. Every change starts the wait again. */
    val DELAY_AFTER_CHANGE: Duration = Duration.ofHours(1)

    /** Every automatic backup's name starts with this; manual backups start with [BackupFileName.BASE]. */
    const val PREFIX = "setsmith_autobackup_"

    /** The highest counter added to a name that is taken already. */
    const val MAX_COUNTER = 999

    private val timestamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")
    private val pattern =
        Regex("""^setsmith_autobackup_\d{4}-\d{2}-\d{2}_\d{6}(_[1-9]\d{0,2})?\.${BackupFileName.EXTENSION}$""")

    /** When a backup is due after the workout data last changed at [changedAt]. */
    fun dueAt(changedAt: Instant): Instant = changedAt + DELAY_AFTER_CHANGE

    /** True if [name] has the pattern of an automatic backup, for example `setsmith_autobackup_2026-12-02_194503.setsmith`. */
    fun isAutomaticBackupName(name: String): Boolean = pattern.matches(name)

    /**
     * The name of a new automatic backup made at [time], different from every name in [taken]: the time to the
     * second, with `_2`, `_3`, ... added if that name is taken already (two backups in one second, or a clock
     * that was set back). Always has the automatic backup pattern.
     */
    fun fileName(
        time: LocalDateTime,
        taken: Set<String>,
    ): String {
        val base = "$PREFIX${timestamp.format(time)}"
        val plain = "$base.${BackupFileName.EXTENSION}"
        if (plain !in taken) return plain
        return (2..MAX_COUNTER)
            .asSequence()
            .map { "${base}_$it.${BackupFileName.EXTENSION}" }
            .firstOrNull { it !in taken }
            // A thousand backups in one second does not happen; the storage app then picks a name itself.
            ?: plain
    }

    /**
     * The recorded backups in [folderUri] that may be deleted now, given the documents [present] in the folder:
     * every recorded automatic backup that is still in the folder under its recorded id and name, except the
     * [keep] most recently written ones. Files that are not recorded, renamed, or of another folder are never
     * returned.
     */
    fun backupsToDelete(
        folderUri: String,
        written: List<WrittenBackup>,
        present: List<FolderDocument>,
        keep: Int = KEEP,
    ): List<WrittenBackup> {
        require(keep >= 1) { "At least one backup is always kept" }
        val presentDocuments = present.toSet()
        return written
            .asSequence()
            .filter { it.folderUri == folderUri }
            .filter { isAutomaticBackupName(it.document.name) }
            .filter { it.document in presentDocuments }
            // One entry per document, the latest record of it.
            .groupBy { it.document.id }
            .map { (_, records) -> records.maxBy { it.sequence } }
            .sortedByDescending { it.sequence }
            .drop(keep)
            .toList()
    }

    /**
     * The records that no longer describe a file in the folder: of another folder, or no longer listed under their
     * id and name (the user deleted or renamed the file). They are forgotten, so the file is never deleted later.
     */
    fun staleRecords(
        folderUri: String,
        written: List<WrittenBackup>,
        present: List<FolderDocument>,
    ): List<WrittenBackup> {
        val presentDocuments = present.toSet()
        return written.filter { it.folderUri != folderUri || it.document !in presentDocuments }
    }

    /**
     * True if the document of an interrupted run, [pending], may be deleted: it is in [folderUri], still listed
     * under the id and name it was created with, has the automatic backup pattern, and is not a recorded,
     * verified backup.
     */
    fun mayDeletePending(
        pending: PendingBackup,
        folderUri: String,
        present: List<FolderDocument>,
        written: List<WrittenBackup>,
    ): Boolean =
        pending.folderUri == folderUri &&
            isAutomaticBackupName(pending.document.name) &&
            pending.document in present &&
            written.none { it.folderUri == folderUri && it.document.id == pending.document.id }

    /**
     * What the user is told about automatic backup. [currentProblem] is a problem with the folder found just now,
     * which counts even if the last backup succeeded: a lost permission must not wait for the next workout.
     * [schedule] tells whether a failed backup is still being retried.
     */
    fun health(
        status: AutomaticBackupStatus,
        currentProblem: FolderProblem? = null,
        schedule: AutomaticBackupSchedule = AutomaticBackupSchedule(),
    ): AutomaticBackupHealth {
        val attempt = status.lastAttempt
        val problem = currentProblem ?: attempt?.outcome?.folderProblem
        return when {
            status.folder == null -> {
                AutomaticBackupHealth.NotSetUp
            }

            problem != null -> {
                AutomaticBackupHealth.FolderUnavailable(problem, status.lastSuccessAt)
            }

            // The same folder chosen again: no run since, but its last backup is still the latest one.
            attempt == null -> {
                status.lastSuccessAt?.let(AutomaticBackupHealth::Succeeded) ?: AutomaticBackupHealth.NoBackupYet
            }

            attempt.outcome == AutomaticBackupOutcome.WRITTEN -> {
                AutomaticBackupHealth.Succeeded(attempt.at)
            }

            else -> {
                AutomaticBackupHealth.Failed(
                    at = attempt.at,
                    lastSuccessAt = status.lastSuccessAt,
                    willRetry = schedule.running || schedule.nextRunAt != null,
                )
            }
        }
    }
}
