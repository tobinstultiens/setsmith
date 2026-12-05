package io.github.tobinstultiens.setsmith.core.data.update

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.Closeable
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/**
 * A local HTTP server on 127.0.0.1 for the updater's tests, from the JDK (`com.sun.net.httpserver`), so no test
 * dependency is needed. Each path answers with its [Route]; every request's headers are recorded in [requests].
 */
internal class TestHttpServer : Closeable {
    fun interface Route {
        fun answer(exchange: HttpExchange)
    }

    data class Request(
        val path: String,
        val headers: Map<String, List<String>>,
    )

    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val routes = mutableMapOf<String, Route>()
    val requests = CopyOnWriteArrayList<Request>()

    init {
        server.createContext("/") { exchange ->
            requests += Request(exchange.requestURI.path, exchange.requestHeaders.mapKeys { it.key.lowercase() })
            val route = routes[exchange.requestURI.path]
            try {
                if (route == null) respond(exchange, 404, "") else route.answer(exchange)
            } catch (_: java.io.IOException) {
                // The client gave up (a time-out or a size limit); nothing to answer.
            } finally {
                exchange.close()
            }
        }
        server.start()
    }

    val port: Int get() = server.address.port

    /** `http://127.0.0.1:<port><path>`. */
    fun url(path: String) = "http://127.0.0.1:$port$path"

    operator fun set(
        path: String,
        route: Route,
    ) {
        routes[path] = route
    }

    override fun close() = server.stop(0)

    companion object {
        fun respond(
            exchange: HttpExchange,
            code: Int,
            body: String,
            headers: Map<String, String> = emptyMap(),
        ) = respond(exchange, code, body.encodeToByteArray(), headers)

        fun respond(
            exchange: HttpExchange,
            code: Int,
            body: ByteArray,
            headers: Map<String, String> = emptyMap(),
            chunked: Boolean = false,
        ) {
            headers.forEach { (name, value) -> exchange.responseHeaders.add(name, value) }
            exchange.sendResponseHeaders(
                code,
                if (chunked) {
                    0
                } else if (body.isEmpty()) {
                    -1
                } else {
                    body.size.toLong()
                },
            )
            if (body.isNotEmpty()) exchange.responseBody.use { it.write(body) }
        }

        fun redirect(to: String) = Route { exchange -> respond(exchange, 302, "", mapOf("Location" to to)) }
    }
}
