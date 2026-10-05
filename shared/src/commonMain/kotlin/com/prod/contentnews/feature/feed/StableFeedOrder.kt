package com.prod.contentnews.feature.feed

internal class StableFeedOrder {
    private var scope: String? = null
    private val ids = mutableListOf<String>()

    fun reset() { scope = null; ids.clear() }

    fun reconcile(key: String, incomingIds: List<String>): List<String> {
        if (key != scope) { reset(); scope = key }
        val available = incomingIds.toSet()
        ids.retainAll(available)
        val existing = ids.toHashSet()
        incomingIds.forEach { if (existing.add(it)) ids.add(it) }
        return ids.toList()
    }
}
