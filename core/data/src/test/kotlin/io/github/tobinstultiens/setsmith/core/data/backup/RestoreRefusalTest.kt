package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.backup.RestoreRefusal
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.Properties

/**
 * Files that must not be restored. Each case checks that the refusal names the right reason, that the
 * current data is exactly as before, also after the app starts again, and that nothing is left to commit.
 */
@RunWith(AndroidJUnit4::class)
class RestoreRefusalTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** A valid backup of other data than the current one, taken apart to build broken variants. */
    private lateinit var validManifest: Properties
    private lateinit var validEntries: Map<String, ByteArray>
    private lateinit var validFile: File

    private fun createValidBackup() =
        runBlocking {
            val source = TestApp()
            source.populate()
            validFile = folder.newFile("valid.setsmith")
            check(source.backups.writeBackup(validFile.absolutePath))
            source.stop()
            wipeAppData()
            val (manifest, entries) = readArchive(validFile)
            validManifest = manifest
            validEntries = entries
        }

    private fun assertRefused(
        expected: RestoreRefusal,
        file: File,
        documents: BackupDocuments = FileDocuments(),
    ) = runBlocking {
        val app = TestApp(documents)
        app.database.categoryDao().insert(category("Current data"))
        app.settings.setThemeMode(ThemeMode.LIGHT)
        val before = app.snapshot()

        assertEquals(RestorePreparation.Refused(expected), app.backups.prepareRestore(file.absolutePath))

        assertEquals(before, app.snapshot())
        assertFalse(app.locations.stagingDir.exists())
        assertFalse(app.backups.commitRestore())
        app.stop()

        val restarted = TestApp()
        assertEquals(RestoreInstaller.Outcome.NOTHING_PENDING, restarted.installOutcome)
        assertEquals(before, restarted.snapshot())
        assertNoRestoreFilesLeft(restarted.locations)
        restarted.stop()
        wipeAppData()
    }

    private fun archive(
        manifest: Properties? = validManifest,
        entries: Map<String, ByteArray> = validEntries,
    ): File = folder.newFile().also { writeArchive(it, manifest, entries) }

    // Foreign files

    @Test
    fun `a text file is not a backup`() {
        assertRefused(RestoreRefusal.NOT_A_BACKUP, folder.newFile().apply { writeText("Squat 100 kg x 5\n") })
    }

    @Test
    fun `an empty file is not a backup`() {
        assertRefused(RestoreRefusal.NOT_A_BACKUP, folder.newFile())
    }

    @Test
    fun `a zip archive of something else is not a backup`() {
        createValidBackup()
        assertRefused(
            RestoreRefusal.NOT_A_BACKUP,
            archive(
                manifest = null,
                entries =
                    mapOf("word/document.xml" to ByteArray(10)),
            ),
        )
    }

    @Test
    fun `a bare database file is not a backup`() {
        createValidBackup()
        val database = folder.newFile().apply { writeBytes(validEntries.getValue(BackupArchive.DATABASE_ENTRY)) }
        assertRefused(RestoreRefusal.NOT_A_BACKUP, database)
    }

    @Test
    fun `a zip with another app's manifest is not a backup`() {
        createValidBackup()
        assertRefused(RestoreRefusal.NOT_A_BACKUP, archive(manifest = validManifest.with("format", "fitnotes-backup")))
    }

    // Damaged backups

    @Test
    fun `a truncated backup is damaged`() {
        createValidBackup()
        val bytes = validFile.readBytes()
        assertRefused(RestoreRefusal.DAMAGED, folder.newFile().apply { writeBytes(bytes.copyOf(bytes.size / 2)) })
    }

    @Test
    fun `a backup with a changed byte inside the database entry is damaged`() {
        createValidBackup()
        val bytes = validFile.readBytes()
        // The database is by far the largest entry, so the middle of the file is inside its compressed data.
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 0x5A).toByte()
        assertRefused(RestoreRefusal.DAMAGED, folder.newFile().apply { writeBytes(bytes) })
    }

    @Test
    fun `a backup whose database pages are garbage is damaged`() {
        createValidBackup()
        val database = validEntries.getValue(BackupArchive.DATABASE_ENTRY).copyOf()
        // Keep the 100-byte header (so the schema version still reads) and overwrite every page after the first.
        for (index in PAGE_SIZE until database.size) database[index] = 0x55
        assertRefused(
            RestoreRefusal.DAMAGED,
            archive(
                entries =
                    validEntries + (BackupArchive.DATABASE_ENTRY to database),
            ),
        )
    }

    @Test
    fun `a backup without its settings is damaged`() {
        createValidBackup()
        assertRefused(RestoreRefusal.DAMAGED, archive(entries = validEntries - BackupArchive.SETTINGS_ENTRY))
    }

    @Test
    fun `a backup without its database is damaged`() {
        createValidBackup()
        assertRefused(RestoreRefusal.DAMAGED, archive(entries = validEntries - BackupArchive.DATABASE_ENTRY))
    }

    @Test
    fun `a backup with unreadable settings is damaged`() {
        createValidBackup()
        val garbage = ByteArray(64) { 0xFF.toByte() }
        assertRefused(
            RestoreRefusal.DAMAGED,
            archive(entries = validEntries + (BackupArchive.SETTINGS_ENTRY to garbage)),
        )
    }

    @Test
    fun `a backup with an incomplete manifest is damaged`() {
        createValidBackup()
        val manifest = (validManifest.clone() as Properties).apply { remove("createdAt") }
        assertRefused(RestoreRefusal.DAMAGED, archive(manifest = manifest))
    }

    @Test
    fun `a backup whose manifest and database disagree on the version is damaged`() {
        createValidBackup()
        // The manifest names the current schema; the database inside claims version 0.
        val database = validEntries.getValue(BackupArchive.DATABASE_ENTRY).withUserVersion(0)
        assertRefused(
            RestoreRefusal.DAMAGED,
            archive(
                entries =
                    validEntries + (BackupArchive.DATABASE_ENTRY to database),
            ),
        )
    }

    @Test
    fun `a manifest with an impossible schema version is damaged`() {
        createValidBackup()
        assertRefused(RestoreRefusal.DAMAGED, archive(manifest = validManifest.with("schemaVersion", "0")))
    }

    // Newer versions

    @Test
    fun `a backup from a newer schema is refused`() {
        createValidBackup()
        val newer = (SetsmithDatabase.VERSION + 1).toString()
        assertRefused(RestoreRefusal.NEWER_SCHEMA, archive(manifest = validManifest.with("schemaVersion", newer)))
    }

    @Test
    fun `a database from a newer schema is refused even if the manifest claims the current one`() {
        createValidBackup()
        val database = validEntries.getValue(BackupArchive.DATABASE_ENTRY).withUserVersion(SetsmithDatabase.VERSION + 1)
        assertRefused(
            RestoreRefusal.NEWER_SCHEMA,
            archive(
                entries =
                    validEntries + (BackupArchive.DATABASE_ENTRY to database),
            ),
        )
    }

    @Test
    fun `a backup at the app's schema version is accepted and one a version later is refused`() {
        createValidBackup()
        // The valid backup is at the app's own version (2 since the body tracker), in manifest and file alike.
        assertEquals(SetsmithDatabase.VERSION.toString(), validManifest.getProperty("schemaVersion"))
        val database = validEntries.getValue(BackupArchive.DATABASE_ENTRY)
        assertEquals(SetsmithDatabase.VERSION, database.userVersion())
        runBlocking {
            val app = TestApp()
            val preparation = app.backups.prepareRestore(validFile.absolutePath)
            assertEquals(SetsmithDatabase.VERSION, (preparation as RestorePreparation.Ready).summary.schemaVersion)
            app.backups.discardPreparedRestore()
            app.stop()
        }
        wipeAppData()

        // What the next app version would write: manifest and database both one version later.
        val newer = SetsmithDatabase.VERSION + 1
        assertRefused(
            RestoreRefusal.NEWER_SCHEMA,
            archive(
                manifest = validManifest.with("schemaVersion", newer.toString()),
                entries = validEntries + (BackupArchive.DATABASE_ENTRY to database.withUserVersion(newer)),
            ),
        )
    }

    @Test
    fun `a newer file layout is refused`() {
        createValidBackup()
        val newer = (BackupRules.FORMAT_VERSION + 1).toString()
        assertRefused(RestoreRefusal.NEWER_FORMAT, archive(manifest = validManifest.with("formatVersion", newer)))
    }

    // Interrupted copies

    @Test
    fun `a copy that breaks off halfway is refused as unreadable`() {
        createValidBackup()
        assertRefused(
            RestoreRefusal.UNREADABLE,
            validFile,
            documents = failingAfter(validFile.length() / 2, "Connection reset"),
        )
    }

    @Test
    fun `a full disk while copying is refused as not enough space`() {
        createValidBackup()
        val documents = failingAfter(1_024, "write failed: ENOSPC (No space left on device)")
        assertRefused(RestoreRefusal.NOT_ENOUGH_SPACE, validFile, documents = documents)
    }

    @Test
    fun `a file the app may no longer read is refused as unreadable`() {
        createValidBackup()
        val revoked =
            object : FileDocuments() {
                override fun openInput(uri: String): InputStream = throw SecurityException("Permission revoked")
            }
        assertRefused(RestoreRefusal.UNREADABLE, validFile, documents = revoked)
    }

    private fun failingAfter(
        bytes: Long,
        message: String,
    ) = object : FileDocuments() {
        override fun openInput(uri: String): InputStream {
            val delegate = super.openInput(uri)
            return object : InputStream() {
                private var read = 0L

                override fun read(): Int {
                    if (read++ >= bytes) throw IOException(message)
                    return delegate.read()
                }

                override fun close() = delegate.close()
            }
        }
    }

    /** A copy with the SQLite header's user_version (big-endian at offset 60) set to [version]. */
    private fun ByteArray.withUserVersion(version: Int): ByteArray =
        copyOf().also { bytes ->
            for (index in 0 until 4) bytes[USER_VERSION_OFFSET + index] = (version shr (8 * (3 - index))).toByte()
        }

    private fun ByteArray.userVersion(): Int =
        (0 until 4).fold(0) { value, index -> (value shl 8) or (this[USER_VERSION_OFFSET + index].toInt() and 0xFF) }

    private companion object {
        const val PAGE_SIZE = 4096
        const val USER_VERSION_OFFSET = 60
    }
}
