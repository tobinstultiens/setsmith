package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.domain.update.AppVersion
import io.github.tobinstultiens.setsmith.core.domain.update.AvailableUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseAsset
import io.github.tobinstultiens.setsmith.core.domain.update.StoredUpdate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateDownloads
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.coroutines.coroutineContext

/** The files of one downloaded release in [dir]: the APK, its description, and their temporary names. */
internal class UpdateFiles(
    val dir: File,
) {
    fun apk(version: AppVersion) = File(dir, UpdateRules.apkName(version))

    fun apkPart(version: AppVersion) = File(dir, "${UpdateRules.apkName(version)}$PART")

    fun info(version: AppVersion) = File(dir, "setsmith-$version.json")

    fun infoPart(version: AppVersion) = File(dir, "setsmith-$version.json$PART")

    /** The version a file of this directory belongs to, and whether it is unfinished; null for any other file. */
    fun parse(file: File): Pair<AppVersion, Boolean>? {
        val match = NAME.matchEntire(file.name) ?: return null
        val version = AppVersion.parseTag("v${match.groupValues[1]}") ?: return null
        return version to match.groupValues[3].isNotEmpty()
    }

    companion object {
        const val PART = ".part"
        private val NAME = Regex("""^setsmith-(\d+\.\d+\.\d+)\.(apk|json)(\.part)?$""")
    }
}

/**
 * The downloaded update in the app's private cache, `cache/updates/` (UPD-01): nothing else can read or change it,
 * and neither the app's backup nor Android's backs it up.
 *
 * A download writes `setsmith-<version>.apk.part` and renames it to `setsmith-<version>.apk` only when it is complete
 * and synced; then `setsmith-<version>.json` (the release's description and the stated SHA-256) is written the same
 * way. A release counts as downloaded only with both files, so a download cut off by the process dying is never
 * taken for a complete one, and [cleanUp] on the next start removes it.
 */
internal class FileUpdateDownloads(
    private val files: UpdateFiles,
    private val fetcher: HttpFetcher,
    private val ioDispatcher: CoroutineDispatcher,
) : UpdateDownloads {
    override suspend fun cleanUp(
        installedVersionCode: Long,
        keep: AppVersion?,
    ) = withContext(ioDispatcher) {
        files.dir.listFiles().orEmpty().forEach { file ->
            val (version, unfinished) = files.parse(file) ?: (null to true)
            val stale = version == null || version.versionCode <= installedVersionCode || (keep != null && version != keep)
            if (unfinished || stale) file.deleteRecursively()
        }
    }

    override suspend fun stored(installedVersionCode: Long): StoredUpdate? =
        withContext(ioDispatcher) {
            files.dir
                .listFiles()
                .orEmpty()
                .mapNotNull { files.parse(it) }
                .filter { (version, unfinished) -> !unfinished && version.versionCode > installedVersionCode }
                .map { it.first }
                .distinct()
                .sortedDescending()
                .firstNotNullOfOrNull { version -> read(version) }
        }

    private fun read(version: AppVersion): StoredUpdate? {
        if (!files.apk(version).isFile || !files.info(version).isFile) return null
        return try {
            StoredInfo.parse(files.info(version).readText())?.takeIf { it.update.version == version }
        } catch (_: IOException) {
            null
        }
    }

    override suspend fun download(
        update: AvailableUpdate,
        onProgress: (downloadedBytes: Long) -> Unit,
    ): Fetched<StoredUpdate> =
        withContext(ioDispatcher) {
            val version = update.version
            try {
                delete(version)
                if (!files.dir.isDirectory && !files.dir.mkdirs()) return@withContext Fetched.Failure(UpdateFailure.STORAGE)
                val checksum =
                    when (val answer = fetchChecksum(update.checksum)) {
                        is Fetched.Failure -> return@withContext answer
                        is Fetched.Success -> answer.value
                    }
                val apk = fetchApk(update.apk, files.apkPart(version), onProgress)
                if (apk is Fetched.Failure) return@withContext apk
                val stored = StoredUpdate(update, checksum)
                moveInPlace(files.apkPart(version), files.apk(version))
                writeAtomically(files.infoPart(version), files.info(version), StoredInfo.write(stored))
                Fetched.Success(stored)
            } catch (_: StorageException) {
                Fetched.Failure(UpdateFailure.STORAGE)
            } catch (_: IOException) {
                Fetched.Failure(UpdateFailure.STORAGE)
            } catch (cancelled: CancellationException) {
                files.apkPart(version).delete()
                throw cancelled
            } finally {
                files.apkPart(version).delete()
                files.infoPart(version).delete()
            }
        }

    private fun fetchChecksum(asset: ReleaseAsset): Fetched<String> =
        when (
            val answer =
                fetcher.get(asset.downloadUrl, ACCEPT_FILE, UpdateRules.MAX_CHECKSUM_BYTES) { body, _ ->
                    body.readBytes().decodeToString()
                }
        ) {
            is Fetched.Failure -> answer
            is Fetched.Success ->
                UpdateRules.parseChecksum(answer.value)?.let { Fetched.Success(it) }
                    ?: Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER)
        }

    private suspend fun fetchApk(
        asset: ReleaseAsset,
        target: File,
        onProgress: (Long) -> Unit,
    ): Fetched<Unit> {
        val context = coroutineContext
        return fetcher.get(asset.downloadUrl, ACCEPT_FILE, UpdateRules.MAX_APK_BYTES) { body, length ->
            val output =
                try {
                    FileOutputStream(target)
                } catch (e: IOException) {
                    throw StorageException(e)
                }
            output.use { out ->
                val total = copy(body, out, onProgress) { context.ensureActive() }
                // A connection that ends early is not a complete file, whatever the checksum would say later.
                if (length >= 0 && total != length) throw IOException("Download ended after $total of $length bytes")
                try {
                    out.fd.sync()
                } catch (e: IOException) {
                    throw StorageException(e)
                }
            }
        }
    }

    /**
     * Copies [body] to [out], reporting progress every [PROGRESS_STEP] bytes and stopping when cancelled; returns the
     * number of bytes copied.
     */
    private fun copy(
        body: InputStream,
        out: FileOutputStream,
        onProgress: (Long) -> Unit,
        ensureActive: () -> Unit,
    ): Long {
        val buffer = ByteArray(BUFFER)
        var total = 0L
        var reported = 0L
        while (true) {
            ensureActive()
            val n = body.read(buffer)
            if (n < 0) break
            try {
                out.write(buffer, 0, n)
            } catch (e: IOException) {
                throw StorageException(e)
            }
            total += n
            if (total - reported >= PROGRESS_STEP) {
                reported = total
                onProgress(total)
            }
        }
        onProgress(total)
        return total
    }

    private fun moveInPlace(
        from: File,
        to: File,
    ) {
        if (!from.renameTo(to)) throw IOException("Could not rename ${from.name}")
    }

    private fun writeAtomically(
        temporary: File,
        target: File,
        text: String,
    ) {
        FileOutputStream(temporary).use { out ->
            out.write(text.encodeToByteArray())
            out.fd.sync()
        }
        moveInPlace(temporary, target)
    }

    override suspend fun delete(version: AppVersion) =
        withContext(ioDispatcher) {
            listOf(files.apk(version), files.apkPart(version), files.info(version), files.infoPart(version))
                .forEach { it.delete() }
        }

    private companion object {
        const val ACCEPT_FILE = "application/octet-stream"
        const val BUFFER = 64 * 1024
        const val PROGRESS_STEP = 256L * 1024
    }
}

/** The description of a downloaded release, kept next to its APK so a later start can offer it again. */
internal object StoredInfo {
    fun write(stored: StoredUpdate): String =
        JSONObject()
            .put("version", stored.update.version.toString())
            .put("notes", stored.update.notes)
            .put("sha256", stored.expectedSha256)
            .put("apk", asset(stored.update.apk))
            .put("checksum", asset(stored.update.checksum))
            .toString()

    fun parse(text: String): StoredUpdate? =
        try {
            val json = JSONObject(text)
            val version = AppVersion.parseTag("v" + json.getString("version"))
            val sha = UpdateRules.parseChecksum(json.getString("sha256"))
            if (version == null || sha == null) {
                null
            } else {
                StoredUpdate(
                    AvailableUpdate(
                        version = version,
                        notes = json.getString("notes"),
                        apk = asset(json.getJSONObject("apk")),
                        checksum = asset(json.getJSONObject("checksum")),
                    ),
                    sha,
                )
            }
        } catch (_: JSONException) {
            null
        }

    private fun asset(asset: ReleaseAsset) =
        JSONObject().put("name", asset.name).put("size", asset.sizeBytes).put("url", asset.downloadUrl)

    private fun asset(json: JSONObject) = ReleaseAsset(json.getString("name"), json.getLong("size"), json.getString("url"))
}
