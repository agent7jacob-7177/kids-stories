package com.code7.kidsstories.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PackRulesTest {
    @Test
    fun pathsFollowSection7() {
        for (ok in listOf(
            "index.json",
            "stories/pip-1.json",
            "voice/a_b/09226eff44.m4a",
        )) {
            assertTrue(isSafePath(ok), ok)
        }
        val bad =
            listOf(
                "",
                "/a",
                "a//b",
                "a/./b",
                "a/../b",
                "../a",
                "A.json",
                "a b",
                "a\\b",
                "a%2e",
                "a?x=1",
                "a#f",
                "c:/x",
                "http://x",
                "a".repeat(121),
            )
        for (p in bad) assertFalse(isSafePath(p), p)
        assertTrue(isSafePath("a".repeat(120)))
    }

    @Test
    fun versionsCompareNumberByNumber() {
        assertTrue(appMeets("1.0.0", "1.0.0"))
        assertTrue(appMeets("1.10.0", "1.9.9"))
        assertTrue(appMeets("1.0", "1.0.0"))
        assertFalse(appMeets("0.9.9", "1.0.0"))
        assertFalse(appMeets("1.0.0", "1.0.1"))
        assertFalse(appMeets("1.0.0", "one"))
        assertNull(parseVersion("1..0"))
        assertNull(parseVersion("-1.0"))
    }

    @Test
    fun redirectsStayUnderThePackPrefix() {
        val base = PackBase("https://example.github.io/kids-stories/packs/v1/")
        val from = base.url + "stories/a.json"
        assertEquals(base.url + "stories/b.json", base.redirectTarget(from, "b.json"))
        assertEquals(base.url + "stories/b.json", base.redirectTarget(from, "/kids-stories/packs/v1/stories/b.json"))
        assertEquals(base.url + "x.json", base.redirectTarget(from, base.url + "x.json"))
        val refused =
            listOf(
                "https://evil.example/kids-stories/packs/v1/a.json",
                "http://example.github.io/kids-stories/packs/v1/a.json",
                "https://example.github.io/other/a.json",
                "https://example.github.io/kids-stories/packs/v1/../a.json",
                "https://example.github.io:444/kids-stories/packs/v1/a.json",
                "//evil.example/a.json",
                "https://example.github.io/kids-stories/packs/v1/a.json?x=1",
                "https://example.github.io/kids-stories/packs/v1/a%2ejson",
                "https://example.github.io/kids-stories/packs/v1/",
            )
        for (r in refused) assertNull(base.redirectTarget(from, r), r)
    }

    @Test
    fun baseUrlMustBeHttps() {
        val failed = runCatching { PackBase("http://example.org/p/") }.isFailure
        assertTrue(failed)
        assertEquals("https://agent7jacob-7177.github.io", PackBase().origin)
    }

    @Test
    fun narrationNeedsOneTimingPerWord() {
        fun narration(words: List<List<Double>>) =
            PackNarration(
                NARRATION_FORMAT,
                "s",
                "D",
                mapOf("Hello big world" to PackClip("0123456789.m4a", 1.0, "a".repeat(64), 10, words)),
            )
        val good = listOf(listOf(0.0, 0.2), listOf(0.3, 0.5), listOf(0.6, 1.0))
        assertNull(narrationProblem(narration(good), "s"))
        assertEquals("word count differs from the line", narrationProblem(narration(good.take(2)), "s"))
        assertEquals(
            "word timings",
            narrationProblem(narration(listOf(listOf(0.0, 0.2), listOf(0.1, 0.5), listOf(0.6, 1.0))), "s"),
        )
        assertEquals(
            "word timings",
            narrationProblem(narration(listOf(listOf(0.0, 0.2), listOf(0.3, 0.5), listOf(0.6, 1.5))), "s"),
        )
        assertEquals("narration is for another story", narrationProblem(narration(good), "t"))
    }

    @Test
    fun indexRulesRefuseDuplicatesAndBundledMixups() {
        fun entry(
            id: String,
            bundled: Boolean = false,
        ) = PackStoryEntry(
            id = id,
            bundled = bundled,
            story = if (bundled) null else PackFileRef("stories/$id.json", "a".repeat(64), 10),
        )

        fun index(vararg e: PackStoryEntry) = PackIndex(INDEX_FORMAT, 1, "", "1.0.0", e.toList())
        assertNull(indexProblem(index(entry("a", true), entry("b")), setOf("a")))
        assertEquals("duplicate id b", indexProblem(index(entry("b"), entry("b")), emptySet()))
        assertEquals("bad bundled x", indexProblem(index(entry("x", true)), setOf("a")))
        assertEquals("pack story reuses bundled id a", indexProblem(index(entry("a")), setOf("a")))
        assertEquals("story count", indexProblem(index(), emptySet()))
    }
}
