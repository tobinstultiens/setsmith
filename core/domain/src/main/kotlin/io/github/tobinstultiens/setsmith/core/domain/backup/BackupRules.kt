package io.github.tobinstultiens.setsmith.core.domain.backup

/**
 * What makes a backup file acceptable for restore. The data layer reads the file; these rules decide.
 *
 * A file is restored only when it identifies itself as a Setsmith backup, uses a layout this version
 * understands, and holds a database whose schema version is between the first version and the app's
 * own. An older schema is migrated by the app's registered migrations; a newer one is refused, since
 * the app cannot know what the newer tables mean and has no destructive fallback.
 */
object BackupRules {
    /** The value of [BackupManifest.format] in every Setsmith backup. */
    const val FORMAT = "setsmith-backup"

    /** The file layout this version writes and the newest one it reads. */
    const val FORMAT_VERSION = 1

    /** The first database schema version; nothing older ever existed. */
    const val FIRST_SCHEMA_VERSION = 1

    /** Null if a file with [manifest] may be restored into an app at [appSchemaVersion], otherwise why not. */
    fun check(
        manifest: BackupManifest,
        appSchemaVersion: Int,
    ): RestoreRefusal? =
        when {
            manifest.format != FORMAT -> RestoreRefusal.NOT_A_BACKUP
            manifest.formatVersion > FORMAT_VERSION -> RestoreRefusal.NEWER_FORMAT
            manifest.formatVersion < 1 -> RestoreRefusal.DAMAGED
            manifest.schemaVersion > appSchemaVersion -> RestoreRefusal.NEWER_SCHEMA
            manifest.schemaVersion < FIRST_SCHEMA_VERSION -> RestoreRefusal.DAMAGED
            manifest.appVersion.isBlank() -> RestoreRefusal.DAMAGED
            else -> null
        }

    /**
     * Null if the database inside the file reports the schema version its manifest promised, otherwise
     * why it is refused. A database newer than the app is refused as such even if the manifest disagrees.
     */
    fun checkDatabase(
        manifest: BackupManifest,
        databaseSchemaVersion: Int,
        appSchemaVersion: Int,
    ): RestoreRefusal? =
        when {
            databaseSchemaVersion > appSchemaVersion -> RestoreRefusal.NEWER_SCHEMA
            databaseSchemaVersion != manifest.schemaVersion -> RestoreRefusal.DAMAGED
            else -> null
        }

    /** True if restoring a backup at [schemaVersion] runs the app's migrations. */
    fun needsMigration(
        schemaVersion: Int,
        appSchemaVersion: Int,
    ): Boolean = schemaVersion < appSchemaVersion
}
