package com.code7.kidsstories.narration

import kotlin.test.Test
import kotlin.test.assertEquals

class WordIndexTest {
    private val text = "Pip said, \"Let's go!\"  Then   hop."

    @Test
    fun rangesMatchTheSplitTheCardUses() {
        val expected = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        assertEquals(expected, wordsOf(text))
        assertEquals(listOf("Pip", "said,", "\"Let's", "go!\"", "Then", "hop."), wordsOf(text))
    }

    @Test
    fun everyCharacterOfAWordMapsToThatWord() {
        for ((i, range) in wordRanges(text).withIndex()) {
            for (offset in range) assertEquals(i, wordIndexAt(text, offset), "offset $offset")
        }
    }

    @Test
    fun apostropheStaysInsideTheWord() {
        val start = text.indexOf("Let's")
        assertEquals(2, wordIndexAt(text, start))
        assertEquals(2, wordIndexAt(text, start + 3)) // the apostrophe
        assertEquals(2, wordIndexAt(text, start + 4)) // the s
        assertEquals(3, wordIndexAt(text, text.indexOf("go!")))
    }

    @Test
    fun punctuationBelongsToItsWord() {
        assertEquals(1, wordIndexAt(text, text.indexOf(',')))
        assertEquals(3, wordIndexAt(text, text.indexOf('!')))
        assertEquals(5, wordIndexAt(text, text.length - 1))
    }

    @Test
    fun repeatedSpacesDoNotCreateWords() {
        val gap = text.indexOf("go!") + "go!\"".length
        assertEquals(3, wordIndexAt(text, gap))
        assertEquals(3, wordIndexAt(text, gap + 1))
        assertEquals(4, wordIndexAt(text, gap + 2))
        assertEquals(4, wordIndexAt(text, text.indexOf("Then") + 4 + 1)) // inside the run of spaces after "Then"
    }

    @Test
    fun edges() {
        assertEquals(0, wordIndexAt("  hello world", 0))
        assertEquals(0, wordIndexAt("hello world", -3))
        assertEquals(1, wordIndexAt("hello world", 500))
        assertEquals(-1, wordIndexAt("   ", 1))
        assertEquals(-1, wordIndexAt("", 0))
        assertEquals(emptyList(), wordRanges(""))
    }
}
