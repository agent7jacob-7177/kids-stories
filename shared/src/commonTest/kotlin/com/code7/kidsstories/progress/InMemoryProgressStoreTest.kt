package com.code7.kidsstories.progress

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class InMemoryProgressStoreTest {
    @Test
    fun pathsAreKeptPerStoryWithoutDuplicates() =
        runTest {
            val store = InMemoryProgressStore()
            assertEquals(emptySet(), store.pathsFound("a"))
            store.addPathFound("a", "01")
            store.addPathFound("a", "01")
            store.addPathFound("a", "10")
            store.addPathFound("b", "00")
            assertEquals(setOf("01", "10"), store.pathsFound("a"))
            assertEquals(setOf("00"), store.pathsFound("b"))
        }

    @Test
    fun friendsMetAccumulate() =
        runTest {
            val store = InMemoryProgressStore()
            assertEquals(emptySet(), store.friendsMet())
            store.addFriendsMet(listOf("pip", "luna"))
            store.addFriendsMet(setOf("luna", "bo"))
            assertEquals(setOf("pip", "luna", "bo"), store.friendsMet())
        }
}
