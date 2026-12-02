package io.github.tobinstultiens.setsmith.core.domain.backup

import java.time.Instant

/**
 * What a backup file says about itself. It is read before anything else in the file and decides,
 * through [BackupRules], whether the file may be restored at all.
 *
 * @property format identifies the file as a Setsmith backup; any other value means a foreign file.
 * @property formatVersion version of the file layout (which entries it has and how they are encoded).
 * @property schemaVersion Room schema version of the database inside the file.
 * @property appVersion version name of the app that wrote the file, shown to the user.
 * @property createdAt when the backup was made.
 */
data class BackupManifest(
    val format: String,
    val formatVersion: Int,
    val schemaVersion: Int,
    val appVersion: String,
    val createdAt: Instant,
)
