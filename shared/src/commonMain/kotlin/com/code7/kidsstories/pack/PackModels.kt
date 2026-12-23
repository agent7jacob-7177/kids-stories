package com.code7.kidsstories.pack

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Index and narration files ignore unknown fields (that is how v1 grows); the story model is strict elsewhere. */
internal val PackJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

/** A file the index points to: `path` is relative to the base URL, `sha256` and `bytes` are checked on download. */
@Serializable
data class PackFileRef(
    val path: String,
    val sha256: String,
    val bytes: Long,
)

/** One position of the schedule in `index.json`. */
@Serializable
data class PackStoryEntry(
    val id: String,
    val title: String = "",
    val mode: String = "",
    val setting: String = "",
    @SerialName("teaser_friend") val teaserFriend: String = "",
    val story: PackFileRef? = null,
    val narration: PackFileRef? = null,
    val bundled: Boolean = false,
    val withdrawn: Boolean = false,
    @SerialName("min_app_version") val minAppVersion: String? = null,
)

/** `index.json` of `docs/PACK_FORMAT.md` section 3.1. */
@Serializable
data class PackIndex(
    val format: String,
    @SerialName("pack_version") val packVersion: Int,
    @SerialName("generated_at") val generatedAt: String = "",
    @SerialName("min_app_version") val minAppVersion: String,
    val stories: List<PackStoryEntry>,
)

/** One narration clip of `voice/<id>/narration.json`. */
@Serializable
data class PackClip(
    val file: String,
    val duration: Double,
    val sha256: String,
    val bytes: Long,
    val words: List<List<Double>>,
)

/** `voice/<id>/narration.json` of section 3.2. */
@Serializable
data class PackNarration(
    val format: String,
    val story: String,
    val voice: String = "",
    val clips: Map<String, PackClip>,
)

/**
 * A story that is fully on disk (`installed.json`). A [skipped] story failed the device checks and is not retried.
 * When a replacement of a working copy fails those checks, the copy stays and the `rejected` hashes stop a retry.
 */
@Serializable
data class InstalledStory(
    val id: String,
    @SerialName("story_sha256") val storySha256: String,
    @SerialName("narration_sha256") val narrationSha256: String? = null,
    val dir: String = "",
    val skipped: Boolean = false,
    @SerialName("rejected_story_sha256") val rejectedStorySha256: String? = null,
    @SerialName("rejected_narration_sha256") val rejectedNarrationSha256: String? = null,
) {
    /** True when exactly these files are installed here, or were already refused. */
    fun handles(
        story: String?,
        narration: String?,
    ): Boolean =
        (storySha256 == story && narrationSha256 == narration) ||
            (rejectedStorySha256 != null && rejectedStorySha256 == story && rejectedNarrationSha256 == narration)
}

/** `installed.json`: the applied pack version and every story that is fully downloaded and checked. */
@Serializable
data class InstalledState(
    val format: String = INSTALLED_FORMAT,
    @SerialName("pack_version") val packVersion: Int = 0,
    val stories: List<InstalledStory> = emptyList(),
    /** Only the family store (`docs/PACK_FORMAT.md` section 12) sets these: the one installed family pack. */
    @SerialName("family_id") val familyId: String? = null,
    @SerialName("family_name") val familyName: String? = null,
) {
    fun find(id: String): InstalledStory? = stories.firstOrNull { it.id == id }
}

/** Check bookkeeping: times in epoch milliseconds of the device clock, and the ETag of the applied index. */
@Serializable
data class PackMeta(
    @SerialName("last_check_ms") val lastCheckMs: Long? = null,
    @SerialName("last_attempt_ms") val lastAttemptMs: Long? = null,
    val etag: String? = null,
)

@Suppress("TopLevelPropertyNaming")
internal const val INSTALLED_FORMAT = "kids-stories-installed/1"

@Suppress("TopLevelPropertyNaming")
internal const val INDEX_FORMAT = "kids-stories-pack/1"

@Suppress("TopLevelPropertyNaming")
internal const val NARRATION_FORMAT = "kids-stories-narration/1"

/** Where a downloaded clip is, and its word timings. */
data class PackClipRef(
    val path: String,
    val words: List<List<Double>>,
)
