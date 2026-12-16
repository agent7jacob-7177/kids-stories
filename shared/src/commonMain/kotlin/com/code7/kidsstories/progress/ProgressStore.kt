package com.code7.kidsstories.progress

/** What the child has found so far. 1340 adds the persistent implementation. */
interface ProgressStore {
    suspend fun pathsFound(storyId: String): Set<String>

    suspend fun addPathFound(
        storyId: String,
        path: String,
    )

    suspend fun friendsMet(): Set<String>

    suspend fun addFriendsMet(ids: Collection<String>)
}

/** Keeps progress in memory only; it is gone when the app closes. */
class InMemoryProgressStore : ProgressStore {
    private val paths = mutableMapOf<String, Set<String>>()
    private var friends = emptySet<String>()

    override suspend fun pathsFound(storyId: String): Set<String> = paths[storyId].orEmpty()

    override suspend fun addPathFound(
        storyId: String,
        path: String,
    ) {
        paths[storyId] = paths[storyId].orEmpty() + path
    }

    override suspend fun friendsMet(): Set<String> = friends

    override suspend fun addFriendsMet(ids: Collection<String>) {
        friends = friends + ids
    }
}
