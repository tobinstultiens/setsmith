package io.github.tobinstultiens.setsmith.core.data.backup

import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/** The renames of a restore install, replaceable in tests to inject a failure at any step. */
internal fun interface FileMover {
    /** Moves [from] to [to] in one atomic rename; [to] must not exist. Throws if it cannot. */
    fun move(
        from: File,
        to: File,
    )

    companion object {
        val Atomic = FileMover { from, to -> Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE) }
    }
}

/** Writes [properties] to [file] so that a reader sees either the old file or the complete new one. */
internal fun writeAtomically(
    file: File,
    properties: Properties,
) {
    file.parentFile?.mkdirs()
    val temporary = File(file.path + ".tmp")
    FileOutputStream(temporary).use { output ->
        properties.store(output, null)
        output.fd.sync()
    }
    Files.move(
        temporary.toPath(),
        file.toPath(),
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING,
    )
}

internal fun readProperties(file: File): Properties = Properties().apply { file.inputStream().use { load(it) } }

/** Flushes [file]'s content to the storage device, so a power loss after a later rename cannot lose it. */
internal fun syncFile(file: File) {
    FileOutputStream(file, true).use { it.fd.sync() }
}

/** The header fields of an SQLite database file that backup and restore look at. */
internal object SqliteHeader {
    private val MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private const val USER_VERSION_OFFSET = 60
    private const val HEADER_SIZE = 100

    /** The `user_version` (Room's schema version) of the database [file], or null if it is not an SQLite database. */
    fun userVersion(file: File): Int? =
        readHeader(file)
            ?.takeIf { it.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) }
            // Stored big-endian, as ByteBuffer reads by default.
            ?.let { ByteBuffer.wrap(it).getInt(USER_VERSION_OFFSET) }

    private fun readHeader(file: File): ByteArray? =
        if (!file.isFile || file.length() < HEADER_SIZE) {
            null
        } else {
            try {
                ByteArray(HEADER_SIZE).also { header ->
                    DataInputStream(file.inputStream()).use { it.readFully(header) }
                }
            } catch (_: IOException) {
                null
            }
        }
}
