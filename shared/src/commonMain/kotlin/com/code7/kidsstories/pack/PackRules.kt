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

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story

/** The size and count limits of `docs/PACK_FORMAT.md` section 7 and section 4. */
object PackLimits {
    const val INDEX_BYTES = 256L * 1024
    const val MAX_STORIES = 400
    const val STORY_BYTES = 64L * 1024
    const val NARRATION_BYTES = 256L * 1024
    const val CLIP_BYTES = 256L * 1024
    const val STORY_TOTAL_BYTES = 4L * 1024 * 1024
    const val INSTALLED_CAP_BYTES = 256L * 1024 * 1024
    const val MAX_PER_CHECK = 8
    const val LOOK_AHEAD = 7
    const val MAX_PAGES = 18
    const val MAX_PATH = 120
    const val MAX_ID = 40
    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 30_000
    const val MAX_REDIRECTS = 2
    const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
    const val RETRY_INTERVAL_MS = 60L * 60 * 1000
}

/** The index or a file broke a rule of the contract. The check fails and the device stays as it was. */
class PackDataException(
    message: String,
) : Exception(message)

/** The network failed (no connection, DNS, TLS, timeout, a read cut short). */
class PackNetworkException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

private val PATH_CHARS = Regex("[a-z0-9_./-]+")
private val SHA256 = Regex("[0-9a-f]{64}")
private val SLUG = Regex("[a-z0-9][a-z0-9_-]*")

/** Section 7 path rules: only `a-z 0-9 _ - . /`, at most 120 chars, no empty, `.` or `..` segment. */
fun isSafePath(path: String): Boolean =
    path.isNotEmpty() &&
        path.length <= PackLimits.MAX_PATH &&
        PATH_CHARS.matches(path) &&
        !path.startsWith("/") &&
        path.split("/").none { it.isEmpty() || it == "." || it == ".." }

internal fun isSha256(value: String): Boolean = SHA256.matches(value)

internal fun isSlug(id: String): Boolean = id.length <= PackLimits.MAX_ID && SLUG.matches(id)

/** A plain clip or file name: safe, no `/`. */
internal fun isPlainName(name: String): Boolean = isSafePath(name) && !name.contains('/')

/** Dotted numbers compared part by part, `1.0` equal to `1.0.0`. Null when [v] is not dotted numbers. */
fun parseVersion(v: String): List<Int>? {
    val parts = v.trim().split(".")
    val nums = parts.map { it.toIntOrNull()?.takeIf { n -> n >= 0 && it.all(Char::isDigit) } }
    return if (v.isBlank() || nums.any { it == null }) null else nums.filterNotNull()
}

/** True when the app [app] is at least version [needed]. An unreadable [needed] counts as not satisfied. */
fun appMeets(
    app: String,
    needed: String,
): Boolean {
    val a = parseVersion(app) ?: return false
    val n = parseVersion(needed) ?: return false
    for (i in 0 until maxOf(a.size, n.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = n.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return true
}

/** The first problem of [file] against its size [limit] and the [expectedPath], or null. */
internal fun checkFileRef(
    file: PackFileRef,
    expectedPath: String,
    limit: Long,
): String? =
    when {
        file.path != expectedPath || !isSafePath(file.path) -> "bad path ${file.path.take(40)}"
        !isSha256(file.sha256) -> "bad sha256 for ${file.path}"
        file.bytes < 0 || file.bytes > limit -> "bad size for ${file.path}"
        else -> null
    }

/**
 * Index checks of section 6.1 step 1 that make the whole index unusable: ids, paths, sizes. [bundledIds] are the
 * stories inside the app. Returns the problem, or null when the index is well formed.
 */
fun indexProblem(
    index: PackIndex,
    bundledIds: Set<String>,
): String? {
    if (index.stories.isEmpty() || index.stories.size > PackLimits.MAX_STORIES) return "story count"
    val seen = HashSet<String>()
    for (e in index.stories) {
        val id = e.id
        val problem =
            when {
                !isSlug(id) -> {
                    "bad id"
                }

                !seen.add(id) -> {
                    "duplicate id $id"
                }

                e.bundled && e.withdrawn -> {
                    "bundled and withdrawn $id"
                }

                e.bundled -> {
                    if (id !in bundledIds || e.story != null ||
                        e.narration != null
                    ) {
                        "bad bundled $id"
                    } else {
                        null
                    }
                }

                e.withdrawn -> {
                    if (e.story != null || e.narration != null) "files on withdrawn $id" else null
                }

                id in bundledIds -> {
                    "pack story reuses bundled id $id"
                }

                e.story == null -> {
                    "no story file for $id"
                }

                else -> {
                    checkFileRef(e.story, "stories/$id.json", PackLimits.STORY_BYTES)
                        ?: e.narration?.let { checkFileRef(it, "voice/$id/narration.json", PackLimits.NARRATION_BYTES) }
                }
            }
        if (problem != null) return problem
    }
    return null
}

/** The first problem of a verified narration file, or null. Section 3.2. */
fun narrationProblem(
    narration: PackNarration,
    storyId: String,
): String? {
    if (narration.format != NARRATION_FORMAT) return "narration format"
    if (narration.story != storyId) return "narration is for another story"
    var total = 0L
    for ((text, clip) in narration.clips) {
        val tokens = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        val problem =
            when {
                !isPlainName(clip.file) || !clip.file.endsWith(".m4a") -> "bad clip name"
                !isSha256(clip.sha256) -> "bad clip sha256"
                clip.bytes <= 0 || clip.bytes > PackLimits.CLIP_BYTES -> "bad clip size"
                clip.words.size != tokens -> "word count differs from the line"
                !wordsAreOrdered(clip) -> "word timings"
                else -> null
            }
        if (problem != null) return problem
        total += clip.bytes
    }
    return if (total > PackLimits.STORY_TOTAL_BYTES) "story files too big" else null
}

private fun wordsAreOrdered(clip: PackClip): Boolean {
    var last = 0.0
    for (w in clip.words) {
        if (w.size != 2 || w[0] < last || w[1] < w[0]) return false
        last = w[1]
    }
    return last <= clip.duration + 1e-6
}

/** Section 6.4: decodes [text] strictly and checks it against the bundled [kit]. Returns the problem or null. */
@Suppress("CyclomaticComplexMethod", "ReturnCount")
fun storyProblem(
    text: String,
    id: String,
    kit: Kit,
    pack: String = "public",
): String? {
    val story: Story =
        try {
            ContentJson.decodeFromString(Story.serializer(), text)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            return "story does not decode: ${e::class.simpleName}"
        }
    if (story.id != id) return "story id differs from the index"
    if (story.format != "kids-stories/0.1" && story.format != "kids-stories/0.2") return "story format"
    if (story.pack != pack) return "story is not $pack"
    if (story.pages.size > PackLimits.MAX_PAGES) return "too many pages"
    val pageIds = story.pages.map { it.id }.toSet()
    if (story.start !in pageIds) return "start page missing"
    if (story.setting !in kit.settings) return "unknown setting"
    if (story.cast.any { it !in kit.friends }) return "unknown friend in cast"
    for (page in story.pages) {
        val problem = pageProblem(page, kit, pageIds)
        if (problem != null) return problem
    }
    return null
}

private fun pageProblem(
    page: com.code7.kidsstories.content.Page,
    kit: Kit,
    pageIds: Set<String>,
): String? {
    val nexts = listOfNotNull(page.next) + ((page.help as? HelpSpec.Choose)?.options?.map { it.next }.orEmpty())
    return when {
        nexts.any { it !in pageIds } -> "next points nowhere"
        page.scene.setting !in kit.settings -> "unknown setting"
        page.scene.friends.any { it.who !in kit.friends } -> "unknown friend"
        page.scene.props.any { it.kind !in kit.props } -> "unknown prop"
        (page.help as? HelpSpec.Color)?.options?.any { it !in kit.colors } == true -> "unknown colour"
        else -> null
    }
}

/** Runs [block] and drops an IO failure: cleanup that may fail must not hide the real result. */
internal inline fun quietly(block: () -> Unit) {
    try {
        block()
    } catch (ignored: okio.IOException) {
        // best effort
    }
}
