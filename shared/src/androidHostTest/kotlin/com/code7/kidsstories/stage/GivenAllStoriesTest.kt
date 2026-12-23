package com.code7.kidsstories.stage

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.GivenRules
import com.code7.kidsstories.engine.TrailStep
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Task 2190: walks every path of every story in the bundled set, the pilot batch and the trial batch, with the first
 * and the last colour at every colour moment, and checks that with the given things applied each page's help
 * moment still has everything it needs on the stage, and that a given thing is not also lying on the ground.
 */
@Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "MaxLineLength")
class GivenAllStoriesTest {
    // Three pilot stories carry a `hide` flag on a prop that the app's strict decoder rejects; the walk ignores it.
    private val lenient = Json { ignoreUnknownKeys = true }

    /** The checker allows a friend without `pose` (happy) and a `hide` flag on a prop; the app's strict models do not. */
    private fun decode(text: String): Story {
        fun fixScene(scene: JsonObject) =
            JsonObject(
                scene +
                    mapOf(
                        "friends" to
                            JsonArray(
                                scene["friends"]?.jsonArray.orEmpty().map { f ->
                                    JsonObject(
                                        f.jsonObject + ("pose" to (f.jsonObject["pose"] ?: JsonPrimitive("happy"))),
                                    )
                                },
                            ),
                        "props" to
                            JsonArray(
                                scene["props"]?.jsonArray.orEmpty().map { p -> JsonObject(p.jsonObject - "hide") },
                            ),
                    ),
            )
        val root = lenient.parseToJsonElement(text).jsonObject
        val pages =
            root.getValue("pages").jsonArray.map { p ->
                JsonObject(p.jsonObject + ("scene" to fixScene(p.jsonObject.getValue("scene").jsonObject)))
            }
        return lenient.decodeFromJsonElement(Story.serializer(), JsonObject(root + ("pages" to JsonArray(pages))))
    }

    private val dirs = listOf("samples", "batches/pilot", "batches/trial")

    private fun stories(): List<Pair<String, Story>> =
        dirs.flatMap { dir ->
            File("../stories/$dir/edited")
                .listFiles { f ->
                    f.extension == "json"
                }.orEmpty()
                .sortedBy { it.name }
                .map { f ->
                    "$dir/${f.name}" to decode(f.readText())
                }
        }

    private fun walks(story: Story): List<List<String>> {
        val byId = story.pages.associateBy { it.id }
        val out = ArrayList<List<String>>()

        fun go(
            id: String,
            seen: List<String>,
        ) {
            val page = byId[id] ?: return
            if (id in seen) return
            val now = seen + id
            val help = page.help
            when {
                help is HelpSpec.Choose -> help.options.forEach { go(it.next, now) }
                page.end || page.next == null -> out += now
                else -> go(page.next, now)
            }
        }
        go(story.start, emptyList())
        return out
    }

    @Test
    fun everyHelpMomentStillHasWhatItNeedsOnEveryPath() {
        val problems = ArrayList<String>()
        var pages = 0
        var withGiven = 0
        val all = stories()
        assertTrue(all.size >= 15, "found only ${all.size} stories")
        for ((name, story) in all) {
            val byId = story.pages.associateBy { it.id }
            for (colorIndex in listOf(0, -1)) {
                for (ids in walks(story)) {
                    val trail = ArrayList<TrailStep>()
                    for (id in ids) {
                        val page = byId.getValue(id)
                        val help = page.help
                        val given = GivenRules.stateFor(story, trail, page)
                        val layout = layoutScene(page.scene, emptySet(), given)
                        pages++
                        if (given.things.isNotEmpty()) withGiven++
                        val where = "$name $ids at $id"
                        check(layout, help, where)?.let { problems += it }
                        for (t in given.things.filter { it.look.drawnOnFriend }) {
                            val onGround = layout.props.count { it.kind == t.kind }
                            if (onGround >
                                (given.limits[t.kind] ?: Int.MAX_VALUE)
                            ) {
                                problems += "$where: ${t.kind} drawn twice"
                            }
                        }
                        val pick =
                            (help as? HelpSpec.Color)?.options?.let {
                                if (colorIndex ==
                                    0
                                ) {
                                    it.first()
                                } else {
                                    it.last()
                                }
                            }
                        trail += TrailStep(id, pick)
                    }
                }
            }
        }
        println("given-things walk: $pages pages, $withGiven with something given")
        if (problems.isNotEmpty()) fail(problems.distinct().joinToString("\n"))
    }

    private fun onStage(
        x: Float,
        y: Float,
    ) = x in 0f..ArtGeometry.STAGE_W.toFloat() && y in 0f..ArtGeometry.STAGE_H.toFloat()

    private fun check(
        layout: SceneLayout,
        help: HelpSpec,
        where: String,
    ): String? {
        fun friend(id: String) = layout.friends.any { it.id == id && onStage(it.x, it.y) }

        fun prop(kind: String) = layout.props.any { it.kind == kind && onStage(it.x, it.y) }

        fun friendOrProp(id: String) = friend(id) || prop(id)

        val missing =
            when (help) {
                is HelpSpec.Tap -> {
                    help.target.takeUnless(::friendOrProp)
                }

                is HelpSpec.Rub -> {
                    help.target.takeUnless(::friendOrProp)
                }

                is HelpSpec.Say -> {
                    help.target.takeUnless(::friendOrProp)
                }

                is HelpSpec.Find -> {
                    help.target.takeIf { t ->
                        layout.peeking.none {
                            it.friend.id == t &&
                                it.behind != null
                        }
                    }
                }

                is HelpSpec.Count -> {
                    help.kind.takeIf { k -> layout.props.count { it.kind == k } < help.n }
                }

                is HelpSpec.Drag -> {
                    listOf(help.item, help.to).firstOrNull { !prop(it) && !(it == help.to && friend(it)) }
                }

                is HelpSpec.Color -> {
                    help.target.takeUnless(::prop)
                }

                is HelpSpec.Choose -> {
                    null
                }
            }
        return missing?.let { "$where: '$it' is not on the stage for ${help::class.simpleName}" }
    }
}
