package io.github.tobinstultiens.setsmith.core.domain.backup

import java.time.Instant

/** The outcome of checking a file before restoring it. Nothing of the current data is touched by the check. */
sealed interface RestorePreparation {
    /** The file passed every check; it is held ready until it is committed or discarded. */
    data class Ready(
        val summary: BackupSummary,
    ) : RestorePreparation

    /** The file is not restored, for [reason]. */
    data class Refused(
        val reason: RestoreRefusal,
    ) : RestorePreparation
}

/** What the user is told about a backup before confirming the restore. */
data class BackupSummary(
    val createdAt: Instant,
    val appVersion: String,
    val schemaVersion: Int,
    /** True if the backup was made with an older database version and is migrated during restore. */
    val needsMigration: Boolean,
)
