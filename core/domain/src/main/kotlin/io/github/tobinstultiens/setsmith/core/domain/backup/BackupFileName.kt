package io.github.tobinstultiens.setsmith.core.domain.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The name a new backup file is given: `setsmith_backup.setsmith`, optionally with the time it was made. */
object BackupFileName {
    const val BASE = "setsmith_backup"
    const val EXTENSION = "setsmith"

    /** The name without a timestamp. */
    const val PLAIN = "$BASE.$EXTENSION"

    private val timestamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

    /** For example `setsmith_backup_2026-12-02_1530.setsmith`; sorts by time and is safe on every file system. */
    fun at(time: LocalDateTime): String = "${BASE}_${timestamp.format(time)}.$EXTENSION"
}
