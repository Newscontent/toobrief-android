package com.prod.contentnews.feature.feed

internal class StableFeedOrder {
    private var scope: String? = null
    private val ids = mutableListOf<String>()

    fun reset() { scope = null; ids.clear() }

    fun reconcile(key: String, incomingIds: List<String>, readIds: Set<String> = emptySet()): List<String> {
        if (key != scope) { reset(); scope = key }
        val available = incomingIds.toSet()
        ids.retainAll(available)
        val existing = ids.toHashSet()
        // Keep cards already in this visit even after a dwell marks them read.
        // A new visit/category starts with unread cards only.
        incomingIds.forEach { if (it !in readIds && existing.add(it)) ids.add(it) }
        return ids.toList()
    }
}
