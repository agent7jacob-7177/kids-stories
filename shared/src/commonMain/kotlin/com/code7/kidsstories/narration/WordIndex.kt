package com.code7.kidsstories.narration

private val wordPattern = Regex("\\S+")

/**
 * The character range of each word of [text]. The words are those of `text.split(Regex("\\s+"))` with blanks removed
 * (the prototype's split), so index `i` here is the same word as index `i` there. Offsets are UTF-16 code units, as
 * both platforms report them.
 */
fun wordRanges(text: String): List<IntRange> = wordPattern.findAll(text).map { it.range }.toList()

/** The words of [text], same indexes as [wordRanges]. */
fun wordsOf(text: String): List<String> = wordRanges(text).map { text.substring(it) }

/**
 * The index of the word that the character at [offset] belongs to, as the prototype's `onboundary` finds it: the last
 * word that starts at or before [offset]. An offset inside a gap belongs to the word before it, and one before the
 * first word to the first word. Returns -1 only when [text] has no words.
 */
fun wordIndexAt(
    text: String,
    offset: Int,
): Int {
    val ranges = wordRanges(text)
    if (ranges.isEmpty()) return -1
    var found = 0
    for ((i, r) in ranges.withIndex()) if (r.first <= offset) found = i
    return found
}
