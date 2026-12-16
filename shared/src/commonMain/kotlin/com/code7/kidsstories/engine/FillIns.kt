package com.code7.kidsstories.engine

/**
 * Replaces `{child}` and `{color}` the way the prototype's `fill` and `afterHelp` do (player.js): a plain replace of
 * every occurrence, the name as given, and the colour as the raw kit colour id (`red`, not a label). When no colour has
 * been picked yet `{color}` becomes an empty string, as `ctx.picked || ''` does in the prototype. A null or blank name
 * becomes `friend`.
 */
internal fun fillIns(
    template: String,
    childName: String?,
    color: String?,
): String =
    template
        .replace("{child}", childName?.takeIf { it.isNotBlank() } ?: "friend")
        .replace("{color}", color.orEmpty())
