package com.code7.kidsstories

import com.code7.kidsstories.pack.FamilyImportResult
import com.code7.kidsstories.settings.FamilyPackInfo
import com.code7.kidsstories.settings.FamilyPacks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A stand-in for the family pack store in settings tests. */
class FakeFamily(
    var installed: FamilyPackInfo? = null,
    var result: FamilyImportResult = FamilyImportResult.Added("Family Test Pack", 2),
) : FamilyPacks {
    val imported = mutableListOf<String>()
    var removals = 0
    private val waiting = MutableStateFlow<String?>(null)
    private val rev = MutableStateFlow(0)

    override val revision: StateFlow<Int> get() = rev
    override val incomingPath: String = "/tmp/incoming/pack.ghpack"
    override val pending: StateFlow<String?> get() = waiting

    override suspend fun info(): FamilyPackInfo? = installed

    override suspend fun importFile(path: String): FamilyImportResult {
        imported += path
        waiting.value = null
        (result as? FamilyImportResult.Added)?.let { installed = FamilyPackInfo(it.name, it.stories, 9_000) }
        rev.value++
        return result
    }

    override fun offer(path: String) {
        waiting.value = path
    }

    override fun discardPending() {
        waiting.value = null
    }

    override suspend fun remove(): Boolean {
        removals++
        installed = null
        rev.value++
        return true
    }
}
