package com.code7.kidsstories.pack

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.ByteString.Companion.toByteString
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** One request the fake server saw. */
class SeenRequest(
    val path: String,
    val query: String?,
    val headers: Map<String, String>,
)

/** Serves a pack folder (the example in `tests/fixtures/pack-example`) from localhost, with hooks to break it. */
class FakePackServer(
    fixture: File = File("../tests/fixtures/pack-example"),
) {
    /** Path under the pack root -> bytes. Tests change this to publish something else. */
    val files = HashMap<String, ByteArray>()

    /** Replaces the normal answer for a path (relative to the pack root); full control over the exchange. */
    val overrides = HashMap<String, (HttpExchange) -> Unit>()
    val seen = CopyOnWriteArrayList<SeenRequest>()
    var etag: String? = "\"v1\""
    private var published = 1

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port: Int get() = server.address.port
    val root = "/kids-stories/packs/v1/"
    val base: PackBase get() = PackBase("http://127.0.0.1:$port$root", requireHttps = false)

    init {
        fixture.walkTopDown().filter { it.isFile }.forEach { files[it.relativeTo(fixture).path] = it.readBytes() }
        server.createContext("/") { ex -> handle(ex) }
        server.start()
    }

    fun stop() = server.stop(0)

    private fun handle(ex: HttpExchange) {
        try {
            val path = ex.requestURI.path
            seen +=
                SeenRequest(
                    path,
                    ex.requestURI.query,
                    ex.requestHeaders.keys.associateWith { ex.requestHeaders.getFirst(it) },
                )
            val rel = path.removePrefix(root)
            val custom = overrides[rel]
            if (custom != null) {
                custom(ex)
                return
            }
            val body = files[rel]
            if (!path.startsWith(root) || body == null) {
                ex.sendResponseHeaders(404, -1)
            } else if (rel == "index.json" && etag != null && ex.requestHeaders.getFirst("If-None-Match") == etag) {
                ex.sendResponseHeaders(304, -1)
            } else {
                if (rel == "index.json" && etag != null) ex.responseHeaders.add("ETag", etag)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
        } catch (ignored: java.io.IOException) {
            // a test cut the connection on purpose
        } finally {
            ex.close()
        }
    }

    /** The index as JSON, for tests to edit. */
    fun index(): JsonObject =
        kotlinx.serialization.json.Json
            .parseToJsonElement(files.getValue("index.json").decodeToString())
            .jsonObject

    /** Publishes [edit] of the index; with [rehash] sha256 and size of every listed file are recomputed. */
    fun publish(
        rehash: Boolean = false,
        edit: (JsonObject) -> JsonObject = { it },
    ) {
        if (etag != null) etag = "\"v${++published}\""
        var idx = edit(index())
        if (rehash) idx = rehashed(idx)
        files["index.json"] =
            kotlinx.serialization.json.Json
                .encodeToString(JsonObject.serializer(), idx)
                .encodeToByteArray()
    }

    private fun rehashed(idx: JsonObject): JsonObject {
        fun ref(r: JsonElementObj): JsonObject {
            val bytes = files.getValue(r.getValue("path").jsonPrimitive.content)
            return JsonObject(
                r +
                    mapOf(
                        "sha256" to JsonPrimitive(bytes.toByteString().sha256().hex()),
                        "bytes" to JsonPrimitive(bytes.size),
                    ),
            )
        }
        val stories =
            idx.getValue("stories").jsonArray.map { e ->
                val o = e.jsonObject
                var out = o
                for (k in listOf("story", "narration")) {
                    val r = o[k]
                    if (r is JsonObject) out = JsonObject(out + (k to ref(r)))
                }
                out
            }
        return JsonObject(idx + ("stories" to JsonArray(stories)))
    }
}

private typealias JsonElementObj = JsonObject

/** The stories array of [idx] with entry [id] changed by [edit]. */
fun JsonObject.editStory(
    id: String,
    edit: (JsonObject) -> JsonObject,
): JsonObject =
    JsonObject(
        this +
            (
                "stories" to
                    JsonArray(
                        getValue("stories").jsonArray.map { e ->
                            if (e.jsonObject["id"]?.jsonPrimitive?.content ==
                                id
                            ) {
                                edit(e.jsonObject)
                            } else {
                                e
                            }
                        },
                    )
            ),
    )

fun JsonObject.with(
    key: String,
    value: Int,
): JsonObject = JsonObject(this + (key to JsonPrimitive(value)))

fun JsonObject.with(
    key: String,
    value: String,
): JsonObject = JsonObject(this + (key to JsonPrimitive(value)))
