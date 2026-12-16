package com.code7.kidsstories.engine

/** What the story remembers between pages (docs/APP_ARCHITECTURE.md section 5). */
data class StoryMemory(
    val colors: Map<String, String> = emptyMap(), // target -> kit colour, kept on later pages
    val attached: Map<String, List<String>> = emptyMap(), // drag target -> items given to it (carrot nose, scarf)
    val lanternDim: Boolean = false, // dimmed after tapping the lantern on goodnight-bo p5
)
