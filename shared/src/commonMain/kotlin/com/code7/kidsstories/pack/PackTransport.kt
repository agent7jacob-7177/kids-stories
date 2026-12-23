@file:Suppress(
    "ReturnCount",
    "MagicNumber",
    "TooManyFunctions",
    "ThrowsCount",
    "CyclomaticComplexMethod",
    "LoopWithTooManyJumpStatements",
    "NestedBlockDepth",
    "ComplexCondition",
    "SwallowedException",
)

package com.code7.kidsstories.pack

import okio.Buffer
import okio.FileSystem
import okio.HashingSink
import okio.Path
import okio.Sink
import okio.Timeout
import okio.buffer

/** What came back from one GET, before any body is read. */
class PackResponse(
    val status: Int,
    val location: String? = null,
    val etag: String? = null,
    /** The declared body size, or null when unknown (also when the stack decompressed the body for us). */
    val contentLength: Long? = null,
)

/**
 * Sent with every request in place of what the platform would add by itself: Android's default `User-Agent` names the
 * device model and Android build, and iOS sends the device's language. Children's apps may not pass device information
 * to others (docs/STORE_COMPLIANCE.md A2), so every device sends the same words.
 */
val PLAIN_HEADERS = mapOf("User-Agent" to "GiggleHollow", "Accept-Language" to "en")

/**
 * One plain GET, platform side. It never follows redirects, keeps no cookies, adds only [PLAIN_HEADERS] and
 * `If-None-Match`, and never reads a body unless [openBody] returns a sink for the response. Connection problems
 * throw [PackNetworkException]; a failure of the sink is passed on as it is (a full disk is not a network error).
 */
interface PackTransport {
    suspend fun get(
        url: String,
        ifNoneMatch: String?,
        openBody: (PackResponse) -> Sink?,
    ): PackResponse
}

/** Where the pack lives: the compiled-in base URL (section 2). [requireHttps] is only turned off by local tests. */
class PackBase(
    val url: String = DEFAULT_URL,
    internal val requireHttps: Boolean = true,
) {
    init {
        require(url.endsWith("/")) { "base URL must end with /" }
        require(!requireHttps || url.startsWith("https://")) { "base URL must be https" }
    }

    private val schemeEnd = url.indexOf("://") + 3
    private val pathStart = url.indexOf('/', schemeEnd)

    /** `scheme://host[:port]`. */
    val origin: String = url.substring(0, pathStart)

    /** Redirects must stay under this path (`/kids-stories/packs/v1/`). */
    val prefix: String = url.substring(pathStart)

    fun urlFor(path: String): String {
        if (!isSafePath(path)) throw PackDataException("unsafe path")
        return url + path
    }

    /** The absolute URL a `Location` header points to, or null when the rules of section 7 refuse it. */
    internal fun redirectTarget(
        from: String,
        location: String,
    ): String? {
        if (location.any { it in "?#%\\" || it.code < 0x21 }) return null
        val absolute =
            when {
                location.contains("://") -> location
                location.startsWith("//") -> return null
                location.startsWith("/") -> origin + location
                else -> from.substringBeforeLast('/') + "/" + location
            }
        val schemeOk = absolute.startsWith(origin + "/")
        val path = absolute.removePrefix(origin)
        val rest = path.removePrefix(prefix)
        val segmentsOk = rest.split("/").none { it == ".." || it == "." || it.isEmpty() }
        return if (schemeOk && path.startsWith(prefix) && segmentsOk) absolute else null
    }

    companion object {
        const val DEFAULT_URL = "https://agent7jacob-7177.github.io/kids-stories/packs/v1/"
    }
}

/** A downloaded index: its bytes, and the ETag it came with. [bytes] is null for a 304. */
class IndexBody(
    val bytes: ByteArray?,
    val etag: String?,
)

/**
 * The rules of section 7 around a [PackTransport]: redirects, status, declared sizes as hard caps, `.part` files and
 * checksums. Everything it throws is a [PackDataException], a [PackNetworkException] or an okio `IOException`.
 */
class PackFetcher(
    private val transport: PackTransport,
    private val base: PackBase,
    private val fs: FileSystem,
) {
    /** GET `index.json` into memory, at most [PackLimits.INDEX_BYTES]. A 304 gives [IndexBody.bytes] = null. */
    suspend fun index(ifNoneMatch: String?): IndexBody {
        val buffer = Buffer()
        val capped = CappedSink(buffer, PackLimits.INDEX_BYTES)
        val response =
            request(
                "index.json",
                ifNoneMatch,
                allow304 = ifNoneMatch != null,
                limit = PackLimits.INDEX_BYTES,
                expected = null,
            ) {
                capped
            }
        return if (response.status ==
            304
        ) {
            IndexBody(null, response.etag)
        } else {
            IndexBody(buffer.readByteArray(), response.etag)
        }
    }

    /**
     * GET [path] into [dest] through `<dest>.part`, accepted only if the size is [bytes] and the hash is [sha256].
     * On any failure the `.part` file is deleted.
     */
    suspend fun download(
        path: String,
        bytes: Long,
        sha256: String,
        dest: Path,
    ) {
        val part = dest.parent!! / (dest.name + ".part")
        fs.delete(part)
        var file: okio.BufferedSink? = null
        try {
            file = fs.sink(part).buffer()
            val hashing = HashingSink.sha256(file)
            val capped = CappedSink(hashing, bytes)
            request(path, null, allow304 = false, limit = bytes, expected = bytes) { capped }
            file.flush()
            file.close()
            file = null
            if (capped.count != bytes) throw PackDataException("size differs for $path")
            if (hashing.hash.hex() != sha256) throw PackDataException("checksum differs for $path")
            fs.atomicMove(part, dest)
        } finally {
            quietly { file?.close() }
            fs.delete(part)
        }
    }

    @Suppress("LongParameterList", "ThrowsCount")
    private suspend fun request(
        path: String,
        ifNoneMatch: String?,
        allow304: Boolean,
        limit: Long,
        expected: Long?,
        sink: () -> Sink,
    ): PackResponse {
        var url = base.urlFor(path)
        var redirects = 0
        while (true) {
            val response =
                transport.get(url, ifNoneMatch) { r ->
                    if (r.status != 200) return@get null
                    if (expected != null && r.contentLength != null && r.contentLength != expected) {
                        throw PackDataException("Content-Length differs for $path")
                    }
                    if (r.contentLength != null && r.contentLength > limit) throw PackDataException("too big: $path")
                    sink()
                }
            when (response.status) {
                200 -> {
                    return response
                }

                304 -> {
                    if (allow304) return response else throw PackDataException("unexpected 304")
                }

                301, 302, 303, 307, 308 -> {
                    if (++redirects > PackLimits.MAX_REDIRECTS) throw PackDataException("too many redirects")
                    val loc = response.location ?: throw PackDataException("redirect without target")
                    url = base.redirectTarget(url, loc) ?: throw PackDataException("redirect refused")
                }

                else -> {
                    throw PackDataException("HTTP ${response.status}")
                }
            }
        }
    }
}

/** Passes bytes on but fails as soon as more than [limit] arrive: a declared size is a hard cap. */
internal class CappedSink(
    private val delegate: Sink,
    private val limit: Long,
) : Sink {
    var count = 0L
        private set

    override fun write(
        source: Buffer,
        byteCount: Long,
    ) {
        count += byteCount
        if (count > limit) throw PackDataException("more bytes than declared")
        delegate.write(source, byteCount)
    }

    override fun flush() = delegate.flush()

    override fun timeout(): Timeout = delegate.timeout()

    override fun close() = delegate.close()
}
