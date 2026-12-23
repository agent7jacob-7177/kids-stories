package com.code7.kidsstories.pack

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.Sink
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * [PackTransport] on `HttpURLConnection` (only the INTERNET permission is needed). No redirects are followed, no
 * cookie handler is used
 * and the headers added are [PLAIN_HEADERS] and `If-None-Match`. The timeouts are the contract's.
 */
class HttpUrlPackTransport(
    private val connectTimeoutMs: Int = PackLimits.CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = PackLimits.READ_TIMEOUT_MS,
) : PackTransport {
    override suspend fun get(
        url: String,
        ifNoneMatch: String?,
        openBody: (PackResponse) -> Sink?,
    ): PackResponse =
        withContext(Dispatchers.IO) {
            val ctx = coroutineContext
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.connectTimeout = connectTimeoutMs
                conn.readTimeout = readTimeoutMs
                conn.requestMethod = "GET"
                PLAIN_HEADERS.forEach { (name, value) -> conn.setRequestProperty(name, value) }
                if (ifNoneMatch != null) conn.setRequestProperty("If-None-Match", ifNoneMatch)
                val response =
                    try {
                        conn.connect()
                        val encoded = conn.getHeaderField("Content-Encoding") != null
                        val length = if (encoded) null else conn.getHeaderField("Content-Length")?.toLongOrNull()
                        PackResponse(
                            conn.responseCode,
                            conn.getHeaderField("Location"),
                            conn.getHeaderField("ETag"),
                            length,
                        )
                    } catch (e: IOException) {
                        throw PackNetworkException("request failed: ${e::class.simpleName}", e)
                    }
                val sink = openBody(response)
                if (sink != null) copy(conn, sink) { ctx.ensureActive() }
                response
            } finally {
                conn.disconnect()
            }
        }

    private fun copy(
        conn: HttpURLConnection,
        sink: Sink,
        alive: () -> Unit,
    ) {
        val buf = ByteArray(BUFFER)
        val chunk = Buffer()
        val input =
            try {
                conn.inputStream
            } catch (e: IOException) {
                throw PackNetworkException("no body: ${e::class.simpleName}", e)
            }
        input.use {
            while (true) {
                alive()
                val n =
                    try {
                        it.read(buf)
                    } catch (e: IOException) {
                        throw PackNetworkException("read failed: ${e::class.simpleName}", e)
                    }
                if (n < 0) break
                chunk.write(buf, 0, n)
                sink.write(chunk, chunk.size)
            }
        }
        sink.flush()
    }

    private companion object {
        const val BUFFER = 16 * 1024
    }
}
