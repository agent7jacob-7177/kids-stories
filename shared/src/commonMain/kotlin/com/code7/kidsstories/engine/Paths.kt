package com.code7.kidsstories.engine

import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Story

/**
 * Every path of choice indexes (for example `"01"`) from the start page to an end page, in choice order. Mirrors
 * `allPaths` in player.js. A page seen twice on one walk (a loop in the data) ends that walk without a path.
 */
fun allPaths(story: Story): List<String> {
    val byId = story.pages.associateBy { it.id }
    val out = mutableListOf<String>()

    fun walk(
        id: String?,
        signature: String,
        seen: Set<String>,
    ) {
        val page = byId[id]?.takeIf { it.id !in seen } ?: return
        val visited = seen + page.id
        val help = page.help
        when {
            help is HelpSpec.Choose -> help.options.forEachIndexed { i, o -> walk(o.next, signature + i, visited) }
            page.end -> out += signature
            else -> walk(page.next, signature, visited)
        }
    }
    walk(story.start, "", emptySet())
    return out
}
