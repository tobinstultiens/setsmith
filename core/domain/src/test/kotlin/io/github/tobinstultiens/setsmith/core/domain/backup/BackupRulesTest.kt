package io.github.tobinstultiens.setsmith.core.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class BackupRulesTest {
    private val appSchema = 3
    private val manifest =
        BackupManifest(
            format = BackupRules.FORMAT,
            formatVersion = BackupRules.FORMAT_VERSION,
            schemaVersion = appSchema,
            appVersion = "0.3.0",
            createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        )

    @Test
    fun `a backup of the app's own schema is accepted without migration`() {
        assertNull(BackupRules.check(manifest, appSchema))
        assertFalse(BackupRules.needsMigration(manifest.schemaVersion, appSchema))
    }

    @Test
    fun `every older schema down to the first is accepted and needs migration`() {
        for (version in BackupRules.FIRST_SCHEMA_VERSION until appSchema) {
            assertNull(BackupRules.check(manifest.copy(schemaVersion = version), appSchema))
            assertTrue(BackupRules.needsMigration(version, appSchema))
        }
    }

    @Test
    fun `a newer schema is refused as such`() {
        assertEquals(RestoreRefusal.NEWER_SCHEMA, BackupRules.check(manifest.copy(schemaVersion = 4), appSchema))
    }

    @Test
    fun `a schema below the first version is damaged`() {
        assertEquals(RestoreRefusal.DAMAGED, BackupRules.check(manifest.copy(schemaVersion = 0), appSchema))
    }

    @Test
    fun `another format is not a backup`() {
        assertEquals(RestoreRefusal.NOT_A_BACKUP, BackupRules.check(manifest.copy(format = "fitnotes"), appSchema))
    }

    @Test
    fun `a newer file layout is refused, an impossible one is damaged`() {
        assertEquals(
            RestoreRefusal.NEWER_FORMAT,
            BackupRules.check(manifest.copy(formatVersion = BackupRules.FORMAT_VERSION + 1), appSchema),
        )
        assertEquals(RestoreRefusal.DAMAGED, BackupRules.check(manifest.copy(formatVersion = 0), appSchema))
    }

    @Test
    fun `the not-a-backup check comes before the version checks`() {
        assertEquals(
            RestoreRefusal.NOT_A_BACKUP,
            BackupRules.check(manifest.copy(format = "other", schemaVersion = 99), appSchema),
        )
    }

    @Test
    fun `a missing app version is damaged`() {
        assertEquals(RestoreRefusal.DAMAGED, BackupRules.check(manifest.copy(appVersion = " "), appSchema))
    }

    @Test
    fun `the database must report the schema version of the manifest`() {
        assertNull(BackupRules.checkDatabase(manifest, appSchema, appSchema))
        assertEquals(RestoreRefusal.DAMAGED, BackupRules.checkDatabase(manifest, appSchema - 1, appSchema))
        assertEquals(RestoreRefusal.DAMAGED, BackupRules.checkDatabase(manifest, 0, appSchema))
    }

    @Test
    fun `a database newer than the app is refused as newer even if the manifest says otherwise`() {
        assertEquals(RestoreRefusal.NEWER_SCHEMA, BackupRules.checkDatabase(manifest, appSchema + 1, appSchema))
    }

    @Test
    fun `file names are the plain name or carry the time`() {
        assertEquals("setsmith_backup.setsmith", BackupFileName.PLAIN)
        assertEquals(
            "setsmith_backup_2026-12-02_0905.setsmith",
            BackupFileName.at(LocalDateTime.of(2026, 12, 2, 9, 5, 59)),
        )
    }
}
