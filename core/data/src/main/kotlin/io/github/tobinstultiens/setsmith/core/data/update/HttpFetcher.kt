package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** A body got past its size limit while it was read. */
internal class TooLargeException : IOException("Answer larger than allowed")

/** Writing a download to the app's storage failed; not a network error. */
internal class StorageException(
    cause: Throwable,
) : RuntimeException(cause)

/**
 * The updater's only way to the network (UPD-01): a GET over [HttpURLConnection] that
 *
 * - opens only URLs that [policy] allows, also for each redirect, which it follows itself (at most [maxRedirects]);
 * - sends `User-Agent: [userAgent]` and the given `Accept`, and asks for the body as it is (no compression), with
 *   no caches; nothing else is added by the app (no token, no cookie, nothing about the user or the device);
 * - gives up after [connectTimeoutMs] to connect and [readTimeoutMs] without data;
 * - refuses a body over `maxBytes` before reading it (by its length) or while reading it.
 *
 * Blocking: callers run it on the IO dispatcher.
 */
internal class HttpFetcher(
    private val policy: UrlPolicy,
    private val userAgent: String,
    private val connectTimeoutMs: Int = CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = READ_TIMEOUT_MS,
    private val maxRedirects: Int = MAX_REDIRECTS,
) {
    /** GETs [url] and hands a 200 answer's body, limited to [maxBytes], and its stated length to [read]. */
    fun <T> get(
        url: String,
        accept: String,
        maxBytes: Long,
        read: (body: InputStream, contentLength: Long) -> T,
    ): Fetched<T> {
        // Stays a failure unless a request is answered: a URL the policy refuses, or one redirect too many, ends it.
        var result: Fetched<T> = Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER)
        var next = urlOf(url)
        var requests = 0
        while (next != null && requests <= maxRedirects) {
            val target: URL = next
            next = null
            requests++
            if (policy.allows(target)) {
                when (val step = request(target, accept, maxBytes, read)) {
                    is Step.Done -> result = step.result
                    is Step.Redirect -> next = step.to
                }
            }
        }
        return result
    }

    private fun urlOf(url: String): URL? =
        try {
            URL(url)
        } catch (_: MalformedURLException) {
            null
        }

    private sealed interface Step<out T> {
        data class Done<T>(
            val result: Fetched<T>,
        ) : Step<T>

        data class Redirect(
            val to: URL,
        ) : Step<Nothing>
    }

    private fun <T> request(
        url: URL,
        accept: String,
        maxBytes: Long,
        read: (InputStream, Long) -> T,
    ): Step<T> {
        val connection = url.openConnection() as HttpURLConnection
        return try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("Accept-Encoding", "identity")
            answer(connection, url, maxBytes, read)
        } catch (_: SocketTimeoutException) {
            Step.Done(Fetched.Failure(UpdateFailure.TIMEOUT))
        } catch (_: TooLargeException) {
            Step.Done(Fetched.Failure(UpdateFailure.TOO_LARGE))
        } catch (_: UnknownHostException) {
            Step.Done(Fetched.Failure(UpdateFailure.OFFLINE))
        } catch (_: ConnectException) {
            Step.Done(Fetched.Failure(UpdateFailure.OFFLINE))
        } catch (_: NoRouteToHostException) {
            Step.Done(Fetched.Failure(UpdateFailure.OFFLINE))
        } catch (_: IOException) {
            // A broken connection, a TLS failure, a malformed answer.
            Step.Done(Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER))
        } finally {
            connection.disconnect()
        }
    }

    private fun <T> answer(
        connection: HttpURLConnection,
        url: URL,
        maxBytes: Long,
        read: (InputStream, Long) -> T,
    ): Step<T> {
        val code = connection.responseCode
        return when {
            code == HttpURLConnection.HTTP_OK -> {
                val length = connection.contentLengthLong
                if (length > maxBytes) throw TooLargeException()
                val body = LimitedInputStream(connection.inputStream, maxBytes)
                Step.Done(Fetched.Success(body.use { read(it, length) }))
            }

            code in REDIRECTS -> {
                val location = connection.getHeaderField("Location") ?: return failure(UpdateFailure.UNEXPECTED_ANSWER)
                try {
                    Step.Redirect(URL(url, location))
                } catch (_: MalformedURLException) {
                    failure(UpdateFailure.UNEXPECTED_ANSWER)
                }
            }

            code == HttpURLConnection.HTTP_NOT_FOUND -> {
                failure(UpdateFailure.NOT_FOUND)
            }

            code == TOO_MANY_REQUESTS -> {
                failure(UpdateFailure.RATE_LIMITED)
            }

            code == HttpURLConnection.HTTP_FORBIDDEN && isRateLimit(connection) -> {
                failure(UpdateFailure.RATE_LIMITED)
            }

            else -> {
                failure(UpdateFailure.UNEXPECTED_ANSWER)
            }
        }
    }

    /** GitHub answers 403 with no requests left, or with `Retry-After` for its secondary limit. */
    private fun isRateLimit(connection: HttpURLConnection) =
        connection.getHeaderField("X-RateLimit-Remaining") == "0" || connection.getHeaderField("Retry-After") != null

    private fun failure(reason: UpdateFailure) = Step.Done(Fetched.Failure(reason))

    companion object {
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val MAX_REDIRECTS = 5
        private const val TOO_MANY_REQUESTS = 429
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)
    }
}

/** Fails with [TooLargeException] as soon as more than [limit] bytes were read. */
internal class LimitedInputStream(
    input: InputStream,
    private val limit: Long,
) : FilterInputStream(input) {
    private var count = 0L

    override fun read(): Int {
        val byte = super.read()
        if (byte >= 0) add(1)
        return byte
    }

    override fun read(
        b: ByteArray,
        off: Int,
        len: Int,
    ): Int {
        val n = super.read(b, off, len)
        if (n > 0) add(n.toLong())
        return n
    }

    override fun skip(n: Long): Long = super.skip(n).also { add(it) }

    private fun add(n: Long) {
        count += n
        if (count > limit) throw TooLargeException()
    }
}
