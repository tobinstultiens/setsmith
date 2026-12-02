package io.github.tobinstultiens.setsmith.core.data.backup

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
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
    fun decodeManifest(properties: Properties): BackupManifest? =
        try {
            BackupManifest(
                format = properties.required(FORMAT),
                formatVersion = properties.required(FORMAT_VERSION).toInt(),
                schemaVersion = properties.required(SCHEMA_VERSION).toInt(),
                appVersion = properties.required(APP_VERSION),
                createdAt = Instant.parse(properties.required(CREATED_AT)),
            )
        } catch (_: IllegalArgumentException) {
            // A missing field, or a number that is not one (NumberFormatException).
            null
        } catch (_: DateTimeParseException) {
            null
        }

    private fun Properties.required(key: String): String = requireNotNull(getProperty(key)) { "$key is missing" }

    /** True if [file] starts like a zip archive. Anything else is certainly not a backup. */
    fun looksLikeZip(file: File): Boolean =
        file.length() >= ZIP_MAGIC.size &&
            file.inputStream().use { input ->
                val start = ByteArray(ZIP_MAGIC.size)
                input.read(start) == start.size && start.contentEquals(ZIP_MAGIC)
            }

    /** The manifest entry's properties, or null if the archive has none or it is too big to be one. */
    fun readManifestProperties(zip: ZipFile): Properties? =
        zip
            .getEntry(MANIFEST_ENTRY)
            ?.let { entry -> zip.getInputStream(entry).use { it.readAtMost(MAX_MANIFEST_BYTES) } }
            ?.let { bytes -> Properties().apply { load(bytes.inputStream()) } }

    /**
     * Writes [entry] to [target], checking the length and CRC recorded in the archive. Throws
     * [DamagedArchiveException] if the content does not match; an [IOException] if it cannot be written.
     */
    fun extract(
        zip: ZipFile,
        entry: ZipEntry,
        target: File,
    ) {
        if (entry.size < 0 || entry.crc < 0) throw DamagedArchiveException("${entry.name} has no size or CRC")
        val crc = CRC32()
        val written =
            target.outputStream().use { output ->
                val length = zip.getInputStream(entry).use { input -> copyAtMost(input, output, entry.size, crc) }
                output.fd.sync()
                length
            }
        if (written != entry.size || crc.value != entry.crc) {
            throw DamagedArchiveException("${entry.name} does not match its recorded size or CRC")
        }
    }

    /**
     * Copies [input] to [output] while updating [crc], and returns the length. Stops at once with a
     * [DamagedArchiveException] if the input is longer than [limit]: a damaged or hostile entry that inflates
     * beyond its recorded size never fills the storage.
     */
    private fun copyAtMost(
        input: InputStream,
        output: OutputStream,
        limit: Long,
        crc: CRC32,
    ): Long {
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        var total = 0L
        var read = input.read(buffer)
        while (read >= 0) {
            total += read
            if (total > limit) throw DamagedArchiveException("Entry is longer than recorded")
            crc.update(buffer, 0, read)
            output.write(buffer, 0, read)
            read = input.read(buffer)
        }
        return total
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(minOf(limit, COPY_BUFFER_BYTES))
        var read = read(buffer)
        while (read >= 0 && output.size() + read <= limit) {
            output.write(buffer, 0, read)
            read = read(buffer)
        }
        return if (read < 0) output.toByteArray() else null
    }
}

/** Makes the manifest of a new backup: this app's version and the current time. */
internal class ManifestFactory(
    private val appVersion: String,
    private val clock: Clock,
) {
    fun create(schemaVersion: Int): BackupManifest =
        BackupManifest(
            format = BackupRules.FORMAT,
            formatVersion = BackupRules.FORMAT_VERSION,
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            createdAt = clock.instant(),
        )
}

/** The archive is a Setsmith backup but its content does not match what it records about itself. */
internal class DamagedArchiveException(
    message: String,
) : IOException(message)
