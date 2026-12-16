package com.code7.kidsstories.engine

/**
 * What the story remembers between pages (docs/APP_ARCHITECTURE.md section 5). This file is added by the scene task
 * (1327) only because the engine (1326) had not landed; the engine task owns it and replaces it.
 */
data class StoryMemory(
    val colors: Map<String, String> = emptyMap(), // target -> kit colour, kept on later pages
    val attached: Map<String, List<String>> = emptyMap(), // drag target -> items given to it (carrot nose, scarf)
)
