package io.github.tobinstultiens.setsmith.core.data.update

import java.io.IOException
import java.io.InputStream

/** The size of the buffer a file is read with. */
internal const val READ_BUFFER_BYTES = 64 * 1024

/** Hands each chunk read from this stream to [block], until its end. */
internal inline fun InputStream.forEachChunk(block: (buffer: ByteArray, length: Int) -> Unit) {
    val buffer = ByteArray(READ_BUFFER_BYTES)
    var length = read(buffer)
    while (length >= 0) {
        block(buffer, length)
        length = read(buffer)
    }
}

/** Runs [block] on the device's storage: its [IOException] becomes a [StorageException]. */
internal inline fun <T> storage(block: () -> T): T =
    try {
        block()
    } catch (e: IOException) {
        throw StorageException(e)
    }
