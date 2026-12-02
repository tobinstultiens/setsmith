package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.Properties
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * The backup file: a zip archive with three entries.
 *
 * - `manifest.properties`: [BackupManifest] as Java properties (format, formatVersion, schemaVersion,
 *   appVersion, createdAt in ISO-8601).
 * - `database.db`: the SQLite database file, a consistent snapshot made with `VACUUM INTO`.
 * - `settings.preferences_pb`: the settings DataStore file.
 */
internal object BackupArchive {
    const val MANIFEST_ENTRY = "manifest.properties"
    const val DATABASE_ENTRY = "database.db"
    const val SETTINGS_ENTRY = "settings.preferences_pb"

    private const val FORMAT = "format"
    private const val FORMAT_VERSION = "formatVersion"
    private const val SCHEMA_VERSION = "schemaVersion"
    private const val APP_VERSION = "appVersion"
    private const val CREATED_AT = "createdAt"

    /** A manifest is a few lines; anything bigger is not one. */
    private const val MAX_MANIFEST_BYTES = 64 * 1024
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
    private const val COPY_BUFFER_BYTES = 64 * 1024

    fun write(
        output: OutputStream,
        manifest: BackupManifest,
        database: File,
        settings: File,
    ) {
        val zip = ZipOutputStream(output)
        zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
        encodeManifest(manifest).store(zip, null)
        zip.closeEntry()
        zip.putNextEntry(ZipEntry(DATABASE_ENTRY))
        database.inputStream().use { it.copyTo(zip, COPY_BUFFER_BYTES) }
        zip.closeEntry()
        zip.putNextEntry(ZipEntry(SETTINGS_ENTRY))
        settings.inputStream().use { it.copyTo(zip, COPY_BUFFER_BYTES) }
        zip.closeEntry()
        // Writes the central directory; without it the file is refused as damaged on restore.
        zip.finish()
        zip.flush()
    }

    fun encodeManifest(manifest: BackupManifest): Properties =
        Properties().apply {
            setProperty(FORMAT, manifest.format)
            setProperty(FORMAT_VERSION, manifest.formatVersion.toString())
            setProperty(SCHEMA_VERSION, manifest.schemaVersion.toString())
            setProperty(APP_VERSION, manifest.appVersion)
            setProperty(CREATED_AT, manifest.createdAt.toString())
        }

    /** The manifest in [properties], or null if a field is missing or malformed. */
    fun decodeManifest(properties: Properties): BackupManifest? {
        val format = properties.getProperty(FORMAT) ?: return null
        return try {
            BackupManifest(
                format = format,
                formatVersion = properties.getProperty(FORMAT_VERSION)?.toIntOrNull() ?: return null,
                schemaVersion = properties.getProperty(SCHEMA_VERSION)?.toIntOrNull() ?: return null,
                appVersion = properties.getProperty(APP_VERSION) ?: return null,
                createdAt = Instant.parse(properties.getProperty(CREATED_AT) ?: return null),
            )
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** True if [file] starts like a zip archive. Anything else is certainly not a backup. */
    fun looksLikeZip(file: File): Boolean {
        if (file.length() < ZIP_MAGIC.size) return false
        val start = ByteArray(ZIP_MAGIC.size)
        file.inputStream().use { input -> if (input.read(start) != start.size) return false }
        return start.contentEquals(ZIP_MAGIC)
    }

    /** The manifest entry's properties, or null if the archive has none or it is too big to be one. */
    fun readManifestProperties(zip: ZipFile): Properties? {
        val entry = zip.getEntry(MANIFEST_ENTRY) ?: return null
        val bytes = zip.getInputStream(entry).use { it.readAtMost(MAX_MANIFEST_BYTES) } ?: return null
        return Properties().apply { load(bytes.inputStream()) }
    }

    /**
     * Writes [entry] to [target], checking the length and CRC recorded in the archive. Throws
     * [DamagedArchiveException] if the content does not match; an [IOException] if it cannot be written.
     */
    fun extract(
        zip: ZipFile,
        entry: ZipEntry,
        target: File,
    ) {
        val expectedSize = entry.size
        val expectedCrc = entry.crc
        if (expectedSize < 0 || expectedCrc < 0) throw DamagedArchiveException("${entry.name} has no size or CRC")
        val crc = CRC32()
        var written = 0L
        target.outputStream().use { output ->
            zip.getInputStream(entry).use { input ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    written += read
                    // Stop at once if the entry inflates beyond its recorded size (a damaged or hostile file).
                    if (written > expectedSize) throw DamagedArchiveException("${entry.name} is longer than recorded")
                    crc.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                }
            }
            output.fd.sync()
        }
        if (written != expectedSize || crc.value != expectedCrc) {
            throw DamagedArchiveException("${entry.name} does not match its recorded size or CRC")
        }
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(minOf(limit, COPY_BUFFER_BYTES))
        while (true) {
            val read = read(buffer)
            if (read < 0) return output.toByteArray()
            if (output.size() + read > limit) return null
            output.write(buffer, 0, read)
        }
    }
}

/** The archive is a Setsmith backup but its content does not match what it records about itself. */
internal class DamagedArchiveException(
    message: String,
) : IOException(message)
