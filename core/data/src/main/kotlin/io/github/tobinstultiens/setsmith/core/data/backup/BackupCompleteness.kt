package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Checks a backup file this app just wrote, before automatic backup (DAT-02) counts it as written. */
internal object BackupCompleteness {
    /**
     * True if [file] is a complete backup as this app writes it ([BackupArchive]): a zip archive whose manifest is
     * acceptable for a database at [appSchemaVersion], with the database and settings entries, each reading back with
     * the length and CRC the archive records. Throws an [IOException] if the file cannot be read.
     */
    fun isComplete(
        file: File,
        appSchemaVersion: Int,
    ): Boolean {
        if (!BackupArchive.looksLikeZip(file)) return false
        return ZipFile(file).use { zip ->
            val manifest = BackupArchive.readManifestProperties(zip)?.let(BackupArchive::decodeManifest)
            val entries =
                listOfNotNull(zip.getEntry(BackupArchive.DATABASE_ENTRY), zip.getEntry(BackupArchive.SETTINGS_ENTRY))
            manifest != null &&
                BackupRules.check(manifest, appSchemaVersion) == null &&
                entries.size == 2 &&
                entries.all { entry -> readsBackIntact(zip, entry) }
        }
    }

    private fun readsBackIntact(
        zip: ZipFile,
        entry: ZipEntry,
    ): Boolean {
        if (entry.size < 0 || entry.crc < 0) return false
        val crc = CRC32()
        val length =
            try {
                zip.getInputStream(entry).use { input ->
                    BackupArchive.copyAtMost(input, DiscardingOutputStream, entry.size, crc)
                }
            } catch (_: DamagedArchiveException) {
                -1L
            }
        return length == entry.size && crc.value == entry.crc
    }

    private object DiscardingOutputStream : OutputStream() {
        override fun write(b: Int) = Unit

        override fun write(
            b: ByteArray,
            off: Int,
            len: Int,
        ) = Unit
    }
}
